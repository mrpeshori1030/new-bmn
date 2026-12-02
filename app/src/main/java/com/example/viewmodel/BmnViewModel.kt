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
import com.example.model.SpeedMode
import com.example.security.AccessGuardManager
import com.example.security.RemoteControlManager
import com.example.service.BmnBackgroundService
import com.example.util.ShareAndClipboardHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

data class BmnUiState(
    val selectedSeries: SeriesMode = SeriesMode.SERIES_1,
    val series5Variant: Series5Variant = Series5Variant.TRIPLE_222,
    val series6Input: String = "2324",
    val series6StrictNine: Boolean = true,
    val speedMode: SpeedMode = SpeedMode.MEDIUM,
    val isRunning: Boolean = false,
    val currentQuery: String = "",
    val stepCount: Long = 0L,
    val showWebView: Boolean = false,
    val isWebReady: Boolean = false,
    val siteStatus: String = "Ready · Tap START to search",
    val matchedNumbers: List<MatchedNumber> = emptyList(),
    val waAutoOpen: Boolean = false,
    val accessState: AccessState = AccessState(),
    val showWhatsAppBindDialog: Boolean = false,
    val showSeries6Popup: Boolean = false,
    val showDateLogDialog: Boolean = false,
    val showAdminDialog: Boolean = false,
    val isSyncingRemote: Boolean = false,
    val toastMessage: String? = null,
    val dateFilterPreset: DateFilterPreset = DateFilterPreset.ALL,
    val customFromDateMs: Long = defaultStartOfTodayMs(),
    val customToDateMs: Long = defaultEndOfTodayMs()
)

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
            waAutoOpen = matchedStore.isWaAutoEnabled(),
            accessState = accessGuard.evaluateAccess(),
            showWhatsAppBindDialog = !accessGuard.isWhatsAppBound()
        )
    )
    val uiState: StateFlow<BmnUiState> = _uiState.asStateFlow()

    private val stepTokenCounter = AtomicLong(0L)
    private val tokenToQueryMap = LinkedHashMap<Long, ActiveStepContext>(16, 0.75f, false)

    private var searchJob: Job? = null
    private var remotePollJob: Job? = null
    private var isForegroundVisible: Boolean = true

    val scannerEngine: UfoneWebScannerEngine = UfoneWebScannerEngine(
        appContext = appContext,
        onPageReadyChanged = { ready ->
            _uiState.update { it.copy(isWebReady = ready) }
        },
        onSiteStatusUpdate = { status ->
            _uiState.update { it.copy(siteStatus = status) }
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
        startRemoteSyncLoop()
    }

    fun onActivityVisibilityChanged(visible: Boolean) {
        isForegroundVisible = visible
        if (visible) {
            refreshAccessState()
        }
    }

    /**
     * Strict Selection-Before-Start Rule:
     * Tapping any series button ONLY selects & highlights it and updates the status strip.
     * Execution NEVER begins until the user taps START.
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
                siteStatus = "Selected: ${mode.shortName} · Tap START",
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

    fun selectSpeed(speed: SpeedMode) {
        _uiState.update {
            it.copy(
                speedMode = speed,
                siteStatus = if (it.isRunning) {
                    "Speed: ${speed.label} (${speed.subtitle})"
                } else {
                    "Speed set: ${speed.label} · Tap START"
                }
            )
        }
    }

    fun toggleWebView() {
        _uiState.update { it.copy(showWebView = !it.showWebView) }
    }

    fun toggleWaAutoOpen() {
        val next = !_uiState.value.waAutoOpen
        matchedStore.setWaAutoEnabled(next)
        _uiState.update {
            it.copy(
                waAutoOpen = next,
                toastMessage = if (next) "WA Auto-Open: ON" else "WA Auto-Open: OFF"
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
                showSeries6Popup = false,
                siteStatus = "Starting ${it.selectedSeries.shortName}..."
            )
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            var stepIndex = 0L
            while (isActive && _uiState.value.isRunning) {
                // Re-check trial / remote access on every step
                val currentAccess = accessGuard.evaluateAccess()
                if (currentAccess.isLocked) {
                    _uiState.update { it.copy(accessState = currentAccess) }
                    stopSearch()
                    break
                }

                // Wait gently for Ufone portal page to finish initial load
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
                val speed = snapshot.speedMode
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
                        siteStatus = "Searching: $query"
                    )
                }

                BmnBackgroundService.startOrUpdate(
                    context = appContext,
                    seriesTitle = snapshot.selectedSeries.shortName,
                    currentQuery = query,
                    speedLabel = speed.label,
                    matchedCount = _uiState.value.matchedNumbers.size
                )

                val stepStartMs = System.currentTimeMillis()
                // Submit query STRICTLY ONCE into Ufone's single search box
                scannerEngine.submitQueryOnce(token, query)

                // Multi-pass zero-miss capture aligned to active SpeedMode
                delay(speed.settleWaitMs)
                if (!isActive || !_uiState.value.isRunning) break
                scannerEngine.scanDomNow(token)

                delay(speed.finalPassDelayMs)
                if (!isActive || !_uiState.value.isRunning) break
                scannerEngine.scanDomNow(token)

                // Safe human-like remaining pace delay (Normal / Medium / High)
                val targetStepDuration = Random.nextLong(speed.minStepDelayMs, speed.maxStepDelayMs + 1L)
                val elapsed = System.currentTimeMillis() - stepStartMs
                val remaining = (targetStepDuration - elapsed).coerceAtLeast(350L)
                delay(remaining)

                stepIndex++
            }
        }
    }

    fun stopSearch() {
        searchJob?.cancel()
        searchJob = null
        BmnBackgroundService.stop(appContext)
        _uiState.update {
            it.copy(
                isRunning = false,
                siteStatus = "STOPPED · Selected: ${it.selectedSeries.shortName}"
            )
        }
    }

    private fun handleCapturedCandidates(stepToken: Long, candidates: List<String>) {
        if (!_uiState.value.isRunning) return
        val stepCtx = synchronized(tokenToQueryMap) { tokenToQueryMap[stepToken] } ?: return

        var newlyAdded: MatchedNumber? = null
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
                newlyAdded = item
                updatedList = listAfter
            }
        }

        val finalList = updatedList ?: return
        val latest = newlyAdded ?: return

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
            speedLabel = _uiState.value.speedMode.label,
            matchedCount = finalList.size
        )

        if (_uiState.value.waAutoOpen && isForegroundVisible) {
            val boundWa = _uiState.value.accessState.boundWhatsApp
            if (boundWa.isNotBlank()) {
                ShareAndClipboardHelper.openWhatsAppChat(
                    context = appContext,
                    rawPhone = boundWa,
                    message = ShareAndClipboardHelper.buildSingleNumberShareText(latest)
                )
            }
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

    fun bindWhatsApp(phone: String) {
        val result = accessGuard.bindWhatsAppNumber(phone)
        result.fold(
            onSuccess = { saved ->
                _uiState.update {
                    it.copy(
                        accessState = accessGuard.evaluateAccess(),
                        showWhatsAppBindDialog = false,
                        toastMessage = "WhatsApp bound to this device: $saved"
                    )
                }
            },
            onFailure = { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Invalid WhatsApp number") }
            }
        )
    }

    fun updateWhatsAppFromAccount(phone: String) {
        val result = accessGuard.updateWhatsAppNumberOnSameDevice(phone)
        result.fold(
            onSuccess = { saved ->
                _uiState.update {
                    it.copy(
                        accessState = accessGuard.evaluateAccess(),
                        toastMessage = "WhatsApp updated: $saved"
                    )
                }
            },
            onFailure = { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "Invalid number") }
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
}
