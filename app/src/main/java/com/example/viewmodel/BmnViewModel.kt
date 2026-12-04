package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchedNumbersStore
import com.example.engine.SeriesGenerator
import com.example.engine.UfoneWebScannerEngine
import com.example.model.AccessState
import com.example.model.DateFilterPreset
import com.example.model.MatchedNumber
import com.example.model.Series5Variant
import com.example.model.SeriesMode
import com.example.security.AccessGuardManager
import com.example.security.RemoteControlManager
import com.example.service.BmnBackgroundService
import com.example.util.GmailDirectSender
import com.example.util.ShareAndClipboardHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

data class BmnUiState(
    val selectedSeries: SeriesMode = SeriesMode.SERIES_1,
    val series5Variant: Series5Variant = Series5Variant.TRIPLE_222,
    val series6Input: String = "2324",
    val series6StrictNine: Boolean = true,
    val warmupSecondsLeft: Int = WARMUP_TOTAL_SECONDS,
    val isWebReady: Boolean = false,
    val isSearchBoxConnected: Boolean = false,
    val isBoxSyncedOnStep: Boolean = false,
    val hasConnectionError: Boolean = false,
    val isRunning: Boolean = false,
    val currentQuery: String = "",
    val stepCount: Long = 0L,
    val showWebView: Boolean = false,
    val siteStatus: String = "Loading Ufone BMN Website (15s)...",
    val matchedNumbers: List<MatchedNumber> = emptyList(),
    val gmailAutoSend: Boolean = false,
    val accessState: AccessState = AccessState(),
    val showRegistrationDialog: Boolean = false,
    val showSeries6Popup: Boolean = false,
    val showDateLogDialog: Boolean = false,
    val showAdminDialog: Boolean = false,
    val isSyncingRemote: Boolean = false,
    val isSendingTestEmail: Boolean = false,
    val toastMessage: String? = null,
    val dateFilterPreset: DateFilterPreset = DateFilterPreset.ALL,
    val customFromDateMs: Long = defaultStartOfTodayMs(),
    val customToDateMs: Long = defaultEndOfTodayMs()
) {
    val isWarmupComplete: Boolean get() = warmupSecondsLeft <= 0

    companion object {
        const val WARMUP_TOTAL_SECONDS = 15
    }
}

private fun defaultStartOfTodayMs(): Long {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun defaultEndOfTodayMs(): Long {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return cal.timeInMillis
}

class BmnViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    val accessGuard = AccessGuardManager(appContext)
    private val remoteControl = RemoteControlManager(accessGuard)
    private val matchedStore = MatchedNumbersStore(appContext)

    private val _uiState = MutableStateFlow(
        BmnUiState(
            series6Input = matchedStore.getLastSeries6Input(),
            matchedNumbers = matchedStore.loadAll(),
            gmailAutoSend = matchedStore.isGmailAutoEnabled() || accessGuard.hasGmailAppPassword(),
            accessState = accessGuard.evaluateAccess(),
            showRegistrationDialog = !accessGuard.isAccountRegistered()
        )
    )
    val uiState: StateFlow<BmnUiState> = _uiState.asStateFlow()

    private val stepTokenCounter = AtomicLong(0L)
    private val tokenToQueryMap = LinkedHashMap<Long, ActiveStepContext>(16, 0.75f, false)

    private var searchJob: Job? = null
    private var warmupJob: Job? = null
    private var remotePollJob: Job? = null
    private var isForegroundVisible: Boolean = true

    val scannerEngine: UfoneWebScannerEngine = UfoneWebScannerEngine(
        appContext = appContext,
        onPageReadyChanged = { ready ->
            _uiState.update {
                it.copy(
                    isWebReady = ready,
                    hasConnectionError = if (ready) false else it.hasConnectionError
                )
            }
        },
        onSearchBoxConnected = { connected ->
            _uiState.update {
                it.copy(
                    isSearchBoxConnected = connected,
                    hasConnectionError = if (connected) false else it.hasConnectionError,
                    siteStatus = if (!it.isRunning && it.isWarmupComplete) {
                        if (connected) "Ufone Search Box Connected · Tap START"
                        else "Connecting to Ufone search box..."
                    } else it.siteStatus
                )
            }
        },
        onSiteStatusUpdate = { status ->
            val isErr = status.startsWith("Network error", ignoreCase = true)
            _uiState.update {
                it.copy(
                    siteStatus = status,
                    hasConnectionError = if (isErr) true else it.hasConnectionError
                )
            }
        },
        onCandidatesCaptured = { stepToken, candidates ->
            handleCapturedCandidates(stepToken, candidates)
        }
    )

    init {
        BmnBackgroundService.onStopFromNotification = {
            stopSearch()
        }
        scannerEngine.loadUfonePortal()
        startLaunchWarmupCountdown()
        startRemoteSyncLoop()
    }

    /**
     * Runs a smooth 15-second launch countdown at the top of the app while Ufone's official
     * buysim.php page loads completely and connects its search bar.
     */
    private fun startLaunchWarmupCountdown() {
        warmupJob?.cancel()
        warmupJob = viewModelScope.launch {
            for (sec in BmnUiState.WARMUP_TOTAL_SECONDS downTo 1) {
                _uiState.update {
                    it.copy(
                        warmupSecondsLeft = sec,
                        siteStatus = if (it.isSearchBoxConnected) {
                            "Ufone Search Bar Ready · Starting in ${sec}s"
                        } else {
                            "Loading Ufone Website · Ready in ${sec}s"
                        }
                    )
                }
                if (sec % 3 == 0 && scannerEngine.isPageReady) {
                    scannerEngine.probeSearchBoxReady()
                }
                delay(1000L)
            }
            scannerEngine.probeSearchBoxReady()
            _uiState.update {
                it.copy(
                    warmupSecondsLeft = 0,
                    siteStatus = if (it.isSearchBoxConnected || it.isWebReady) {
                        "Ufone Website Connected · Select Series & Tap START"
                    } else {
                        "Ufone Website Loading · Tap START when ready"
                    }
                )
            }
        }
    }

    fun retryWebsiteConnection() {
        scannerEngine.reloadPortal()
        startLaunchWarmupCountdown()
    }

    fun onActivityVisibilityChanged(visible: Boolean) {
        isForegroundVisible = visible
        if (visible) {
            refreshAccessState()
        }
    }

    /**
     * Strict Selection-Before-Start Rule:
     * Tapping any series button ONLY selects & highlights it and updates status.
     * Search NEVER starts until user presses START.
     */
    fun selectSeries(mode: SeriesMode) {
        if (_uiState.value.isRunning) {
            stopSearch()
        }
        _uiState.update {
            it.copy(
                selectedSeries = mode,
                currentQuery = "",
                stepCount = 0L,
                isBoxSyncedOnStep = false,
                siteStatus = if (it.isWarmupComplete) {
                    "Selected: ${mode.shortName} · Tap START"
                } else {
                    "Selected: ${mode.shortName} · Ready in ${it.warmupSecondsLeft}s"
                },
                showSeries6Popup = (mode == SeriesMode.SERIES_6)
            )
        }
    }

    fun openSeries6Popup() {
        _uiState.update { it.copy(showSeries6Popup = true) }
    }

    fun dismissSeries6Popup() {
        _uiState.update { it.copy(showSeries6Popup = false) }
    }

    fun updateSeries6Input(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(7)
        matchedStore.setLastSeries6Input(digits)
        _uiState.update { it.copy(series6Input = digits) }
    }

    fun toggleSeries6StrictNine() {
        _uiState.update { it.copy(series6StrictNine = !it.series6StrictNine) }
    }

    fun setSeries5Variant(variant: Series5Variant) {
        _uiState.update { it.copy(series5Variant = variant) }
    }

    fun toggleWebView() {
        _uiState.update { it.copy(showWebView = !it.showWebView) }
    }

    fun toggleGmailAutoSend() {
        val next = !_uiState.value.gmailAutoSend
        matchedStore.setGmailAutoEnabled(next)
        val modeNote = if (next) {
            if (accessGuard.hasGmailAppPassword()) "Gmail Auto-Send: ON (Direct Background)"
            else "Gmail Auto-Send: ON (Opens Gmail on Match)"
        } else {
            "Gmail Auto-Send: OFF"
        }
        _uiState.update {
            it.copy(
                gmailAutoSend = next,
                toastMessage = modeNote
            )
        }
    }

    fun startSearch() {
        val access = accessGuard.evaluateAccess()
        _uiState.update { it.copy(accessState = access) }
        if (access.isLocked) {
            stopSearch()
            return
        }

        val state = _uiState.value
        if (!state.isWarmupComplete) {
            _uiState.update {
                it.copy(toastMessage = "Please wait ${state.warmupSecondsLeft}s for Ufone website to connect")
            }
            return
        }

        if (state.selectedSeries == SeriesMode.SERIES_6) {
            val clean = state.series6Input.filter { it.isDigit() }
            if (clean.length !in 4..7) {
                _uiState.update {
                    it.copy(
                        showSeries6Popup = true,
                        toastMessage = "Enter 4 to 7 digits for 9-SERIES +1 first"
                    )
                }
                return
            }
        }

        if (state.isRunning) return

        scannerEngine.loadUfonePortal()
        _uiState.update {
            it.copy(
                isRunning = true,
                isBoxSyncedOnStep = false,
                showSeries6Popup = false,
                siteStatus = "Connecting to Ufone search bar..."
            )
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            var stepIndex = 0L
            var consecutiveMisses = 0

            while (isActive && _uiState.value.isRunning) {
                // Re-check trial / remote access on every step
                val currentAccess = accessGuard.evaluateAccess()
                if (currentAccess.isLocked) {
                    _uiState.update { it.copy(accessState = currentAccess) }
                    stopSearch()
                    break
                }

                // Wait for Ufone website to finish loading
                var waitTicks = 0
                while (!scannerEngine.isPageReady && isActive && _uiState.value.isRunning) {
                    delay(400L)
                    waitTicks++
                    if (waitTicks == 25) {
                        scannerEngine.reloadPortal()
                        waitTicks = 0
                    }
                }
                if (!isActive || !_uiState.value.isRunning) break

                val snapshot = _uiState.value
                val query = SeriesGenerator.queryAt(
                    mode = snapshot.selectedSeries,
                    stepIndex = stepIndex,
                    series5Variant = snapshot.series5Variant,
                    series6Input = snapshot.series6Input
                )
                if (query.isBlank()) {
                    stopSearch()
                    break
                }

                val token = stepTokenCounter.incrementAndGet()
                val ctx = ActiveStepContext(
                    mode = snapshot.selectedSeries,
                    query = query,
                    strictNine = snapshot.series6StrictNine
                )
                synchronized(tokenToQueryMap) {
                    tokenToQueryMap[token] = ctx
                    while (tokenToQueryMap.size > 6) {
                        val oldest = tokenToQueryMap.keys.firstOrNull() ?: break
                        tokenToQueryMap.remove(oldest)
                    }
                }

                _uiState.update {
                    it.copy(
                        currentQuery = query,
                        stepCount = stepIndex + 1L,
                        siteStatus = "Searching on Ufone: $query"
                    )
                }

                BmnBackgroundService.startOrUpdate(
                    context = appContext,
                    seriesTitle = snapshot.selectedSeries.shortName,
                    currentQuery = query,
                    matchedCount = _uiState.value.matchedNumbers.size
                )

                val stepStartMs = System.currentTimeMillis()

                // Strictly verify the query was typed into Ufone's real search bar & submitted ONCE
                val resultDeferred = CompletableDeferred<String>()
                scannerEngine.submitQueryOnce(token, query) { res ->
                    if (!resultDeferred.isCompleted) resultDeferred.complete(res)
                }
                val submitResult = withTimeoutOrNull(4000L) { resultDeferred.await() } ?: "TIMEOUT"

                if (!submitResult.startsWith("OK:")) {
                    consecutiveMisses++
                    _uiState.update {
                        it.copy(
                            isBoxSyncedOnStep = false,
                            hasConnectionError = consecutiveMisses >= 3,
                            siteStatus = "Finding Ufone 4-7 Digits box ($consecutiveMisses)..."
                        )
                    }
                    if (consecutiveMisses >= 4) {
                        consecutiveMisses = 0
                        scannerEngine.reloadPortal()
                        delay(3000L)
                    } else {
                        delay(1100L)
                    }
                    // NEVER advance stepIndex until Ufone's real search bar confirms submission!
                    continue
                }

                consecutiveMisses = 0
                _uiState.update {
                    it.copy(
                        isBoxSyncedOnStep = true,
                        isSearchBoxConnected = true,
                        hasConnectionError = false,
                        siteStatus = "Searching on Ufone: $query"
                    )
                }

                // Natural official Ufone website speed: wait for real website response & scan multi-pass
                delay(NATURAL_SETTLE_WAIT_MS)
                if (!isActive || !_uiState.value.isRunning) break

                // If Ufone form submit reloaded the page, wait gently until finished (max 4s)
                var reloadWait = 0
                while (!scannerEngine.isPageReady && reloadWait < 12 && isActive && _uiState.value.isRunning) {
                    delay(350L)
                    reloadWait++
                }
                if (!isActive || !_uiState.value.isRunning) break

                scannerEngine.scanDomNow(token)

                delay(NATURAL_FINAL_PASS_MS)
                if (!isActive || !_uiState.value.isRunning) break
                scannerEngine.scanDomNow(token)

                // Natural smooth website rhythm (~3.3s - 4.0s per search)
                val targetDuration = Random.nextLong(NATURAL_MIN_STEP_MS, NATURAL_MAX_STEP_MS + 1L)
                val elapsed = System.currentTimeMillis() - stepStartMs
                val remaining = (targetDuration - elapsed).coerceAtLeast(450L)
                delay(remaining)

                stepIndex++
            }
        }
    }

    fun stopSearch() {
        searchJob?.cancel()
        searchJob = null
        scannerEngine.resetActiveStep()
        BmnBackgroundService.stop(appContext)
        _uiState.update {
            it.copy(
                isRunning = false,
                isBoxSyncedOnStep = false,
                siteStatus = "STOPPED · Selected: ${it.selectedSeries.shortName}"
            )
        }
    }

    private fun handleCapturedCandidates(stepToken: Long, candidates: List<String>) {
        if (!_uiState.value.isRunning) return
        val stepCtx = synchronized(tokenToQueryMap) { tokenToQueryMap[stepToken] } ?: return

        val newlyAddedBatch = mutableListOf<MatchedNumber>()
        var updatedList: List<MatchedNumber>? = null

        for (raw in candidates) {
            val digits11 = SeriesGenerator.normalizeUfone11(raw) ?: continue
            val isMatch = SeriesGenerator.matchesActiveSearch(
                digits11 = digits11,
                mode = stepCtx.mode,
                activeQuery = stepCtx.query,
                strictNineAfterCode = stepCtx.strictNine
            )
            if (!isMatch) continue

            val item = MatchedNumber(
                rawDigits = digits11,
                formatted = SeriesGenerator.formatUfone11(digits11),
                matchedQuery = stepCtx.query,
                seriesId = stepCtx.mode.name,
                seriesLabel = stepCtx.mode.shortName,
                timestampMs = System.currentTimeMillis()
            )
            val (added, listAfter) = matchedStore.addIfNew(item)
            if (added) {
                newlyAddedBatch.add(item)
                updatedList = listAfter
            }
        }

        val finalList = updatedList ?: return
        val latest = newlyAddedBatch.lastOrNull() ?: return

        _uiState.update {
            it.copy(
                matchedNumbers = finalList,
                siteStatus = "FOUND: ${latest.formatted}"
            )
        }

        ShareAndClipboardHelper.vibrateOnMatch(appContext)
        if (!isForegroundVisible) {
            BmnBackgroundService.notifyNewMatch(appContext, latest.formatted, latest.seriesLabel)
        }
        BmnBackgroundService.startOrUpdate(
            context = appContext,
            seriesTitle = _uiState.value.selectedSeries.shortName,
            currentQuery = _uiState.value.currentQuery.ifBlank { latest.matchedQuery },
            matchedCount = finalList.size
        )

        if (_uiState.value.gmailAutoSend) {
            val boundGmail = _uiState.value.accessState.boundGmail
            if (boundGmail.isNotBlank()) {
                val subject = if (newlyAddedBatch.size == 1) {
                    ShareAndClipboardHelper.buildSingleNumberEmailSubject(latest)
                } else {
                    ShareAndClipboardHelper.buildMatchedEmailSubject(newlyAddedBatch.size)
                }
                val body = if (newlyAddedBatch.size == 1) {
                    ShareAndClipboardHelper.buildSingleNumberShareText(latest)
                } else {
                    ShareAndClipboardHelper.buildMatchedShareText(newlyAddedBatch)
                }

                if (accessGuard.hasGmailAppPassword()) {
                    val pass = accessGuard.getGmailAppPassword()
                    viewModelScope.launch {
                        val res = GmailDirectSender.sendEmail(
                            gmailAddress = boundGmail,
                            appPassword = pass,
                            subject = subject,
                            body = body
                        )
                        res.fold(
                            onSuccess = {
                                _uiState.update {
                                    it.copy(siteStatus = "SENT TO GMAIL: ${latest.formatted}")
                                }
                            },
                            onFailure = { err ->
                                _uiState.update {
                                    it.copy(toastMessage = "Gmail send failed: ${err.message?.take(60) ?: "Check App Password"}")
                                }
                            }
                        )
                    }
                } else if (isForegroundVisible) {
                    ShareAndClipboardHelper.openGmailCompose(
                        context = appContext,
                        recipientGmail = boundGmail,
                        subject = subject,
                        body = body
                    )
                }
            }
        }
    }

    fun sendSingleToGmail(item: MatchedNumber) {
        val boundGmail = _uiState.value.accessState.boundGmail
        val subject = ShareAndClipboardHelper.buildSingleNumberEmailSubject(item)
        val body = ShareAndClipboardHelper.buildSingleNumberShareText(item)
        dispatchManualGmail(boundGmail, subject, body)
    }

    fun sendListToGmail(items: List<MatchedNumber>) {
        if (items.isEmpty()) {
            _uiState.update { it.copy(toastMessage = "No matched numbers to send yet") }
            return
        }
        val boundGmail = _uiState.value.accessState.boundGmail
        val subject = ShareAndClipboardHelper.buildMatchedEmailSubject(items.size)
        val body = ShareAndClipboardHelper.buildMatchedShareText(items)
        dispatchManualGmail(boundGmail, subject, body)
    }

    private fun dispatchManualGmail(boundGmail: String, subject: String, body: String) {
        if (boundGmail.isNotBlank() && accessGuard.hasGmailAppPassword()) {
            val pass = accessGuard.getGmailAppPassword()
            viewModelScope.launch {
                val res = GmailDirectSender.sendEmail(
                    gmailAddress = boundGmail,
                    appPassword = pass,
                    subject = subject,
                    body = body
                )
                res.fold(
                    onSuccess = {
                        _uiState.update { it.copy(toastMessage = "Sent directly to $boundGmail") }
                    },
                    onFailure = {
                        ShareAndClipboardHelper.openGmailCompose(
                            context = appContext,
                            recipientGmail = boundGmail,
                            subject = subject,
                            body = body
                        )
                    }
                )
            }
        } else {
            ShareAndClipboardHelper.openGmailCompose(
                context = appContext,
                recipientGmail = boundGmail,
                subject = subject,
                body = body
            )
        }
    }

    fun sendTestGmail() {
        val boundGmail = accessGuard.getBoundGmail()
        val pass = accessGuard.getGmailAppPassword()
        if (boundGmail.isBlank()) {
            _uiState.update { it.copy(toastMessage = "Please save your Gmail address first") }
            return
        }
        if (pass.length < 8) {
            ShareAndClipboardHelper.openGmailCompose(
                context = appContext,
                recipientGmail = boundGmail,
                subject = "Hidayat BMN Gmail Test",
                body = "Your Hidayat BMN Searcher is connected to $boundGmail."
            )
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingTestEmail = true) }
            val res = GmailDirectSender.sendEmail(
                gmailAddress = boundGmail,
                appPassword = pass,
                subject = "Hidayat BMN Connected Successfully",
                body = "Assalam-o-Alaikum!\n\nYour Hidayat BMN Searcher app (ID: ${accessGuard.getUserId()}) is now directly connected to $boundGmail.\nEvery available Ufone number found will be sent straight to this inbox automatically."
            )
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSendingTestEmail = false,
                            toastMessage = "Test email delivered to $boundGmail!"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSendingTestEmail = false,
                            toastMessage = "Gmail error: ${err.message?.take(70) ?: "Check 16-digit App Password"}"
                        )
                    }
                }
            )
        }
    }

    fun clearMatchedNumbers() {
        matchedStore.clearAll()
        _uiState.update {
            it.copy(
                matchedNumbers = emptyList(),
                toastMessage = "Matched numbers list cleared"
            )
        }
    }

    fun bindAccount(phone: String, email: String, appPassword: String = "") {
        val result = accessGuard.bindAccount(phone, email, appPassword)
        result.fold(
            onSuccess = { (_, savedEmail) ->
                val hasPass = accessGuard.hasGmailAppPassword()
                if (hasPass) {
                    matchedStore.setGmailAutoEnabled(true)
                }
                _uiState.update {
                    it.copy(
                        accessState = accessGuard.evaluateAccess(),
                        gmailAutoSend = if (hasPass) true else it.gmailAutoSend,
                        showRegistrationDialog = false,
                        toastMessage = if (hasPass) {
                            "Registered & Gmail Auto-Send ON ($savedEmail)"
                        } else {
                            "WhatsApp & Gmail connected ($savedEmail)"
                        }
                    )
                }
            },
            onFailure = { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Fill both WhatsApp & Gmail") }
            }
        )
    }

    fun updateAccountFromSettings(phone: String, email: String, appPassword: String?) {
        val result = accessGuard.updateAccountOnSameDevice(phone, email, appPassword)
        result.fold(
            onSuccess = { (_, savedEmail) ->
                val hasPass = accessGuard.hasGmailAppPassword()
                if (hasPass) {
                    matchedStore.setGmailAutoEnabled(true)
                }
                _uiState.update {
                    it.copy(
                        accessState = accessGuard.evaluateAccess(),
                        gmailAutoSend = if (hasPass) true else it.gmailAutoSend,
                        toastMessage = if (hasPass) {
                            "Saved & Gmail Auto-Send ON ($savedEmail)"
                        } else {
                            "WhatsApp & Gmail saved ($savedEmail)"
                        }
                    )
                }
            },
            onFailure = { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Enter valid WhatsApp & Gmail") }
            }
        )
    }

    fun applyActivationKey(key: String) {
        val result = accessGuard.applyActivationKey(key)
        val refreshed = accessGuard.evaluateAccess()
        if (refreshed.isLocked) stopSearch()
        result.fold(
            onSuccess = { msg ->
                _uiState.update {
                    it.copy(
                        accessState = refreshed,
                        toastMessage = msg
                    )
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        accessState = refreshed,
                        toastMessage = err.message ?: "Invalid activation key"
                    )
                }
            }
        )
    }

    fun syncRemoteNow(showFeedback: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingRemote = true) }
            val synced = remoteControl.syncNow()
            val refreshed = accessGuard.evaluateAccess()
            if (refreshed.isLocked && _uiState.value.isRunning) {
                stopSearch()
            }
            _uiState.update {
                it.copy(
                    isSyncingRemote = false,
                    accessState = refreshed,
                    toastMessage = if (showFeedback) {
                        if (synced) "Status synced: ${refreshed.remoteStatusNote}"
                        else "Checked local status (${refreshed.remoteStatusNote})"
                    } else it.toastMessage
                )
            }
        }
    }

    fun refreshAccessState() {
        val refreshed = accessGuard.evaluateAccess()
        if (refreshed.isLocked && _uiState.value.isRunning) {
            stopSearch()
        }
        _uiState.update { it.copy(accessState = refreshed) }
    }

    fun openDateLog() {
        _uiState.update { it.copy(showDateLogDialog = true) }
    }

    fun closeDateLog() {
        _uiState.update { it.copy(showDateLogDialog = false) }
    }

    fun setDatePreset(preset: DateFilterPreset) {
        _uiState.update { it.copy(dateFilterPreset = preset) }
    }

    fun setCustomDateRange(fromMs: Long, toMs: Long) {
        _uiState.update {
            it.copy(
                dateFilterPreset = DateFilterPreset.CUSTOM,
                customFromDateMs = fromMs,
                customToDateMs = toMs
            )
        }
    }

    fun getFilteredDateLogNumbers(): List<MatchedNumber> {
        val state = _uiState.value
        return when (state.dateFilterPreset) {
            DateFilterPreset.ALL -> state.matchedNumbers
            DateFilterPreset.TODAY -> {
                val start = defaultStartOfTodayMs()
                val end = defaultEndOfTodayMs()
                state.matchedNumbers.filter { it.timestampMs in start..end }
            }
            DateFilterPreset.CUSTOM -> {
                val low = minOf(state.customFromDateMs, state.customToDateMs)
                val high = maxOf(state.customFromDateMs, state.customToDateMs)
                state.matchedNumbers.filter { it.timestampMs in low..high }
            }
        }
    }

    fun openAdminDialog() {
        _uiState.update { it.copy(showAdminDialog = true) }
    }

    fun closeAdminDialog() {
        _uiState.update { it.copy(showAdminDialog = false) }
    }

    fun saveAdminSettings(adminPhone: String, remoteUrl: String, newPin: String) {
        if (adminPhone.isNotBlank()) accessGuard.setAdminWhatsApp(adminPhone)
        if (remoteUrl.isNotBlank()) accessGuard.setRemoteControlUrl(remoteUrl)
        if (newPin.isNotBlank()) accessGuard.updateAdminPin(newPin)
        _uiState.update {
            it.copy(
                accessState = accessGuard.evaluateAccess(),
                toastMessage = "Admin settings saved"
            )
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun startRemoteSyncLoop() {
        remotePollJob?.cancel()
        remotePollJob = viewModelScope.launch {
            while (isActive) {
                remoteControl.syncNow()
                val refreshed = accessGuard.evaluateAccess()
                if (refreshed.isLocked && _uiState.value.isRunning) {
                    stopSearch()
                }
                _uiState.update { it.copy(accessState = refreshed) }
                delay(25_000L)
            }
        }
    }

    override fun onCleared() {
        stopSearch()
        warmupJob?.cancel()
        remotePollJob?.cancel()
        BmnBackgroundService.onStopFromNotification = null
        scannerEngine.destroy()
        super.onCleared()
    }

    private data class ActiveStepContext(
        val mode: SeriesMode,
        val query: String,
        val strictNine: Boolean
    )

    companion object {
        // Natural & smoothly brisk official Ufone website speed (~2.45s - 3.0s per search)
        private const val NATURAL_SETTLE_WAIT_MS = 1050L
        private const val NATURAL_FINAL_PASS_MS = 550L
        private const val NATURAL_MIN_STEP_MS = 2450L
        private const val NATURAL_MAX_STEP_MS = 3000L
    }
}
