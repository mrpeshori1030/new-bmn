package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray

/**
 * Persistent WebView engine for live Ufone BMN scanning:
 * https://www.ufone.com/selfcare/app/buy-sim/buysim.php
 *
 * Guarantees:
 * 1. Real Ufone search-box probe (`probeSearchBoxReady`) confirms the live search input exists.
 * 2. Strict single-submit mutex per stepToken: each query is written into Ufone's real search
 *    bar, verified (`targetInput.value === query`), and submitted STRICTLY ONCE.
 * 3. Preserves activeStepToken across PHP form reloads and immediately scans fresh results.
 * 4. Multi-pass XHR/Fetch/MutationObserver/DOM capture ignores "not available" & error banners
 *    so only genuinely available 11-digit Ufone numbers are sent to Kotlin for strict filtering.
 */
class UfoneWebScannerEngine(
    appContext: Context,
    private val onPageReadyChanged: (Boolean) -> Unit,
    private val onSearchBoxConnected: (Boolean) -> Unit,
    private val onSiteStatusUpdate: (String) -> Unit,
    private val onCandidatesCaptured: (stepToken: Long, candidates: List<String>) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val contextWrapper = MutableContextWrapper(appContext.applicationContext)

    @Volatile
    var isPageReady: Boolean = false
        private set

    @Volatile
    var isSearchBoxDetected: Boolean = false
        private set

    @Volatile
    private var activeStepToken: Long = 0L

    val webView: WebView = createConfiguredWebView()

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(): WebView {
        return WebView(contextWrapper).apply {
            setBackgroundColor(0xFF070B14.toInt())
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                loadsImagesAutomatically = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                javaScriptCanOpenWindowsAutomatically = false
                userAgentString =
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            }

            addJavascriptInterface(BmnJsBridge(), "BmnBridge")

            webChromeClient = object : WebChromeClient() {
                override fun onJsAlert(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?
                ): Boolean {
                    result?.confirm()
                    if (!message.isNullOrBlank()) {
                        onSiteStatusUpdate(message.take(72))
                    }
                    return true
                }

                override fun onJsConfirm(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?
                ): Boolean {
                    result?.confirm()
                    return true
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean = false

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    isPageReady = false
                    onPageReadyChanged(false)
                    if (activeStepToken <= 0L) {
                        onSiteStatusUpdate("Connecting to Ufone BMN...")
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    isPageReady = true
                    onPageReadyChanged(true)
                    val token = activeStepToken
                    installPersistentHooks(token)
                    probeSearchBoxReady()
                    if (token > 0L) {
                        scanDomNow(token)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        isPageReady = false
                        isSearchBoxDetected = false
                        onPageReadyChanged(false)
                        onSearchBoxConnected(false)
                        onSiteStatusUpdate("Connection issue (${error?.description ?: "offline"})")
                    }
                }
            }
        }
    }

    fun attachActivityContext(activityContext: Context) {
        contextWrapper.baseContext = activityContext
    }

    fun detachActivityContext(appContext: Context) {
        contextWrapper.baseContext = appContext.applicationContext
    }

    fun loadUfonePortal() {
        mainHandler.post {
            val currentUrl = webView.url.orEmpty()
            if (!currentUrl.contains("ufone.com/selfcare/app/buy-sim")) {
                webView.loadUrl(UFONE_BMN_URL)
            }
        }
    }

    fun reloadPortal() {
        mainHandler.post {
            isPageReady = false
            isSearchBoxDetected = false
            onPageReadyChanged(false)
            onSearchBoxConnected(false)
            webView.loadUrl(UFONE_BMN_URL)
        }
    }

    fun resetActiveStep() {
        activeStepToken = 0L
    }

    fun installPersistentHooks(currentToken: Long = activeStepToken) {
        mainHandler.post {
            webView.evaluateJavascript(buildInstallHooksJs(currentToken), null)
        }
    }

    fun probeSearchBoxReady(onResult: ((Boolean) -> Unit)? = null) {
        mainHandler.post {
            val js = """
                (function() {
                    try {
                        var docs = [document];
                        var iframes = document.querySelectorAll('iframe');
                        for (var k = 0; k < iframes.length; k++) {
                            try { if (iframes[k].contentDocument) docs.push(iframes[k].contentDocument); } catch(e) {}
                        }
                        for (var d = 0; d < docs.length; d++) {
                            var doc = docs[d];
                            var win = doc.defaultView || window;
                            var inputs = doc.querySelectorAll('input');
                            for (var i = 0; i < inputs.length; i++) {
                                var el = inputs[i];
                                if (el.disabled || el.readOnly) continue;
                                var type = (el.type || 'text').toLowerCase();
                                if (type !== 'text' && type !== 'tel' && type !== 'number' && type !== 'search' && type !== '') continue;
                                var st = win.getComputedStyle(el);
                                if (st.display === 'none' || st.visibility === 'hidden' || st.opacity === '0') continue;
                                var rect = el.getBoundingClientRect();
                                if (rect.width < 20 || rect.height < 12) continue;
                                var meta = ((el.id || '') + ' ' + (el.name || '') + ' ' + (el.placeholder || '') + ' ' + (el.className || '')).toLowerCase();
                                if (meta.indexOf('cnic') !== -1 || meta.indexOf('email') !== -1 || meta.indexOf('captcha') !== -1) continue;
                                return "READY";
                            }
                        }
                        return "NOT_FOUND";
                    } catch (e) {
                        return "ERR";
                    }
                })();
            """.trimIndent()
            webView.evaluateJavascript(js) { raw ->
                val detected = raw?.trim('"') == "READY"
                isSearchBoxDetected = detected
                onSearchBoxConnected(detected)
                onResult?.invoke(detected)
            }
        }
    }

    /**
     * Enters ONLY [queryDigits] into Ufone's single search box, verifies value synced,
     * and triggers Search STRICTLY ONCE.
     */
    fun submitQueryOnce(
        stepToken: Long,
        queryDigits: String,
        onResult: (String) -> Unit
    ) {
        activeStepToken = stepToken
        val safeDigits = queryDigits.filter { it.isDigit() }
        if (safeDigits.isEmpty()) {
            onResult("EMPTY")
            return
        }

        mainHandler.post {
            val js = """
                (function() {
                    try {
                        if (window.__bmnLastSubmittedToken === $stepToken) {
                            return "DUPLICATE_SKIPPED";
                        }
                        window.__bmnLastSubmittedToken = $stepToken;
                        window.__bmnActiveToken = $stepToken;
                        window.__bmnSubmittedInStep = false;

                        function collectDocs() {
                            var docs = [document];
                            try {
                                var iframes = document.querySelectorAll('iframe');
                                for (var k = 0; k < iframes.length; k++) {
                                    try {
                                        if (iframes[k].contentDocument) docs.push(iframes[k].contentDocument);
                                    } catch(e) {}
                                }
                            } catch(e) {}
                            return docs;
                        }

                        var docs = collectDocs();

                        // Dismiss any previous site alert/modal cleanly
                        for (var d = 0; d < docs.length; d++) {
                            var closeBtns = docs[d].querySelectorAll('.swal2-confirm, .swal-button, .modal.show .close, .modal.show .btn-close, button[data-dismiss="modal"]');
                            for (var c = 0; c < closeBtns.length; c++) {
                                try { closeBtns[c].click(); } catch(e) {}
                            }
                        }

                        // Locate Ufone's single number search input box
                        var targetInput = null;
                        var targetDoc = document;
                        var bestScore = -1;

                        for (var d2 = 0; d2 < docs.length; d2++) {
                            var doc = docs[d2];
                            var win = doc.defaultView || window;
                            var inputs = Array.from(doc.querySelectorAll('input'));
                            for (var i = 0; i < inputs.length; i++) {
                                var el = inputs[i];
                                if (el.disabled || el.readOnly) continue;
                                var type = (el.type || 'text').toLowerCase();
                                if (type !== 'text' && type !== 'tel' && type !== 'number' && type !== 'search' && type !== '') continue;
                                var style = win.getComputedStyle(el);
                                if (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') continue;
                                var rect = el.getBoundingClientRect();
                                if (rect.width < 20 || rect.height < 12) continue;

                                var meta = ((el.id || '') + ' ' + (el.name || '') + ' ' + (el.placeholder || '') + ' ' + (el.className || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();
                                if (meta.indexOf('cnic') !== -1 || meta.indexOf('email') !== -1 || meta.indexOf('address') !== -1 || meta.indexOf('captcha') !== -1 || meta.indexOf('otp') !== -1 || meta.indexOf('city') !== -1) continue;

                                var score = 2;
                                if (meta.indexOf('num') !== -1 || meta.indexOf('search') !== -1 || meta.indexOf('bmn') !== -1 || meta.indexOf('digit') !== -1 || meta.indexOf('msisdn') !== -1 || meta.indexOf('sim') !== -1 || meta.indexOf('choice') !== -1 || meta.indexOf('pattern') !== -1 || meta.indexOf('choose') !== -1) {
                                    score += 12;
                                }
                                if (type === 'tel' || type === 'number' || type === 'search') score += 4;
                                if (score > bestScore) {
                                    bestScore = score;
                                    targetInput = el;
                                    targetDoc = doc;
                                }
                            }
                        }

                        if (!targetInput) return "NO_INPUT";

                        var targetWin = targetDoc.defaultView || window;
                        targetInput.scrollIntoView({ behavior: 'instant', block: 'center' });
                        var nativeSetter = Object.getOwnPropertyDescriptor(targetWin.HTMLInputElement.prototype, 'value');
                        if (nativeSetter && nativeSetter.set) {
                            nativeSetter.set.call(targetInput, '$safeDigits');
                        } else {
                            targetInput.value = '$safeDigits';
                        }
                        targetInput.dispatchEvent(new Event('input', { bubbles: true }));
                        targetInput.dispatchEvent(new Event('change', { bubbles: true }));

                        // Confirm value was actually written into Ufone's real search box
                        var confirmedVal = (targetInput.value || '').replace(/\D/g, '');
                        if (confirmedVal !== '$safeDigits') {
                            return "SYNC_MISMATCH";
                        }

                        // Trigger search STRICTLY ONCE
                        if (!window.__bmnSubmittedInStep) {
                            window.__bmnSubmittedInStep = true;
                            var candidates = Array.from(targetDoc.querySelectorAll('button, input[type="submit"], input[type="button"], input[type="image"], a, [role="button"], span.input-group-text, span.input-group-addon, .search-btn, [onclick]'));
                            var searchBtn = null;
                            var btnBest = -1;
                            var inputParent = targetInput.parentElement;
                            var inputGrand = inputParent ? inputParent.parentElement : null;

                            for (var j = 0; j < candidates.length; j++) {
                                var b = candidates[j];
                                if (b === targetInput || b.disabled) continue;
                                var bs = targetWin.getComputedStyle(b);
                                if (bs.display === 'none' || bs.visibility === 'hidden') continue;
                                var br = b.getBoundingClientRect();
                                if (br.width < 10 || br.height < 10) continue;

                                var onclickAttr = b.getAttribute ? (b.getAttribute('onclick') || '') : '';
                                var aria = b.getAttribute ? (b.getAttribute('aria-label') || '') : '';
                                var title = b.getAttribute ? (b.getAttribute('title') || '') : '';
                                var innerHtml = (b.innerHTML || '').toLowerCase();
                                var label = ((b.innerText || '') + ' ' + (b.value || '') + ' ' + (b.id || '') + ' ' + (b.name || '') + ' ' + (b.className || '') + ' ' + onclickAttr + ' ' + aria + ' ' + title).toLowerCase();

                                if (label.indexOf('close') !== -1 || label.indexOf('cancel') !== -1 || label.indexOf('reset') !== -1 || label.indexOf('clear') !== -1 || label.indexOf('home') !== -1 || label.indexOf('login') !== -1 || label.indexOf('menu') !== -1 || label.indexOf('book') !== -1 || label.indexOf('order') !== -1 || label.indexOf('cart') !== -1) continue;

                                var bScore = 0;
                                if (label.indexOf('search') !== -1 || label.indexOf('find') !== -1 || label.indexOf('check') !== -1 || label.indexOf('availability') !== -1 || label.indexOf('lookup') !== -1) bScore += 14;
                                if (innerHtml.indexOf('fa-search') !== -1 || innerHtml.indexOf('icon-search') !== -1 || innerHtml.indexOf('search') !== -1) bScore += 10;
                                if ((b.type || '').toLowerCase() === 'submit') bScore += 8;
                                if (targetInput.form && b.form === targetInput.form) bScore += 6;
                                if (inputParent && (b.parentElement === inputParent || (inputGrand && b.parentElement === inputGrand))) bScore += 5;

                                if (bScore > btnBest) {
                                    btnBest = bScore;
                                    searchBtn = b;
                                }
                            }

                            if (searchBtn && btnBest >= 8) {
                                searchBtn.click();
                                return "OK:BTN";
                            } else if (targetInput.form) {
                                if (targetInput.form.requestSubmit) {
                                    targetInput.form.requestSubmit();
                                } else {
                                    targetInput.form.submit();
                                }
                                return "OK:FORM";
                            } else {
                                targetInput.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                                return "OK:ENTER";
                            }
                        }
                        return "NO_BUTTON";
                    } catch (err) {
                        return "ERR:" + err.message;
                    }
                })();
            """.trimIndent()

            webView.evaluateJavascript(js) { raw ->
                val clean = raw?.trim('"').orEmpty()
                if (clean.startsWith("OK:")) {
                    isSearchBoxDetected = true
                    onSearchBoxConnected(true)
                }
                onResult(clean)
            }
        }
    }

    fun scanDomNow(stepToken: Long) {
        mainHandler.post {
            val js = """
                (function() {
                    if (typeof window.__bmnScanDom === 'function') {
                        window.__bmnScanDom($stepToken);
                    }
                })();
            """.trimIndent()
            webView.evaluateJavascript(js, null)
        }
    }

    fun destroy() {
        mainHandler.post {
            try {
                webView.stopLoading()
                webView.destroy()
            } catch (_: Exception) {
            }
        }
    }

    inner class BmnJsBridge {
        @JavascriptInterface
        fun onCandidates(stepToken: Long, jsonArrayStr: String) {
            val tokenToUse = if (stepToken > 0L) stepToken else activeStepToken
            if (tokenToUse <= 0L) return
            val parsed = try {
                val arr = JSONArray(jsonArrayStr)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "")
                        if (s.isNotBlank()) add(s)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
            if (parsed.isNotEmpty()) {
                onCandidatesCaptured(tokenToUse, parsed)
            }
        }
    }

    companion object {
        const val UFONE_BMN_URL = "https://www.ufone.com/selfcare/app/buy-sim/buysim.php"

        private fun buildInstallHooksJs(initialToken: Long): String = """
            (function() {
                window.__bmnActiveToken = $initialToken;
                if (window.__bmnHooksInstalled) return;
                window.__bmnHooksInstalled = true;

                function isUnavailableLine(line) {
                    var low = (line || '').toLowerCase();
                    return low.indexOf('not available') !== -1 ||
                           low.indexOf('unavailable') !== -1 ||
                           low.indexOf('already booked') !== -1 ||
                           low.indexOf('not found') !== -1 ||
                           low.indexOf('invalid number') !== -1 ||
                           low.indexOf('helpline') !== -1 ||
                           low.indexOf('customer care') !== -1;
                }

                function extractNumbersFromText(text) {
                    if (!text) return [];
                    var lines = String(text).split(/\r?\n/);
                    var seen = Object.create(null);
                    var out = [];
                    var regex = /(?:\+?92[\s-]?|0)?33[0-7][\s-]?\d{3}[\s-]?\d{4}|(?:\+?92[\s-]?|0)?33[0-7][\s-]?\d{7}/g;

                    for (var l = 0; l < lines.length; l++) {
                        var line = lines[l];
                        if (isUnavailableLine(line)) continue;
                        var matches = line.match(regex);
                        if (!matches) continue;
                        for (var i = 0; i < matches.length; i++) {
                            var digits = matches[i].replace(/\D/g, '');
                            if (digits.length === 12 && digits.indexOf('9233') === 0) digits = '0' + digits.substring(2);
                            if (digits.length === 10 && digits.indexOf('33') === 0) digits = '0' + digits;
                            if (digits.length === 11 && /^033[0-7]\d{7}$/.test(digits) && !seen[digits]) {
                                seen[digits] = true;
                                out.push(digits);
                            }
                        }
                    }
                    return out;
                }

                function pushCandidates(token, list) {
                    if (!list || list.length === 0) return;
                    if (window.BmnBridge && window.BmnBridge.onCandidates) {
                        window.BmnBridge.onCandidates(token || window.__bmnActiveToken || 0, JSON.stringify(list));
                    }
                }

                function scanSingleDoc(doc, outMap, outList) {
                    try {
                        var bodyText = doc.body ? (doc.body.innerText || '') : '';
                        var found = extractNumbersFromText(bodyText);
                        for (var a = 0; a < found.length; a++) {
                            if (!outMap[found[a]]) { outMap[found[a]] = true; outList.push(found[a]); }
                        }
                        var nodes = doc.querySelectorAll('td, li, button, a, span, div[data-number], input[type="radio"]');
                        for (var i = 0; i < nodes.length; i++) {
                            var n = nodes[i];
                            var attr = (n.getAttribute && (n.getAttribute('data-number') || n.getAttribute('data-msisdn') || n.getAttribute('value'))) || '';
                            if (attr && attr.length >= 10 && attr.length <= 16) {
                                var ex = extractNumbersFromText(attr);
                                for (var b = 0; b < ex.length; b++) {
                                    if (!outMap[ex[b]]) { outMap[ex[b]] = true; outList.push(ex[b]); }
                                }
                            }
                        }
                    } catch (e) {}
                }

                window.__bmnScanDom = function(token) {
                    var seen = Object.create(null);
                    var merged = [];
                    scanSingleDoc(document, seen, merged);
                    try {
                        var iframes = document.querySelectorAll('iframe');
                        for (var k = 0; k < iframes.length; k++) {
                            try {
                                if (iframes[k].contentDocument) scanSingleDoc(iframes[k].contentDocument, seen, merged);
                            } catch(e) {}
                        }
                    } catch(e) {}
                    pushCandidates(token, merged);
                };

                var origOpen = XMLHttpRequest.prototype.open;
                var origSend = XMLHttpRequest.prototype.send;
                XMLHttpRequest.prototype.open = function() {
                    return origOpen.apply(this, arguments);
                };
                XMLHttpRequest.prototype.send = function() {
                    this.addEventListener('load', function() {
                        try {
                            if (typeof this.responseText === 'string' && this.responseText.length > 0) {
                                var list = extractNumbersFromText(this.responseText);
                                pushCandidates(window.__bmnActiveToken, list);
                            }
                        } catch (e) {}
                    });
                    return origSend.apply(this, arguments);
                };

                if (window.fetch) {
                    var origFetch = window.fetch;
                    window.fetch = function() {
                        return origFetch.apply(this, arguments).then(function(resp) {
                            try {
                                resp.clone().text().then(function(txt) {
                                    var list = extractNumbersFromText(txt);
                                    pushCandidates(window.__bmnActiveToken, list);
                                }).catch(function() {});
                            } catch (e) {}
                            return resp;
                        });
                    };
                }

                if (window.MutationObserver && document.body) {
                    var obsTimer = null;
                    var obs = new MutationObserver(function() {
                        if (window.__bmnActiveToken <= 0) return;
                        if (obsTimer) clearTimeout(obsTimer);
                        obsTimer = setTimeout(function() {
                            window.__bmnScanDom(window.__bmnActiveToken);
                        }, 180);
                    });
                    obs.observe(document.body, { childList: true, subtree: true, characterData: true });
                }
            })();
        """.trimIndent()
    }
}
