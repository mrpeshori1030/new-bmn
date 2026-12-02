package com.example.security

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Fetches GitHub bmn_control.json every ~25s (and on demand via CHECK STATUS)
 * for worldwide ON/OFF switching and per-ID duration grants (7/30/365 days).
 */
class RemoteControlManager(
    private val accessGuard: AccessGuardManager
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun syncNow(): Boolean = withContext(Dispatchers.IO) {
        val candidateUrls = buildCandidateUrls(accessGuard.getRemoteControlUrl())
        for (baseUrl in candidateUrls) {
            try {
                val sep = if (baseUrl.contains("?")) "&" else "?"
                val url = "$baseUrl${sep}t=${System.currentTimeMillis()}"
                val request = Request.Builder()
                    .url(url)
                    .header("Cache-Control", "no-cache")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty().trim()
                        if (body.startsWith("{")) {
                            val decision = parseControlJson(body, accessGuard.getUserId())
                            accessGuard.applyRemoteDecision(decision)
                            return@withContext true
                        }
                    }
                }
            } catch (_: Exception) {
                // Try next fallback URL silently
            }
        }
        false
    }

    private fun buildCandidateUrls(primary: String): List<String> {
        val urls = linkedSetOf<String>()
        if (primary.isNotBlank()) urls.add(primary.trim())
        urls.add("https://raw.githubusercontent.com/mrpeshori1030/hidayat-bmn-app/main/bmn_control.json")
        urls.add("https://raw.githubusercontent.com/mrpeshori1030/hidayat-bmn-app./main/bmn_control.json")
        urls.add("https://raw.githubusercontent.com/mrpeshori1030/hidayat-bmn-app/master/bmn_control.json")
        return urls.toList()
    }

    private fun parseControlJson(jsonText: String, userId: String): RemoteDecision {
        val root = JSONObject(jsonText)
        val globalEnabled = root.optBoolean("enabled", true)
        val forceStop = root.optBoolean("force_stop", false)
        val adminWa = root.optString("admin_whatsapp", "")
        val message = root.optString("message", "")

        var userDisabled = false
        var grantedExpiryMs = 0L

        val usersObj = root.optJSONObject("users")
        if (usersObj != null) {
            val matchedKey = findCaseInsensitiveKey(usersObj, userId)
            if (matchedKey != null) {
                val entry = usersObj.opt(matchedKey)
                when (entry) {
                    is Boolean -> {
                        if (!entry) userDisabled = true
                    }
                    is Number -> {
                        val days = entry.toInt()
                        if (days <= 0) {
                            userDisabled = true
                        } else {
                            grantedExpiryMs = System.currentTimeMillis() + days * AccessGuardManager.MILLIS_PER_DAY
                        }
                    }
                    is String -> {
                        val trimmed = entry.trim().uppercase(Locale.US)
                        if (trimmed == "OFF" || trimmed == "FALSE" || trimmed == "0") {
                            userDisabled = true
                        } else {
                            val days = trimmed.removePrefix("+").removeSuffix("D").toIntOrNull()
                            if (days != null && days > 0) {
                                grantedExpiryMs = System.currentTimeMillis() + days * AccessGuardManager.MILLIS_PER_DAY
                            }
                        }
                    }
                    is JSONObject -> {
                        val enabled = entry.optBoolean("enabled", true)
                        if (!enabled) {
                            userDisabled = true
                        } else {
                            val days = entry.optInt("days", 0)
                            val untilStr = entry.optString("until", "")
                            val grantedAtStr = entry.optString("granted_at", "")
                            val parsedUntil = parseIsoDateEndMs(untilStr)
                            val parsedStart = parseIsoDateStartMs(grantedAtStr)
                            grantedExpiryMs = when {
                                parsedUntil > 0L -> parsedUntil
                                days > 0 && parsedStart > 0L -> parsedStart + days * AccessGuardManager.MILLIS_PER_DAY
                                days > 0 -> System.currentTimeMillis() + days * AccessGuardManager.MILLIS_PER_DAY
                                else -> 0L
                            }
                        }
                    }
                }
            }
        }

        return RemoteDecision(
            globalEnabled = globalEnabled,
            forceStop = forceStop,
            adminWhatsApp = adminWa,
            lockMessage = message,
            userExplicitDisabled = userDisabled,
            userGrantedExpiryMs = grantedExpiryMs
        )
    }

    private fun findCaseInsensitiveKey(obj: JSONObject, target: String): String? {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k.equals(target, ignoreCase = true)) return k
        }
        return null
    }

    private fun parseIsoDateStartMs(dateStr: String): Long {
        if (dateStr.isBlank()) return 0L
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }
            sdf.parse(dateStr.trim())?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun parseIsoDateEndMs(dateStr: String): Long {
        val start = parseIsoDateStartMs(dateStr)
        return if (start > 0L) start + AccessGuardManager.MILLIS_PER_DAY - 1L else 0L
    }
}
