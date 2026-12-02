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
 * Key guarantees:
 * 1. Single-search mutex per stepToken: each query is submitted STRICTLY ONCE (eliminates double
 *    "your requested number is not available" popups).
 * 2. Enters ONLY the series query digits (no prefix code looping).
 * 3. Zero-miss multi-pass capture: intercepts XHR/fetch + MutationObserver + explicit DOM sweeps
 *    and streams every 11-digit Ufone number candidate back to Kotlin.
 */
class UfoneWebScannerEngine(
    appContext: Context,
    private val onPageReadyChanged: (Boolean) -> Unit,
    private val onSiteStatusUpdate: (String) -> Unit,
    private val onCandidatesCaptured: (stepToken: Long, candidates: List<String>) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val contextWrapper = MutableContextWrapper(appContext.applicationContext)

    @Volatile
    var isPageReady: Boolean = false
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
                    // Auto-confirm site alerts (e.g. "Your requested number is not available")
                    // so the search engine never blocks and never triggers duplicate modals.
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
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    isPageReady = false
                    onPageReadyChanged(false)
                    onSiteStatusUpdate("Connecting to Ufone BMN...")
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    isPageReady = true
                    onPageReadyChanged(true)
                    onSiteStatusUpdate("Ufone BMN Ready")
                    installPersistentHooks()
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        isPageReady = false
                        onPageReadyChanged(false)
                        onSiteStatusUpdate("Network retry needed (${error?.description ?: "offline"})")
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
            onPageReadyChanged(false)
            webView.loadUrl(UFONE_BMN_URL)
        }
    }

    fun installPersistentHooks() {
        mainHandler.post {
            webView.evaluateJavascript(INSTALL_HOOKS_JS, null)
        }
    }

    /**
     * Enters ONLY [queryDigits] into Ufone's single search box and clicks Search STRICTLY ONCE.
     */
    fun submitQueryOnce(stepToken: Long, queryDigits: String) {
        activeStepToken = stepToken
        val safeDigits = queryDigits.filter { it.isDigit() }
        if (safeDigits.isEmpty()) return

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

                        // Dismiss any open modal/sweet-alert/toast from previous step cleanly
                        var closeBtns = document.querySelectorAll('.swal2-confirm, .swal-button, .modal.show .close, .modal.show .btn-close, button[data-dismiss="modal"]');
                        for (var c = 0; c < closeBtns.length; c++) {
                            try { closeBtns[c].click(); } catch(e) {}
                        }

                        // Locate the single Ufone BMN number input box
                        var inputs = Array.from(document.querySelectorAll('input'));
                        var targetInput = null;
                        var bestScore = -1;
                        for (var i = 0; i < inputs.length; i++) {
                            var el = inputs[i];
                            if (el.disabled || el.readOnly) continue;
                            var type = (el.type || 'text').toLowerCase();
                            if (type !== 'text' && type !== 'tel' && type !== 'number' && type !== 'search') continue;
                            var style = window.getComputedStyle(el);
                            if (style.display === 'none' || style.visibility === 'hidden' || el.offsetParent === null) continue;
                            var meta = ((el.id || '') + ' ' + (el.name || '') + ' ' + (el.placeholder || '') + ' ' + (el.className || '')).toLowerCase();
                            if (meta.indexOf('cnic') !== -1 || meta.indexOf('email') !== -1 || meta.indexOf('address') !== -1 || meta.indexOf('captcha') !== -1) continue;
                            var score = 1;
                            if (meta.indexOf('num') !== -1 || meta.indexOf('search') !== -1 || meta.indexOf('bmn') !== -1 || meta.indexOf('digit') !== -1 || meta.indexOf('msisdn') !== -1 || meta.indexOf('sim') !== -1) {
                                score += 10;
                            }
                            if (type === 'tel' || type === 'number' || type === 'search') score += 4;
                            if (score > bestScore) {
                                bestScore = score;
                                targetInput = el;
                            }
                        }

                        if (!targetInput) return "NO_INPUT";

                        var nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                        if (nativeSetter && nativeSetter.set) {
                            nativeSetter.set.call(targetInput, '$safeDigits');
                        } else {
                            targetInput.value = '$safeDigits';
                        }
                        targetInput.dispatchEvent(new Event('input', { bubbles: true }));
                        targetInput.dispatchEvent(new Event('change', { bubbles: true }));

                        // Trigger search EXACTLY ONCE via the primary visible search button
                        if (!window.__bmnSubmittedInStep) {
                            window.__bmnSubmittedInStep = true;
                            var btns = Array.from(document.querySelectorAll('button, input[type="submit"], input[type="button"], a.btn'));
                            var searchBtn = null;
                            var btnBest = -1;
                            for (var j = 0; j < btns.length; j++) {
                                var b = btns[j];
                                if (b.disabled) continue;
                                var bs = window.getComputedStyle(b);
                                if (bs.display === 'none' || bs.visibility === 'hidden' || b.offsetParent === null) continue;
                                var label = ((b.innerText || '') + ' ' + (b.value || '') + ' ' + (b.id || '') + ' ' + (b.name || '') + ' ' + (b.className || '')).toLowerCase();
                                if (label.indexOf('close') !== -1 || label.indexOf('cancel') !== -1 || label.indexOf('reset') !== -1 || label.indexOf('clear') !== -1) continue;
                                var bScore = 0;
                                if (label.indexOf('search') !== -1 || label.indexOf('find') !== -1 || label.indexOf('check') !== -1 || label.indexOf('availability') !== -1) bScore += 12;
                                if ((b.type || '').toLowerCase() === 'submit') bScore += 6;
                                if (targetInput.form && b.form === targetInput.form) bScore += 5;
                                if (bScore > btnBest) {
                                    btnBest = bScore;
                                    searchBtn = b;
                                }
                            }

                            if (searchBtn && btnBest > 0) {
                                searchBtn.click();
                                return "CLICKED_BTN";
                            } else if (targetInput.form) {
                                if (targetInput.form.requestSubmit) {
                                    targetInput.form.requestSubmit();
                                } else {
                                    targetInput.form.submit();
                                }
                                return "FORM_SUBMIT";
                            }
                        }
                        return "NO_BUTTON";
                    } catch (err) {
                        return "ERR:" + err.message;
                    }
                })();
            """.trimIndent()
            webView.evaluateJavascript(js, null)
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

        @JavascriptInterface
        fun onSiteNotice(msg: String) {
            if (msg.isNotBlank()) {
                onSiteStatusUpdate(msg.take(72))
            }
        }
    }

    companion object {
        const val UFONE_BMN_URL = "https://www.ufone.com/selfcare/app/buy-sim/buysim.php"

        private val INSTALL_HOOKS_JS = """
            (function() {
                if (window.__bmnHooksInstalled) return;
                window.__bmnHooksInstalled = true;
                window.__bmnActiveToken = 0;

                function extractNumbersFromText(text) {
                    if (!text) return [];
                    var regex = /(?:\+?92[\s-]?|0)?33[0-7][\s-]?\d{3}[\s-]?\d{4}|(?:\+?92[\s-]?|0)?33[0-7][\s-]?\d{7}/g;
                    var matches = text.match(regex);
                    if (!matches || matches.length === 0) return [];
                    var seen = Object.create(null);
                    var out = [];
                    for (var i = 0; i < matches.length; i++) {
                        var digits = matches[i].replace(/\D/g, '');
                        if (digits.length === 12 && digits.indexOf('9233') === 0) digits = '0' + digits.substring(2);
                        if (digits.length === 10 && digits.indexOf('33') === 0) digits = '0' + digits;
                        if (digits.length === 11 && /^033[0-7]\d{7}$/.test(digits) && !seen[digits]) {
                            seen[digits] = true;
                            out.push(digits);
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

                window.__bmnScanDom = function(token) {
                    try {
                        var bodyText = document.body ? (document.body.innerText || '') : '';
                        var found = extractNumbersFromText(bodyText);
                        // Also inspect data attributes / button values inside result tables or cards
                        var nodes = document.querySelectorAll('td, li, button, a, span, div[data-number], input[type="radio"]');
                        var extra = [];
                        for (var i = 0; i < nodes.length; i++) {
                            var n = nodes[i];
                            var attr = (n.getAttribute && (n.getAttribute('data-number') || n.getAttribute('data-msisdn') || n.getAttribute('value'))) || '';
                            if (attr && attr.length >= 10 && attr.length <= 16) {
                                extra = extra.concat(extractNumbersFromText(attr));
                            }
                        }
                        var merged = found.concat(extra);
                        pushCandidates(token, merged);
                    } catch (e) {}
                };

                // Non-destructive XHR response listener for instant zero-miss capture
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

                // Non-destructive fetch listener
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

                // Live MutationObserver so dynamically rendered result cards are captured immediately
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
