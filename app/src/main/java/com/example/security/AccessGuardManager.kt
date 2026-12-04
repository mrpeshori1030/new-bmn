package com.example.security

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.example.model.AccessState
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Manages:
 * - Unique persistent User ID (HYD-XXXX)
 * - One-Device Lock binding Gmail address to ANDROID_ID
 * - 7-Day Free Trial with anti-clock-rollback guard
 * - Offline signed Admin Keys (+7D, +15D, +30D, +365D, OFF) with editable PIN (default 7860)
 * - Remote GitHub Control override state
 */
class AccessGuardManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @SuppressLint("HardwareIds")
    private val androidId: String = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ANDROID_ID
    ) ?: "UNKNOWN_DEVICE"

    init {
        ensureInitialized()
    }

    private fun ensureInitialized() {
        val now = System.currentTimeMillis()
        if (!prefs.contains(KEY_USER_ID)) {
            val hash = sha256Hex("HYD_SEED:$androidId").uppercase(Locale.US)
            val id = "HYD-${hash.take(4)}"
            prefs.edit()
                .putString(KEY_USER_ID, id)
                .putString(KEY_DEVICE_HASH, hash.substring(4, 12))
                .putLong(KEY_FIRST_LAUNCH_MS, now)
                .putLong(KEY_MAX_SEEN_WALL_MS, now)
                .putLong(KEY_MAX_ELAPSED_MS, SystemClock.elapsedRealtime())
                .putString(KEY_ADMIN_WHATSAPP, AccessState.DEFAULT_ADMIN_WHATSAPP)
                .putString(KEY_REMOTE_URL, AccessState.DEFAULT_REMOTE_CONTROL_URL)
                .putString(KEY_ADMIN_PIN, DEFAULT_ADMIN_PIN)
                .apply()
        } else {
            // Update high-water clock mark to defeat backwards clock tampering
            val maxSeen = prefs.getLong(KEY_MAX_SEEN_WALL_MS, now)
            if (now > maxSeen) {
                prefs.edit().putLong(KEY_MAX_SEEN_WALL_MS, now).apply()
            }
            val currentElapsed = SystemClock.elapsedRealtime()
            val lastElapsed = prefs.getLong(KEY_MAX_ELAPSED_MS, currentElapsed)
            if (currentElapsed > lastElapsed) {
                val delta = currentElapsed - lastElapsed
                val estimatedWall = maxOf(now, maxSeen + delta)
                prefs.edit()
                    .putLong(KEY_MAX_ELAPSED_MS, currentElapsed)
                    .putLong(KEY_MAX_SEEN_WALL_MS, estimatedWall)
                    .apply()
            } else {
                prefs.edit().putLong(KEY_MAX_ELAPSED_MS, currentElapsed).apply()
            }
        }
    }

    fun getUserId(): String = prefs.getString(KEY_USER_ID, "HYD-0000") ?: "HYD-0000"

    fun getDeviceIdShort(): String = "DEV-${prefs.getString(KEY_DEVICE_HASH, "00000000") ?: "00000000"}"

    fun getBoundWhatsApp(): String = prefs.getString(KEY_BOUND_WA, "") ?: ""

    fun getBoundGmail(): String = prefs.getString(KEY_BOUND_GMAIL, "") ?: ""

    fun isAccountRegistered(): Boolean =
        getBoundWhatsApp().isNotBlank() && getBoundGmail().isNotBlank()

    fun getGmailAppPassword(): String = prefs.getString(KEY_GMAIL_APP_PASS, "") ?: ""

    fun hasGmailAppPassword(): Boolean = getGmailAppPassword().length >= 8

    fun bindAccount(
        rawPhone: String,
        rawEmail: String,
        rawAppPassword: String = ""
    ): Result<Pair<String, String>> {
        val cleanedPhone = normalizePhone(rawPhone)
        if (cleanedPhone.length < 10) {
            return Result.failure(IllegalArgumentException("Enter a valid WhatsApp number (e.g. 03331234567)"))
        }
        val cleanedEmail = normalizeEmail(rawEmail)
        if (!isValidEmail(cleanedEmail)) {
            return Result.failure(IllegalArgumentException("Enter a valid Gmail address (e.g. name@gmail.com)"))
        }
        val existingDevice = prefs.getString(KEY_BOUND_DEVICE, "") ?: ""
        if (existingDevice.isNotBlank() && existingDevice != androidId && isAccountRegistered()) {
            return Result.failure(IllegalStateException("This account is locked to another device."))
        }
        val cleanPass = rawAppPassword.filterNot { it.isWhitespace() }
        val edit = prefs.edit()
            .putString(KEY_BOUND_WA, cleanedPhone)
            .putString(KEY_BOUND_GMAIL, cleanedEmail)
            .putString(KEY_BOUND_DEVICE, androidId)
        if (cleanPass.isNotEmpty()) {
            edit.putString(KEY_GMAIL_APP_PASS, cleanPass)
        }
        edit.apply()
        return Result.success(cleanedPhone to cleanedEmail)
    }

    fun updateAccountOnSameDevice(
        rawPhone: String,
        rawEmail: String,
        rawAppPassword: String? = null
    ): Result<Pair<String, String>> {
        val cleanedPhone = normalizePhone(rawPhone)
        if (cleanedPhone.length < 10) {
            return Result.failure(IllegalArgumentException("Enter a valid WhatsApp number"))
        }
        val cleanedEmail = normalizeEmail(rawEmail)
        if (!isValidEmail(cleanedEmail)) {
            return Result.failure(IllegalArgumentException("Enter a valid Gmail address"))
        }
        val edit = prefs.edit()
            .putString(KEY_BOUND_WA, cleanedPhone)
            .putString(KEY_BOUND_GMAIL, cleanedEmail)
            .putString(KEY_BOUND_DEVICE, androidId)
        if (rawAppPassword != null) {
            val cleanPass = rawAppPassword.filterNot { it.isWhitespace() }
            if (cleanPass.isEmpty()) {
                edit.remove(KEY_GMAIL_APP_PASS)
            } else {
                edit.putString(KEY_GMAIL_APP_PASS, cleanPass)
            }
        }
        edit.apply()
        return Result.success(cleanedPhone to cleanedEmail)
    }

    fun getAdminWhatsApp(): String =
        prefs.getString(KEY_ADMIN_WHATSAPP, AccessState.DEFAULT_ADMIN_WHATSAPP)
            ?.takeIf { it.isNotBlank() } ?: AccessState.DEFAULT_ADMIN_WHATSAPP

    fun setAdminWhatsApp(phone: String) {
        val cleaned = phone.trim()
        if (cleaned.isNotEmpty()) {
            prefs.edit().putString(KEY_ADMIN_WHATSAPP, cleaned).apply()
        }
    }

    fun getRemoteControlUrl(): String =
        prefs.getString(KEY_REMOTE_URL, AccessState.DEFAULT_REMOTE_CONTROL_URL)
            ?.takeIf { it.isNotBlank() } ?: AccessState.DEFAULT_REMOTE_CONTROL_URL

    fun setRemoteControlUrl(url: String) {
        prefs.edit().putString(KEY_REMOTE_URL, url.trim()).apply()
    }

    fun verifyAdminPin(pin: String): Boolean {
        val saved = prefs.getString(KEY_ADMIN_PIN, DEFAULT_ADMIN_PIN) ?: DEFAULT_ADMIN_PIN
        return pin.trim() == saved
    }

    fun updateAdminPin(newPin: String): Boolean {
        val clean = newPin.trim()
        if (clean.length < 4) return false
        prefs.edit().putString(KEY_ADMIN_PIN, clean).apply()
        return true
    }

    /**
     * Generates a cryptographically signed key for a specific customer [targetUserId].
     * action: "7", "15", "30", "365", or "OFF"
     */
    fun generateAdminKey(targetUserId: String, action: String): String {
        val normalizedId = targetUserId.trim().uppercase(Locale.US)
        val normalizedAction = action.trim().uppercase(Locale.US)
        val sig = signPayload("$normalizedId:$normalizedAction")
        return "HYD-$normalizedAction-$sig"
    }

    /**
     * Applies an admin key entered by the user for THIS device's [getUserId].
     */
    fun applyActivationKey(rawKey: String): Result<String> {
        val key = rawKey.trim().uppercase(Locale.US)
        val parts = key.split("-")
        if (parts.size != 3 || parts[0] != "HYD") {
            return Result.failure(IllegalArgumentException("Invalid key format"))
        }
        val action = parts[1]
        val providedSig = parts[2]
        val expectedSig = signPayload("${getUserId()}:$action")
        if (providedSig != expectedSig) {
            return Result.failure(IllegalArgumentException("Key does not match your ID (${getUserId()})"))
        }

        val now = effectiveNowMs()
        if (action == "OFF") {
            prefs.edit()
                .putBoolean(KEY_MANUAL_REVOKED, true)
                .putLong(KEY_ACTIVATED_UNTIL_MS, 0L)
                .apply()
            return Result.success("Access disabled by Admin key.")
        }

        val days = action.toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid duration in key"))
        if (days <= 0 || days > 3650) {
            return Result.failure(IllegalArgumentException("Duration out of range"))
        }

        val currentExpiry = prefs.getLong(KEY_ACTIVATED_UNTIL_MS, 0L)
        val base = maxOf(now, currentExpiry)
        val newExpiry = base + days * MILLIS_PER_DAY
        prefs.edit()
            .putBoolean(KEY_MANUAL_REVOKED, false)
            .putLong(KEY_ACTIVATED_UNTIL_MS, newExpiry)
            .apply()
        return Result.success("Activated for $days days!")
    }

    fun applyRemoteDecision(decision: RemoteDecision) {
        val edit = prefs.edit()
        edit.putBoolean(KEY_REMOTE_GLOBAL_ENABLED, decision.globalEnabled)
        edit.putBoolean(KEY_REMOTE_FORCE_STOP, decision.forceStop)
        if (decision.adminWhatsApp.isNotBlank()) {
            edit.putString(KEY_ADMIN_WHATSAPP, decision.adminWhatsApp)
        }
        if (decision.lockMessage.isNotBlank()) {
            edit.putString(KEY_REMOTE_MESSAGE, decision.lockMessage)
        }
        when {
            decision.userExplicitDisabled -> {
                edit.putBoolean(KEY_REMOTE_USER_DISABLED, true)
                edit.putLong(KEY_REMOTE_USER_EXPIRY_MS, 0L)
            }
            decision.userGrantedExpiryMs > 0L -> {
                edit.putBoolean(KEY_REMOTE_USER_DISABLED, false)
                edit.putBoolean(KEY_MANUAL_REVOKED, false)
                edit.putLong(KEY_REMOTE_USER_EXPIRY_MS, decision.userGrantedExpiryMs)
            }
            else -> {
                edit.putBoolean(KEY_REMOTE_USER_DISABLED, false)
            }
        }
        edit.putLong(KEY_REMOTE_LAST_SYNC_MS, System.currentTimeMillis())
        edit.apply()
    }

    fun evaluateAccess(): AccessState {
        ensureInitialized()
        val now = effectiveNowMs()
        val userId = getUserId()
        val deviceShort = getDeviceIdShort()
        val boundWa = getBoundWhatsApp()
        val boundGmail = getBoundGmail()
        val hasAppPass = hasGmailAppPassword()
        val adminWa = getAdminWhatsApp()
        val remoteUrl = getRemoteControlUrl()

        val globalEnabled = prefs.getBoolean(KEY_REMOTE_GLOBAL_ENABLED, true)
        val forceStop = prefs.getBoolean(KEY_REMOTE_FORCE_STOP, false)
        val remoteUserDisabled = prefs.getBoolean(KEY_REMOTE_USER_DISABLED, false)
        val manualRevoked = prefs.getBoolean(KEY_MANUAL_REVOKED, false)
        val remoteMsg = prefs.getString(KEY_REMOTE_MESSAGE, "") ?: ""

        if (!globalEnabled || forceStop) {
            return AccessState(
                userId = userId,
                deviceIdShort = deviceShort,
                boundWhatsApp = boundWa,
                boundGmail = boundGmail,
                hasGmailAppPassword = hasAppPass,
                isLocked = true,
                lockTitle = "SERVICE PAUSED BY ADMIN",
                lockReason = remoteMsg.ifBlank {
                    "App access is currently turned OFF by Admin. Contact Admin on WhatsApp."
                },
                daysRemaining = 0,
                isSubscribed = false,
                remoteStatusNote = "OFF (GLOBAL)",
                adminWhatsApp = adminWa,
                remoteControlUrl = remoteUrl
            )
        }

        if (remoteUserDisabled || manualRevoked) {
            return AccessState(
                userId = userId,
                deviceIdShort = deviceShort,
                boundWhatsApp = boundWa,
                boundGmail = boundGmail,
                hasGmailAppPassword = hasAppPass,
                isLocked = true,
                lockTitle = "ACCESS DISABLED",
                lockReason = "Your ID ($userId) has been disabled by Admin. Contact Admin to reactivate.",
                daysRemaining = 0,
                isSubscribed = false,
                remoteStatusNote = "ID OFF",
                adminWhatsApp = adminWa,
                remoteControlUrl = remoteUrl
            )
        }

        val localActivatedUntil = prefs.getLong(KEY_ACTIVATED_UNTIL_MS, 0L)
        val remoteActivatedUntil = prefs.getLong(KEY_REMOTE_USER_EXPIRY_MS, 0L)
        val bestActivatedUntil = maxOf(localActivatedUntil, remoteActivatedUntil)

        if (bestActivatedUntil > now) {
            val remainingDays = ((bestActivatedUntil - now + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).toInt()
            return AccessState(
                userId = userId,
                deviceIdShort = deviceShort,
                boundWhatsApp = boundWa,
                boundGmail = boundGmail,
                hasGmailAppPassword = hasAppPass,
                isLocked = false,
                daysRemaining = remainingDays,
                isSubscribed = true,
                remoteStatusNote = "PRO · ${remainingDays}D LEFT",
                adminWhatsApp = adminWa,
                remoteControlUrl = remoteUrl
            )
        }

        val firstLaunch = prefs.getLong(KEY_FIRST_LAUNCH_MS, now)
        val trialEnd = firstLaunch + TRIAL_DAYS * MILLIS_PER_DAY
        if (now < trialEnd) {
            val remainingDays = ((trialEnd - now + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).toInt().coerceIn(1, TRIAL_DAYS)
            return AccessState(
                userId = userId,
                deviceIdShort = deviceShort,
                boundWhatsApp = boundWa,
                boundGmail = boundGmail,
                hasGmailAppPassword = hasAppPass,
                isLocked = false,
                daysRemaining = remainingDays,
                isSubscribed = false,
                remoteStatusNote = "TRIAL · ${remainingDays}D LEFT",
                adminWhatsApp = adminWa,
                remoteControlUrl = remoteUrl
            )
        }

        return AccessState(
            userId = userId,
            deviceIdShort = deviceShort,
            boundWhatsApp = boundWa,
            boundGmail = boundGmail,
            hasGmailAppPassword = hasAppPass,
            isLocked = true,
            lockTitle = "7-DAY TRIAL EXPIRED",
            lockReason = "Your 7-day free trial has ended. Contact Admin with your ID ($userId) to continue.",
            daysRemaining = 0,
            isSubscribed = false,
            remoteStatusNote = "EXPIRED",
            adminWhatsApp = adminWa,
            remoteControlUrl = remoteUrl
        )
    }

    private fun effectiveNowMs(): Long {
        val wall = System.currentTimeMillis()
        val maxSeen = prefs.getLong(KEY_MAX_SEEN_WALL_MS, wall)
        return maxOf(wall, maxSeen)
    }

    private fun signPayload(payload: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(SIGNING_SALT.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02X".format(it) }.take(8)
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("03") && digits.length == 11 -> "+92${digits.substring(1)}"
            digits.startsWith("923") && digits.length == 12 -> "+$digits"
            digits.startsWith("3") && digits.length == 10 -> "+92$digits"
            digits.isNotEmpty() -> "+$digits"
            else -> ""
        }
    }

    private fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.US)

    private fun isValidEmail(email: String): Boolean {
        return email.length >= 6 &&
            email.contains("@") &&
            email.substringAfter("@").contains(".") &&
            android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    companion object {
        private const val PREFS_NAME = "hidayat_bmn_guard_v2"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DEVICE_HASH = "device_hash"
        private const val KEY_FIRST_LAUNCH_MS = "first_launch_ms"
        private const val KEY_MAX_SEEN_WALL_MS = "max_seen_wall_ms"
        private const val KEY_MAX_ELAPSED_MS = "max_elapsed_ms"
        private const val KEY_BOUND_WA = "bound_whatsapp"
        private const val KEY_BOUND_GMAIL = "bound_gmail"
        private const val KEY_GMAIL_APP_PASS = "gmail_app_password"
        private const val KEY_BOUND_DEVICE = "bound_device"
        private const val KEY_ACTIVATED_UNTIL_MS = "activated_until_ms"
        private const val KEY_MANUAL_REVOKED = "manual_revoked"
        private const val KEY_ADMIN_WHATSAPP = "admin_whatsapp"
        private const val KEY_REMOTE_URL = "remote_url"
        private const val KEY_ADMIN_PIN = "admin_pin"

        private const val KEY_REMOTE_GLOBAL_ENABLED = "remote_global_enabled"
        private const val KEY_REMOTE_FORCE_STOP = "remote_force_stop"
        private const val KEY_REMOTE_USER_DISABLED = "remote_user_disabled"
        private const val KEY_REMOTE_USER_EXPIRY_MS = "remote_user_expiry_ms"
        private const val KEY_REMOTE_MESSAGE = "remote_message"
        private const val KEY_REMOTE_LAST_SYNC_MS = "remote_last_sync_ms"

        private const val DEFAULT_ADMIN_PIN = "7860"
        private const val SIGNING_SALT = "HYD-BMN-2026-GOLD-LOCK-V2"
        private const val TRIAL_DAYS = 7
        const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
    }
}

data class RemoteDecision(
    val globalEnabled: Boolean = true,
    val forceStop: Boolean = false,
    val adminWhatsApp: String = "",
    val lockMessage: String = "",
    val userExplicitDisabled: Boolean = false,
    val userGrantedExpiryMs: Long = 0L
)
