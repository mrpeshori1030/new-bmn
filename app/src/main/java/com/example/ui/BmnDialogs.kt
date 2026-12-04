package com.example.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.engine.SeriesGenerator
import com.example.model.AccessState
import com.example.model.DateFilterPreset
import com.example.model.MatchedNumber
import com.example.ui.theme.CrimsonStop
import com.example.ui.theme.DisplayFontFamily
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
import com.example.ui.theme.OrangeGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WhatsAppGreen
import com.example.util.ShareAndClipboardHelper
import com.example.viewmodel.BmnUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun RegistrationBindDialog(
    userId: String,
    deviceId: String,
    onBind: (phone: String, email: String, appPassword: String) -> Unit
) {
    val context = LocalContext.current
    var phone by remember { mutableStateOf("") }
    var gmail by remember { mutableStateOf("") }
    var appPassword by remember { mutableStateOf("") }

    val phoneReady = phone.filter { it.isDigit() }.length >= 10
    val gmailReady = gmail.contains("@") && gmail.substringAfter("@").contains(".")
    val canProceed = phoneReady && gmailReady

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianCard)
                .border(1.6.dp, Brush.linearGradient(listOf(GoldPrimary, OrangeGlow)), RoundedCornerShape(16.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = GoldBright,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "ONE-DEVICE REGISTRATION",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = GoldBright
                )
            }

            Text(
                text = "Enter BOTH your WhatsApp number & Gmail address to start your 7-day free trial. Matched numbers will show live and can be sent directly to your Gmail & WhatsApp.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                color = TextSecondary
            )

            Text(
                text = "ID: $userId  ·  $deviceId",
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                color = GoldPrimary
            )

            // 1. REQUIRED WHATSAPP NUMBER
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                label = { Text("WhatsApp Number (Required) *", color = GoldMuted, fontSize = 11.sp) },
                placeholder = { Text("03331234567", color = TextMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WhatsAppGreen,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("whatsapp_bind_input")
            )

            // 2. REQUIRED GMAIL ADDRESS
            OutlinedTextField(
                value = gmail,
                onValueChange = { gmail = it.trim().take(80) },
                label = { Text("Gmail Address (Required) *", color = GoldMuted, fontSize = 11.sp) },
                placeholder = { Text("yourname@gmail.com", color = TextMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gmail_bind_input")
            )

            // 3. OPTIONAL 16-DIGIT GOOGLE APP PASSWORD + DIRECT BUTTON
            OutlinedTextField(
                value = appPassword,
                onValueChange = { appPassword = it.take(32) },
                label = { Text("16-Digit Gmail Code (Optional · Auto Inbox)", color = GoldMuted, fontSize = 10.5.sp) },
                placeholder = { Text("Paste 16-digit Google App Password", color = TextMuted) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OrangeGlow,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gmail_app_password_input")
            )

            OutlinedButton(
                onClick = { ShareAndClipboardHelper.openGoogleAppPasswordsPage(context) },
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.2.dp, OrangeGlow),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF2B1508),
                    contentColor = GoldBright
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("get_16digit_code_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = GoldBright,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "GET 16-DIGIT GMAIL CODE (OPTIONAL)",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp
                )
                Spacer(modifier = Modifier.width(5.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = OrangeGlow,
                    modifier = Modifier.size(14.dp)
                )
            }

            Text(
                text = "Tap button above to open Google App Passwords, copy the 16-digit code & paste here for auto inbox delivery (optional). Both WhatsApp & Gmail are required to continue.",
                fontSize = 9.5.sp,
                color = TextMuted
            )

            Button(
                onClick = { onBind(phone, gmail, appPassword) },
                enabled = canProceed,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = ObsidianDeep,
                    disabledContainerColor = ObsidianElevated,
                    disabledContentColor = TextMuted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("registration_bind_submit")
            ) {
                Text(
                    text = if (canProceed) "REGISTER & START 7-DAY TRIAL" else "FILL WHATSAPP & GMAIL FIRST",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@Composable
fun Series6InputDialog(
    initialDigits: String,
    strictNine: Boolean,
    onDigitsChange: (String) -> Unit,
    onToggleStrictNine: () -> Unit,
    onDismiss: () -> Unit
) {
    var digits by remember(initialDigits) { mutableStateOf(initialDigits) }
    val valid = digits.length in 4..7

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianCard)
                .border(1.6.dp, Brush.linearGradient(listOf(OrangeGlow, GoldBright)), RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "6: 9-SERIES +1 DIGITS",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = GoldBright
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog),
                        tint = TextSecondary
                    )
                }
            }

            Text(
                text = "Enter 4 to 7 starting digits (e.g. 2324). After you tap START, the engine searches +1 sequentially (2324 → 2325 → 2326...) until you press STOP.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            OutlinedTextField(
                value = digits,
                onValueChange = {
                    val clean = it.filter { ch -> ch.isDigit() }.take(7)
                    digits = clean
                    onDigitsChange(clean)
                },
                label = { Text("Enter 4–7 Digits", color = GoldMuted) },
                placeholder = { Text("e.g. 2324", color = TextMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OrangeGlow,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = GoldBright,
                    unfocusedTextColor = GoldBright
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("series6_popup_input")
            )

            Text(
                text = "Sequence: ${SeriesGenerator.previewSeries6(digits)}",
                fontFamily = MonoFontFamily,
                fontSize = 11.5.sp,
                color = if (valid) EmeraldStart else TextMuted
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianDeep)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Strict 03309–03379 (Code + 9)",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = GoldBright
                    )
                    Text(
                        text = "Code followed by 9; your digits anywhere in 11 digits",
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = strictNine,
                    onCheckedChange = { onToggleStrictNine() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianDeep,
                        checkedTrackColor = GoldPrimary
                    )
                )
            }

            Button(
                onClick = onDismiss,
                enabled = valid,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = ObsidianDeep
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("series6_save_button")
            ) {
                Text(
                    text = "SAVE & READY (PRESS START TO RUN)",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@Composable
fun DateLogDialog(
    state: BmnUiState,
    filteredNumbers: List<MatchedNumber>,
    onPresetSelected: (DateFilterPreset) -> Unit,
    onCustomRangeSelected: (Long, Long) -> Unit,
    onCopyAll: (List<MatchedNumber>) -> Unit,
    onShareWhatsApp: (List<MatchedNumber>) -> Unit,
    onShareGmail: (List<MatchedNumber>) -> Unit,
    onCopySingle: (MatchedNumber) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val rowTimeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    fun openPicker(isFrom: Boolean) {
        val currentMs = if (isFrom) state.customFromDateMs else state.customToDateMs
        val cal = Calendar.getInstance().apply { timeInMillis = currentMs }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val picked = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                    if (isFrom) {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    } else {
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }
                }.timeInMillis
                if (isFrom) {
                    onCustomRangeSelected(picked, maxOf(picked, state.customToDateMs))
                } else {
                    onCustomRangeSelected(minOf(state.customFromDateMs, picked), picked)
                }
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianCard)
                .border(1.6.dp, Brush.linearGradient(listOf(GoldPrimary, OrangeGlow)), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = GoldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "DATE LOG (${filteredNumbers.size})",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = GoldBright
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog),
                        tint = TextSecondary
                    )
                }
            }

            // Preset chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    DateFilterPreset.ALL to "ALL DATES",
                    DateFilterPreset.TODAY to "TODAY",
                    DateFilterPreset.CUSTOM to "FROM → TO"
                ).forEach { (preset, label) ->
                    val active = state.dateFilterPreset == preset
                    Surface(
                        onClick = { onPresetSelected(preset) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) OrangeGlow else ObsidianDeep,
                        border = BorderStroke(1.dp, if (active) GoldBright else ObsidianBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = label,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (active) Color.White else TextSecondary,
                            modifier = Modifier.padding(vertical = 8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            if (state.dateFilterPreset == DateFilterPreset.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { openPicker(isFrom = true) },
                        border = BorderStroke(1.dp, GoldPrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "FROM: ${dateFmt.format(Date(state.customFromDateMs))}",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = GoldBright
                        )
                    }
                    OutlinedButton(
                        onClick = { openPicker(isFrom = false) },
                        border = BorderStroke(1.dp, GoldPrimary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "TO: ${dateFmt.format(Date(state.customToDateMs))}",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = GoldBright
                        )
                    }
                }
            }

            // Results list
            if (filteredNumbers.isEmpty()) {
                Text(
                    text = "No available numbers saved in this date range.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianDeep)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp)),
                    contentPadding = PaddingValues(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredNumbers, key = { it.rawDigits }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(ObsidianElevated)
                                .clickable { onCopySingle(item) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = item.formatted,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = GoldBright
                                )
                                Text(
                                    text = "${item.seriesLabel} · ${rowTimeFmt.format(Date(item.timestampMs))}",
                                    fontSize = 9.5.sp,
                                    color = TextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy",
                                tint = GoldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { onCopyAll(filteredNumbers) },
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = ObsidianDeep
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text(
                        text = "COPY (${filteredNumbers.size})",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = { onShareWhatsApp(filteredNumbers) },
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = ObsidianDeep
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text(
                        text = "WHATSAPP",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = { onShareGmail(filteredNumbers) },
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OrangeGlow,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text(
                        text = "GMAIL",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AccountAndAdminDialog(
    accessState: AccessState,
    isSyncing: Boolean,
    isSendingTestEmail: Boolean,
    verifyPin: (String) -> Boolean,
    generateKey: (String, String) -> String,
    onUpdateAccount: (phone: String, email: String, appPassword: String?) -> Unit,
    onSendTestGmail: () -> Unit,
    onApplyKey: (String) -> Unit,
    onSyncRemote: () -> Unit,
    onSaveAdminSettings: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(0) } // 0 = Account, 1 = Admin
    var userWaInput by remember(accessState.boundWhatsApp) { mutableStateOf(accessState.boundWhatsApp) }
    var userGmailInput by remember(accessState.boundGmail) { mutableStateOf(accessState.boundGmail) }
    var appPassInput by remember { mutableStateOf("") }
    var keyInput by remember { mutableStateOf("") }

    // Admin tab states
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var isAdminUnlocked by remember { mutableStateOf(false) }
    var customerIdInput by remember { mutableStateOf("") }
    var generatedKey by remember { mutableStateOf("") }
    var adminWaInput by remember(accessState.adminWhatsApp) { mutableStateOf(accessState.adminWhatsApp) }
    var remoteUrlInput by remember(accessState.remoteControlUrl) { mutableStateOf(accessState.remoteControlUrl) }
    var newPinInput by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianCard)
                .border(1.6.dp, Brush.linearGradient(listOf(GoldPrimary, OrangeGlow)), RoundedCornerShape(16.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ACCOUNT & CONTROL",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = GoldBright
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_dialog),
                        tint = TextSecondary
                    )
                }
            }

            // Tab Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0 to "MY ACCOUNT", 1 to "ADMIN").forEach { (idx, label) ->
                    val selected = activeTab == idx
                    Surface(
                        onClick = { activeTab = idx },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) OrangeGlow else ObsidianDeep,
                        border = BorderStroke(1.dp, if (selected) GoldBright else ObsidianBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = label,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (selected) Color.White else TextSecondary,
                            modifier = Modifier.padding(vertical = 8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            if (activeTab == 0) {
                // MY ACCOUNT TAB
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianDeep)
                        .border(1.dp, GoldMuted.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ID: ${accessState.userId}",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = GoldBright
                        )
                        Surface(
                            onClick = {
                                ShareAndClipboardHelper.copyText(
                                    context,
                                    "User ID",
                                    accessState.userId,
                                    "Copied ${accessState.userId}"
                                )
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = GoldContainer
                        ) {
                            Text(
                                text = "COPY ID",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = GoldBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "Device: ${accessState.deviceIdShort} · Status: ${accessState.remoteStatusNote}",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }

                OutlinedTextField(
                    value = userWaInput,
                    onValueChange = { userWaInput = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                    label = { Text("Bound WhatsApp Number", color = GoldMuted) },
                    placeholder = { Text("03331234567", color = TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = WhatsAppGreen,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = userGmailInput,
                    onValueChange = { userGmailInput = it.trim().take(80) },
                    label = { Text("Bound Gmail Address", color = GoldMuted) },
                    placeholder = { Text("yourname@gmail.com", color = TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = appPassInput,
                    onValueChange = { appPassInput = it.take(32) },
                    label = {
                        Text(
                            if (accessState.hasGmailAppPassword) "16-Digit Gmail Code (Saved · Enter to change)"
                            else "16-Digit Gmail Code (Optional · Direct Auto-Send)",
                            color = GoldMuted,
                            fontSize = 10.5.sp
                        )
                    },
                    placeholder = { Text("Paste 16-digit Google App Password", color = TextMuted) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OrangeGlow,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { ShareAndClipboardHelper.openGoogleAppPasswordsPage(context) },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, OrangeGlow),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF2B1508),
                        contentColor = GoldBright
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = GoldBright, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("GET 16-DIGIT GMAIL CODE", fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = OrangeGlow, modifier = Modifier.size(13.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val passToSave = if (appPassInput.isNotBlank()) appPassInput else null
                            onUpdateAccount(userWaInput, userGmailInput, passToSave)
                            appPassInput = ""
                        },
                        border = BorderStroke(1.dp, GoldPrimary),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("SAVE", fontFamily = DisplayFontFamily, fontSize = 10.sp, color = GoldBright)
                    }
                    OutlinedButton(
                        onClick = onSendTestGmail,
                        enabled = !isSendingTestEmail,
                        border = BorderStroke(1.dp, EmeraldStart),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (isSendingTestEmail) "SENDING..." else "TEST MAIL",
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            color = EmeraldStart
                        )
                    }
                    OutlinedButton(
                        onClick = onSyncRemote,
                        enabled = !isSyncing,
                        border = BorderStroke(1.dp, OrangeGlow),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = OrangeGlow, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("SYNC", fontFamily = DisplayFontFamily, fontSize = 10.sp, color = GoldBright)
                    }
                }

                // Activation key box
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it.uppercase(Locale.US) },
                        label = { Text("Activation Key", color = GoldMuted) },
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
                        onClick = { onApplyKey(keyInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDeep),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text("APPLY", fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }

                Button(
                    onClick = {
                        ShareAndClipboardHelper.openWhatsAppChat(
                            context = context,
                            rawPhone = accessState.adminWhatsApp,
                            message = ShareAndClipboardHelper.buildAdminContactMessage(accessState)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = ObsidianDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CONTACT ADMIN (${accessState.adminWhatsApp})", fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            } else {
                // ADMIN TAB (PIN LOCKED — NO HINT SHOWN TO CUSTOMERS)
                if (!isAdminUnlocked) {
                    Text(
                        text = "Enter Admin PIN to generate customer keys or manage remote control.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            pinInput = it.filter { ch -> ch.isDigit() }.take(8)
                            pinError = false
                        },
                        label = { Text("Admin PIN", color = GoldMuted) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = pinError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OrangeGlow,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = GoldBright,
                            unfocusedTextColor = GoldBright
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError) {
                        Text("Incorrect PIN", color = CrimsonStop, fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            if (verifyPin(pinInput)) {
                                isAdminUnlocked = true
                                pinError = false
                            } else {
                                pinError = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDeep),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("UNLOCK ADMIN PANEL", fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else {
                    Text(
                        text = "GENERATE CUSTOMER DURATION KEY",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = GoldBright
                    )

                    OutlinedTextField(
                        value = customerIdInput,
                        onValueChange = { customerIdInput = it.uppercase(Locale.US) },
                        label = { Text("Customer ID (e.g. HYD-1A2B)", color = GoldMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = GoldBright,
                            unfocusedTextColor = GoldBright
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("7" to "+7D", "15" to "+15D", "30" to "+30D", "365" to "+365D", "OFF" to "OFF").forEach { (action, label) ->
                            val isOff = action == "OFF"
                            Surface(
                                onClick = {
                                    if (customerIdInput.isNotBlank()) {
                                        generatedKey = generateKey(customerIdInput, action)
                                    }
                                },
                                shape = RoundedCornerShape(7.dp),
                                color = if (isOff) CrimsonStop else GoldContainer,
                                border = BorderStroke(1.dp, if (isOff) CrimsonStop else GoldPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (isOff) Color.White else GoldBright,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    if (generatedKey.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianDeep)
                                .border(1.dp, EmeraldStart, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = EmeraldStart, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = generatedKey,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = EmeraldStart
                                )
                            }
                            IconButton(
                                onClick = {
                                    ShareAndClipboardHelper.copyText(context, "Admin Key", generatedKey, "Key copied!")
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Key", tint = GoldBright, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = {
                                    ShareAndClipboardHelper.openWhatsAppChat(
                                        context,
                                        "",
                                        "Hidayat BMN Activation Key for $customerIdInput:\n$generatedKey"
                                    )
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send Key", tint = WhatsAppGreen, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "ADMIN & GITHUB REMOTE SETTINGS",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = GoldPrimary
                    )

                    OutlinedTextField(
                        value = adminWaInput,
                        onValueChange = { adminWaInput = it },
                        label = { Text("Admin WhatsApp", color = GoldMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = remoteUrlInput,
                        onValueChange = { remoteUrlInput = it },
                        label = { Text("GitHub bmn_control.json URL", color = GoldMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { newPinInput = it.filter { ch -> ch.isDigit() }.take(8) },
                        label = { Text("Change Admin PIN (optional)", color = GoldMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onSaveAdminSettings(adminWaInput, remoteUrlInput, newPinInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDeep),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("SAVE ADMIN SETTINGS", fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}
