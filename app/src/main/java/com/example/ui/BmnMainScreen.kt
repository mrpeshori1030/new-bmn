package com.example.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.engine.SeriesGenerator
import com.example.engine.UfoneWebScannerEngine
import com.example.model.AccessState
import com.example.model.MatchedNumber
import com.example.model.Series5Variant
import com.example.model.SeriesMode
import com.example.model.SpeedMode
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonStop
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldStart
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldMuted
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OrangeBright
import com.example.ui.theme.OrangeGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WhatsAppDark
import com.example.ui.theme.WhatsAppGreen
import com.example.util.ShareAndClipboardHelper
import com.example.viewmodel.BmnUiState
import com.example.viewmodel.BmnViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BmnMainScreen(
    state: BmnUiState,
    viewModel: BmnViewModel
) {
    val context = LocalContext.current
    val isLocked = state.accessState.isLocked

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDeep)
            .drawBehind {
                // Luxury dual ambient Dark-Gold & Orange-Glow atmosphere
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x28FF6D00), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.08f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.15f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x22FFB300), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.88f),
                        radius = size.width * 0.68f
                    ),
                    radius = size.width * 0.68f,
                    center = Offset(size.width * 0.88f, size.height * 0.88f)
                )
            }
    ) {
        // 100% single-screen no-scroll outer layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .then(if (isLocked) Modifier.blur(18.dp) else Modifier)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. TOP HEADER BAR
            TopHeaderBar(
                accessState = state.accessState,
                onBadgeClick = { viewModel.openAdminDialog() }
            )

            // 2. LIVE TELEMETRY & STATUS STRIP (PURE DIGITS — NO PREFIX LOOP)
            LiveStatusStrip(state = state)

            // 3. BOLD START / STOP / UFONE WEB CONTROLS
            PrimaryControlRow(
                isRunning = state.isRunning,
                showWebView = state.showWebView,
                onStart = { viewModel.startSearch() },
                onStop = { viewModel.stopSearch() },
                onToggleWeb = { viewModel.toggleWebView() }
            )

            // 4. REAL 3-SPEED SAFE SELECTOR + WA AUTO TOGGLE
            SpeedAndWaRow(
                activeSpeed = state.speedMode,
                waAutoOpen = state.waAutoOpen,
                onSelectSpeed = { viewModel.selectSpeed(it) },
                onToggleWaAuto = { viewModel.toggleWaAutoOpen() }
            )

            // 5. 6 SERIES CARDS (2x3 COMPACT LUXURY GRID)
            SeriesGridSection(
                selectedSeries = state.selectedSeries,
                series5Variant = state.series5Variant,
                series6Input = state.series6Input,
                series6StrictNine = state.series6StrictNine,
                onSelectSeries = { viewModel.selectSeries(it) },
                onSelectSeries5Variant = { viewModel.setSeries5Variant(it) },
                onSeries6InputChange = { viewModel.updateSeries6Input(it) },
                onOpenSeries6Popup = { viewModel.openSeries6Popup() },
                onToggleStrictNine = { viewModel.toggleSeries6StrictNine() }
            )

            // 6. BOTTOM DESKTOP PANEL (UNLIMITED MATCHED NUMBERS + EMBEDDED LIVE WEBVIEW)
            DesktopDisplayPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                state = state,
                scannerEngine = viewModel.scannerEngine,
                onToggleWeb = { viewModel.toggleWebView() },
                onClearMatches = { viewModel.clearMatchedNumbers() },
                onCopyAll = { ShareAndClipboardHelper.copyAllMatched(context, state.matchedNumbers) },
                onCopySingle = { item ->
                    ShareAndClipboardHelper.copyText(
                        context = context,
                        label = "Ufone Number",
                        text = item.formatted,
                        toastMessage = "Copied ${item.formatted}"
                    )
                },
                onShareSingle = { item ->
                    ShareAndClipboardHelper.openWhatsAppChat(
                        context = context,
                        rawPhone = state.accessState.boundWhatsApp,
                        message = ShareAndClipboardHelper.buildSingleNumberShareText(item)
                    )
                }
            )

            // 7. BOTTOM ACTION DOCK: DATE LOG | COPY ALL | WHATSAPP
            BottomActionDock(
                matchedCount = state.matchedNumbers.size,
                onOpenDateLog = { viewModel.openDateLog() },
                onCopyAll = { ShareAndClipboardHelper.copyAllMatched(context, state.matchedNumbers) },
                onShareWhatsApp = {
                    ShareAndClipboardHelper.openWhatsAppChat(
                        context = context,
                        rawPhone = state.accessState.boundWhatsApp,
                        message = ShareAndClipboardHelper.buildMatchedShareText(state.matchedNumbers)
                    )
                }
            )
        }

        // BLURRED FULL-SCREEN ACCESS LOCK OVERLAY (7-DAY EXPIRED OR ADMIN OFF)
        if (isLocked) {
            BackHandler(enabled = true) { /* Non-dismissible lock screen */ }
            BlurredAccessLockOverlay(
                accessState = state.accessState,
                isSyncing = state.isSyncingRemote,
                onContactAdmin = {
                    ShareAndClipboardHelper.openWhatsAppChat(
                        context = context,
                        rawPhone = state.accessState.adminWhatsApp,
                        message = ShareAndClipboardHelper.buildAdminContactMessage(state.accessState)
                    )
                },
                onCheckStatus = { viewModel.syncRemoteNow(showFeedback = true) },
                onApplyKey = { viewModel.applyActivationKey(it) },
                onCopyId = {
                    ShareAndClipboardHelper.copyText(
                        context = context,
                        label = "User ID",
                        text = state.accessState.userId,
                        toastMessage = "Copied ${state.accessState.userId}"
                    )
                },
                onOpenAdminUnlock = { viewModel.openAdminDialog() }
            )
        }
    }

    // DIALOGS
    if (state.showWhatsAppBindDialog && !isLocked) {
        WhatsAppBindDialog(
            userId = state.accessState.userId,
            deviceId = state.accessState.deviceIdShort,
            onBind = { viewModel.bindWhatsApp(it) }
        )
    }

    if (state.showSeries6Popup && !isLocked) {
        Series6InputDialog(
            initialDigits = state.series6Input,
            strictNine = state.series6StrictNine,
            onDigitsChange = { viewModel.updateSeries6Input(it) },
            onToggleStrictNine = { viewModel.toggleSeries6StrictNine() },
            onDismiss = { viewModel.dismissSeries6Popup() }
        )
    }

    if (state.showDateLogDialog && !isLocked) {
        DateLogDialog(
            state = state,
            filteredNumbers = viewModel.getFilteredDateLogNumbers(),
            onPresetSelected = { viewModel.setDatePreset(it) },
            onCustomRangeSelected = { from, to -> viewModel.setCustomDateRange(from, to) },
            onCopyAll = { list -> ShareAndClipboardHelper.copyAllMatched(context, list) },
            onShareAll = { list ->
                ShareAndClipboardHelper.openWhatsAppChat(
                    context = context,
                    rawPhone = state.accessState.boundWhatsApp,
                    message = ShareAndClipboardHelper.buildMatchedShareText(list)
                )
            },
            onCopySingle = { item ->
                ShareAndClipboardHelper.copyText(
                    context = context,
                    label = "Ufone Number",
                    text = item.formatted,
                    toastMessage = "Copied ${item.formatted}"
                )
            },
            onDismiss = { viewModel.closeDateLog() }
        )
    }

    if (state.showAdminDialog) {
        AccountAndAdminDialog(
            accessState = state.accessState,
            isSyncing = state.isSyncingRemote,
            verifyPin = { viewModel.accessGuard.verifyAdminPin(it) },
            generateKey = { targetId, action -> viewModel.accessGuard.generateAdminKey(targetId, action) },
            onUpdateWhatsApp = { viewModel.updateWhatsAppFromAccount(it) },
            onApplyKey = { viewModel.applyActivationKey(it) },
            onSyncRemote = { viewModel.syncRemoteNow(showFeedback = true) },
            onSaveAdminSettings = { wa, url, pin -> viewModel.saveAdminSettings(wa, url, pin) },
            onDismiss = { viewModel.closeAdminDialog() }
        )
    }
}

@Composable
private fun TopHeaderBar(
    accessState: AccessState,
    onBadgeClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianDeep)
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(listOf(GoldBright, OrangeGlow)),
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.sim_card_launcher_icon_1796239934737),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = stringResource(R.string.app_header_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = GoldBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = accessState.remoteStatusNote,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = if (accessState.isSubscribed) EmeraldStart else GoldMuted,
                    maxLines = 1
                )
            }
        }

        Surface(
            onClick = onBadgeClick,
            shape = RoundedCornerShape(10.dp),
            color = GoldContainer,
            border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(GoldPrimary, OrangeGlow))),
            modifier = Modifier.testTag("user_id_badge")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = stringResource(R.string.cd_user_id_badge),
                    tint = GoldBright,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "ID: ${accessState.userId}",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = GoldBright
                )
            }
        }
    }
}

@Composable
private fun LiveStatusStrip(state: BmnUiState) {
    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val borderBrush = if (state.isRunning) {
        Brush.horizontalGradient(listOf(EmeraldStart, GoldPrimary, OrangeGlow))
    } else {
        Brush.horizontalGradient(listOf(GoldMuted.copy(alpha = 0.7f), OrangeGlow.copy(alpha = 0.6f)))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .border(1.2.dp, borderBrush, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(
                        if (state.isRunning) EmeraldStart.copy(alpha = pulseAlpha) else CrimsonStop
                    )
            )
            Spacer(modifier = Modifier.width(7.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (state.isRunning) stringResource(R.string.status_running) else stringResource(R.string.status_stopped),
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (state.isRunning) EmeraldStart else CrimsonStop
                    )
                    Text(
                        text = "  ·  Selected: ${state.selectedSeries.shortName}",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                        color = GoldBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = state.siteStatus,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Live pure series query badge (ONLY digits — never prefix looping!)
        val displayQuery = state.currentQuery.ifBlank {
            SeriesGenerator.queryAt(
                mode = state.selectedSeries,
                stepIndex = 0,
                series5Variant = state.series5Variant,
                series6Input = state.series6Input
            ).ifBlank { "----" }
        }

        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianDeep)
                .border(1.dp, if (state.isRunning) OrangeGlow else ObsidianBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = displayQuery,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (state.isRunning) GoldBright else TextMuted,
                letterSpacing = 1.sp
            )
            Text(
                text = if (state.isRunning) "STEP #${state.stepCount}" else "READY",
                fontFamily = MonoFontFamily,
                fontSize = 8.5.sp,
                color = if (state.isRunning) OrangeBright else TextMuted
            )
        }
    }
}

@Composable
private fun PrimaryControlRow(
    isRunning: Boolean,
    showWebView: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onToggleWeb: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onStart,
            enabled = !isRunning,
            shape = RoundedCornerShape(11.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldStart,
                contentColor = ObsidianDeep,
                disabledContainerColor = EmeraldDark.copy(alpha = 0.55f),
                disabledContentColor = TextMuted
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1.1f)
                .height(48.dp)
                .testTag("start_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = stringResource(R.string.action_start),
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }

        Button(
            onClick = onStop,
            enabled = isRunning,
            shape = RoundedCornerShape(11.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CrimsonStop,
                contentColor = Color.White,
                disabledContainerColor = CrimsonDark.copy(alpha = 0.55f),
                disabledContentColor = TextMuted
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1.1f)
                .height(48.dp)
                .testTag("stop_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = stringResource(R.string.action_stop),
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }

        OutlinedButton(
            onClick = onToggleWeb,
            shape = RoundedCornerShape(11.dp),
            border = BorderStroke(
                width = 1.4.dp,
                brush = Brush.horizontalGradient(
                    if (showWebView) listOf(OrangeGlow, GoldBright) else listOf(GoldMuted, OrangeGlow)
                )
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (showWebView) OrangeGlow.copy(alpha = 0.24f) else ObsidianCard,
                contentColor = if (showWebView) GoldBright else GoldPrimary
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1.0f)
                .height(48.dp)
                .testTag("ufone_web_button")
        ) {
            Icon(
                imageVector = if (showWebView) Icons.Rounded.ListAlt else Icons.Rounded.Language,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (showWebView) stringResource(R.string.action_live_list) else stringResource(R.string.action_ufone_web),
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpeedAndWaRow(
    activeSpeed: SpeedMode,
    waAutoOpen: Boolean,
    onSelectSpeed: (SpeedMode) -> Unit,
    onToggleWaAuto: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 3-Speed Segmented Pill Bar
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianCard)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            SpeedMode.entries.forEach { speed ->
                val selected = speed == activeSpeed
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            if (selected) {
                                Brush.horizontalGradient(listOf(OrangeGlow, GoldPrimary))
                            } else {
                                SolidColor(Color.Transparent)
                            }
                        )
                        .clickable { onSelectSpeed(speed) }
                        .padding(vertical = 5.dp)
                        .testTag("speed_${speed.name.lowercase(Locale.US)}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = speed.label,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (selected) ObsidianDeep else TextSecondary
                        )
                        Text(
                            text = speed.subtitle,
                            fontFamily = MonoFontFamily,
                            fontSize = 8.sp,
                            color = if (selected) ObsidianDeep.copy(alpha = 0.8f) else TextMuted
                        )
                    }
                }
            }
        }

        // Compact WA AUTO toggle chip
        Surface(
            onClick = onToggleWaAuto,
            shape = RoundedCornerShape(10.dp),
            color = if (waAutoOpen) WhatsAppDark else ObsidianCard,
            border = BorderStroke(
                1.dp,
                if (waAutoOpen) WhatsAppGreen else ObsidianBorder
            ),
            modifier = Modifier.testTag("wa_auto_toggle")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "WA AUTO",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = if (waAutoOpen) WhatsAppGreen else TextMuted
                )
                Text(
                    text = if (waAutoOpen) "ON" else "OFF",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = if (waAutoOpen) Color.White else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SeriesGridSection(
    selectedSeries: SeriesMode,
    series5Variant: Series5Variant,
    series6Input: String,
    series6StrictNine: Boolean,
    onSelectSeries: (SeriesMode) -> Unit,
    onSelectSeries5Variant: (Series5Variant) -> Unit,
    onSeries6InputChange: (String) -> Unit,
    onOpenSeries6Popup: () -> Unit,
    onToggleStrictNine: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        val rows = listOf(
            SeriesMode.SERIES_1 to SeriesMode.SERIES_2,
            SeriesMode.SERIES_3 to SeriesMode.SERIES_4,
            SeriesMode.SERIES_5 to SeriesMode.SERIES_6
        )

        rows.forEach { (left, right) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SeriesCardButton(
                    mode = left,
                    isSelected = selectedSeries == left,
                    series5Variant = series5Variant,
                    series6Input = series6Input,
                    onClick = { onSelectSeries(left) },
                    onToggleSeries5Variant = {
                        val next = if (series5Variant == Series5Variant.TRIPLE_222) {
                            Series5Variant.TRIPLE_000
                        } else {
                            Series5Variant.TRIPLE_222
                        }
                        onSelectSeries5Variant(next)
                    },
                    modifier = Modifier.weight(1f)
                )
                SeriesCardButton(
                    mode = right,
                    isSelected = selectedSeries == right,
                    series5Variant = series5Variant,
                    series6Input = series6Input,
                    onClick = { onSelectSeries(right) },
                    onToggleSeries5Variant = {},
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Sleek inline 4-7 digit input bar when 6: 9-SERIES +1 is active
        AnimatedVisibility(visible = selectedSeries == SeriesMode.SERIES_6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianElevated)
                    .border(1.2.dp, Brush.horizontalGradient(listOf(OrangeGlow, GoldPrimary)), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Quick inline digit input
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(ObsidianDeep)
                        .border(1.dp, GoldPrimary, RoundedCornerShape(7.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    if (series6Input.isEmpty()) {
                        Text(
                            text = "4-7 digits",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = series6Input,
                        onValueChange = onSeries6InputChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        cursorBrush = SolidColor(GoldBright),
                        textStyle = TextStyle(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = GoldBright,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("series6_inline_input")
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = SeriesGenerator.previewSeries6(series6Input),
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        color = GoldBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (series6StrictNine) "Filter: 03309–03379 + match anywhere" else "Filter: 0330–0337 + match anywhere",
                        fontSize = 8.5.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Filter chip (033X-9 default ON, toggleable)
                Surface(
                    onClick = onToggleStrictNine,
                    shape = RoundedCornerShape(7.dp),
                    color = if (series6StrictNine) OrangeGlow.copy(alpha = 0.25f) else ObsidianCard,
                    border = BorderStroke(1.dp, if (series6StrictNine) OrangeGlow else ObsidianBorder),
                    modifier = Modifier.testTag("series6_nine_filter")
                ) {
                    Text(
                        text = if (series6StrictNine) "033X-9" else "ANY",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = if (series6StrictNine) GoldBright else TextSecondary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                    )
                }

                IconButton(
                    onClick = onOpenSeries6Popup,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit_series6),
                        tint = GoldBright,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesCardButton(
    mode: SeriesMode,
    isSelected: Boolean,
    series5Variant: Series5Variant,
    series6Input: String,
    onClick: () -> Unit,
    onToggleSeries5Variant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderBrush = if (isSelected) {
        Brush.horizontalGradient(listOf(OrangeGlow, GoldBright, OrangeGlow))
    } else {
        Brush.horizontalGradient(listOf(GoldMuted.copy(alpha = 0.45f), ObsidianBorder))
    }

    val bgBrush = if (isSelected) {
        Brush.linearGradient(listOf(Color(0xFF3A2107), Color(0xFF23170A)))
    } else {
        Brush.linearGradient(listOf(ObsidianCard, ObsidianSurface))
    }

    val subtitle = when (mode) {
        SeriesMode.SERIES_5 -> if (series5Variant == Series5Variant.TRIPLE_222) {
            "0101222 → 9898999"
        } else {
            "0101000 → 9898999"
        }
        SeriesMode.SERIES_6 -> if (series6Input.length in 4..7) {
            "Start: $series6Input (+1)"
        } else {
            "Tap to enter 4–7 digits"
        }
        else -> mode.title
    }

    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgBrush)
            .border(if (isSelected) 1.6.dp else 1.dp, borderBrush, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("series_button_${mode.numberBadge}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isSelected) OrangeGlow else ObsidianElevated)
                .border(1.dp, if (isSelected) GoldBright else GoldMuted.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = mode.numberBadge,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (isSelected) Color.White else GoldPrimary
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (mode == SeriesMode.SERIES_6) "9-SERIES +1" else "SERIES ${mode.numberBadge}",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = if (isSelected) GoldBright else GoldPrimary,
                    maxLines = 1
                )
                if (mode == SeriesMode.SERIES_5) {
                    Text(
                        text = series5Variant.label,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        color = ObsidianDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) GoldBright else GoldMuted)
                            .clickable(onClick = onToggleSeries5Variant)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
                color = if (isSelected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DesktopDisplayPanel(
    modifier: Modifier,
    state: BmnUiState,
    scannerEngine: UfoneWebScannerEngine,
    onToggleWeb: () -> Unit,
    onClearMatches: () -> Unit,
    onCopyAll: () -> Unit,
    onCopySingle: (MatchedNumber) -> Unit,
    onShareSingle: (MatchedNumber) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showJumpToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    // Smooth auto-scroll to newest matched number when near top
    LaunchedEffect(state.matchedNumbers.size) {
        if (state.matchedNumbers.isNotEmpty() && listState.firstVisibleItemIndex <= 1) {
            listState.animateScrollToItem(0)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(ObsidianSurface)
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(listOf(OrangeGlow, GoldPrimary.copy(alpha = 0.7f), OrangeGlow)),
                shape = RoundedCornerShape(13.dp)
            )
    ) {
        // Panel Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianElevated)
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.showWebView) {
                        "UFONE LIVE WEBSITE"
                    } else {
                        "MATCHED NUMBERS: ${state.matchedNumbers.size} FOUND"
                    },
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = GoldBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (!state.showWebView && state.matchedNumbers.isNotEmpty()) {
                    Surface(
                        onClick = onCopyAll,
                        shape = RoundedCornerShape(6.dp),
                        color = GoldContainer,
                        border = BorderStroke(1.dp, GoldPrimary)
                    ) {
                        Text(
                            text = "COPY ALL",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = GoldBright,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                if (state.showWebView) {
                    Surface(
                        onClick = { scannerEngine.reloadPortal() },
                        shape = RoundedCornerShape(6.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, GoldMuted)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reload Website",
                                tint = GoldBright,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "RELOAD",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = GoldBright
                            )
                        }
                    }
                }

                Surface(
                    onClick = onToggleWeb,
                    shape = RoundedCornerShape(6.dp),
                    color = if (state.showWebView) OrangeGlow else ObsidianCard,
                    border = BorderStroke(1.dp, OrangeGlow)
                ) {
                    Text(
                        text = if (state.showWebView) "AVAILABLE LIST" else "UFONE WEBSITE",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (state.showWebView) Color.White else OrangeBright,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                if (!state.showWebView && state.matchedNumbers.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(CrimsonDark.copy(alpha = 0.6f))
                            .clickable(onClick = onClearMatches)
                            .testTag("clear_matches_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_clear_matches),
                            tint = Color(0xFFFF8A80),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Dual Layer Body: WebView ALWAYS attached for uninterrupted background searching!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ObsidianDeep)
        ) {
            // Persistent Live Ufone WebView Layer
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        val wv = scannerEngine.webView
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        addView(
                            wv,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (state.showWebView) 1f else 0.01f)
            )

            // Desktop Matched Numbers Layer (Covers WebView cleanly when showWebView == false)
            if (!state.showWebView) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianDeep)
                ) {
                    if (state.matchedNumbers.isEmpty()) {
                        EmptyMatchedDesktopState(
                            isRunning = state.isRunning,
                            selectedSeries = state.selectedSeries,
                            currentQuery = state.currentQuery
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("matched_numbers_list"),
                            contentPadding = PaddingValues(6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            itemsIndexed(
                                items = state.matchedNumbers,
                                key = { _, item -> item.rawDigits }
                            ) { index, item ->
                                MatchedNumberRowCard(
                                    serialNumber = state.matchedNumbers.size - index,
                                    item = item,
                                    onCopy = { onCopySingle(item) },
                                    onShare = { onShareSingle(item) }
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showJumpToTop,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    scope.launch { listState.animateScrollToItem(0) }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = OrangeGlow,
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = stringResource(R.string.cd_scroll_top),
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "LATEST",
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.5.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMatchedDesktopState(
    isRunning: Boolean,
    selectedSeries: SeriesMode,
    currentQuery: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (isRunning) {
            CircularProgressIndicator(
                color = GoldPrimary,
                trackColor = ObsidianElevated,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "SCANNING UFONE BMN LIVE · ${currentQuery.ifBlank { selectedSeries.shortName }}",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = GoldBright,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Matching 11-digit available numbers appear right here automatically.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.SimCard,
                contentDescription = null,
                tint = GoldMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "SELECT SERIES & TAP START",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = GoldPrimary
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Available Ufone numbers matching your active search digits appear here with 1-tap Copy & WhatsApp.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MatchedNumberRowCard(
    serialNumber: Int,
    item: MatchedNumber,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val timeText = remember(item.timestampMs) {
        SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(item.timestampMs))
    }

    // Highlight exact matched query digits anywhere inside the formatted 11-digit number
    val highlightedNumber = remember(item.formatted, item.matchedQuery) {
        buildHighlightedNumber(item.formatted, item.matchedQuery)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(ObsidianCard)
            .border(1.dp, GoldMuted.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
            .clickable(onClick = onCopy)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Glowing left accent stripe
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Brush.verticalGradient(listOf(OrangeGlow, GoldBright)))
        )
        Spacer(modifier = Modifier.width(7.dp))

        // Serial badge
        Text(
            text = "#$serialNumber",
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = OrangeBright,
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(ObsidianDeep)
                .padding(horizontal = 5.dp, vertical = 2.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlightedNumber,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
            Text(
                text = "${item.seriesLabel} · Match: ${item.matchedQuery} · $timeText",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            onClick = onCopy,
            shape = RoundedCornerShape(7.dp),
            color = GoldContainer,
            border = BorderStroke(1.dp, GoldPrimary)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.cd_copy_number),
                    tint = GoldBright,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.action_copy),
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = GoldBright
                )
            }
        }

        Spacer(modifier = Modifier.width(5.dp))

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(WhatsAppDark)
                .border(1.dp, WhatsAppGreen, RoundedCornerShape(7.dp))
                .clickable(onClick = onShare),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(R.string.cd_share_whatsapp),
                tint = WhatsAppGreen,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private fun buildHighlightedNumber(formatted: String, query: String) = buildAnnotatedString {
    val cleanQuery = query.filter { it.isDigit() }
    val digitsOnly = formatted.filter { it.isDigit() }
    val matchStartDigit = if (cleanQuery.isNotEmpty()) digitsOnly.indexOf(cleanQuery) else -1
    val matchEndDigit = if (matchStartDigit >= 0) matchStartDigit + cleanQuery.length else -1

    var digitIdx = 0
    for (ch in formatted) {
        if (ch.isDigit()) {
            val isMatch = digitIdx in matchStartDigit until matchEndDigit
            withStyle(
                SpanStyle(
                    color = if (isMatch) GoldBright else TextPrimary,
                    background = if (isMatch) Color(0x33FF6D00) else Color.Transparent
                )
            ) {
                append(ch)
            }
            digitIdx++
        } else {
            withStyle(SpanStyle(color = GoldMuted)) {
                append(ch)
            }
        }
    }
}

@Composable
private fun BottomActionDock(
    matchedCount: Int,
    onOpenDateLog: () -> Unit,
    onCopyAll: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onOpenDateLog,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.2.dp, GoldMuted),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = ObsidianCard,
                contentColor = GoldBright
            ),
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("date_log_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.action_date_log),
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }

        Button(
            onClick = onCopyAll,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GoldPrimary,
                contentColor = ObsidianDeep
            ),
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier
                .weight(1.1f)
                .height(48.dp)
                .testTag("copy_all_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (matchedCount > 0) "COPY ($matchedCount)" else stringResource(R.string.action_copy_all),
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }

        Button(
            onClick = onShareWhatsApp,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = WhatsAppGreen,
                contentColor = ObsidianDeep
            ),
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("whatsapp_share_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.action_whatsapp),
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BlurredAccessLockOverlay(
    accessState: AccessState,
    isSyncing: Boolean,
    onContactAdmin: () -> Unit,
    onCheckStatus: () -> Unit,
    onApplyKey: (String) -> Unit,
    onCopyId: () -> Unit,
    onOpenAdminUnlock: () -> Unit
) {
    var activationKey by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9050810))
            .clickable(enabled = true, onClick = {})
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ObsidianCard)
                .border(2.dp, Brush.linearGradient(listOf(OrangeGlow, GoldBright, OrangeGlow)), RoundedCornerShape(18.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(OrangeGlow.copy(alpha = 0.2f))
                    .border(1.5.dp, OrangeGlow, CircleShape)
                    .clickable(onClick = onOpenAdminUnlock),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = GoldBright,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = accessState.lockTitle,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = GoldBright,
                textAlign = TextAlign.Center
            )

            Text(
                text = accessState.lockReason,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Surface(
                onClick = onCopyId,
                shape = RoundedCornerShape(10.dp),
                color = ObsidianDeep,
                border = BorderStroke(1.dp, GoldPrimary)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "YOUR ID: ${accessState.userId}",
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = GoldBright
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy User ID",
                        tint = GoldPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Button(
                onClick = onContactAdmin,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WhatsAppGreen,
                    contentColor = ObsidianDeep
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("contact_admin_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_contact_admin),
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            OutlinedButton(
                onClick = onCheckStatus,
                enabled = !isSyncing,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GoldPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        color = GoldBright,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.action_check_status),
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = GoldBright
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = activationKey,
                    onValueChange = { activationKey = it.uppercase(Locale.US) },
                    placeholder = { Text("HYD-30-XXXXXXXX", fontSize = 11.sp, color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onApplyKey(activationKey) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = ObsidianDeep
                    ),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_activate),
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
