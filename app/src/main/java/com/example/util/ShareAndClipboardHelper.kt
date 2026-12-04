package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import com.example.model.AccessState
import com.example.model.MatchedNumber
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareAndClipboardHelper {

    fun copyText(context: Context, label: String, text: String, toastMessage: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }

    fun copyAllMatched(context: Context, items: List<MatchedNumber>) {
        if (items.isEmpty()) {
            Toast.makeText(context, "No matched numbers to copy yet", Toast.LENGTH_SHORT).show()
            return
        }
        val joined = items.joinToString("\n") { it.formatted }
        copyText(
            context = context,
            label = "Hidayat BMN Numbers",
            text = joined,
            toastMessage = "Copied ${items.size} numbers to clipboard!"
        )
    }

    fun buildMatchedEmailSubject(count: Int): String {
        return "Hidayat BMN: $count Available Ufone Number(s)"
    }

    fun buildSingleNumberEmailSubject(item: MatchedNumber): String {
        return "Hidayat BMN Found: ${item.formatted} (${item.seriesLabel})"
    }

    fun buildMatchedShareText(items: List<MatchedNumber>): String {
        if (items.isEmpty()) return "Hidayat BMN Searcher — No available numbers yet."
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        val header = "HIDAYAT BMN AVAILABLE NUMBERS (${items.size})\n\n"
        val body = items.take(250).joinToString("\n") { item ->
            "${item.formatted}  [${item.seriesLabel} · ${sdf.format(Date(item.timestampMs))}]"
        }
        return header + body
    }

    fun buildSingleNumberShareText(item: MatchedNumber): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US)
        return buildString {
            append("AVAILABLE UFONE NUMBER\n\n")
            append("Number: ${item.formatted}\n")
            append("Series: ${item.seriesLabel}\n")
            append("Matched Digits: ${item.matchedQuery}\n")
            append("Found At: ${sdf.format(Date(item.timestampMs))}")
        }
    }

    fun buildAdminContactMessage(access: AccessState): String {
        val waText = access.boundWhatsApp.ifBlank { "Not registered" }
        val gmailText = access.boundGmail.ifBlank { "Not registered" }
        return buildString {
            append("Assalam-o-Alaikum Admin,\n")
            append("Please activate my Hidayat BMN Searcher account:\n")
            append("• User ID: ${access.userId}\n")
            append("• Device ID: ${access.deviceIdShort}\n")
            append("• My WhatsApp: $waText\n")
            append("• My Gmail: $gmailText\n")
            append("• Status: ${access.lockTitle}")
        }
    }

    /**
     * Opens Google's official App Passwords page directly so the user can generate,
     * copy their 16-digit code, and paste it right back into the app.
     */
    fun openGoogleAppPasswordsPage(context: Context) {
        try {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://myaccount.google.com/apppasswords")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "Open myaccount.google.com/apppasswords in your browser",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun openGmailCompose(
        context: Context,
        recipientGmail: String,
        subject: String,
        body: String
    ) {
        val to = recipientGmail.trim()
        val gmailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (to.isNotEmpty()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            setPackage("com.google.android.gm")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            if (gmailIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(gmailIntent)
                return
            }
        } catch (_: Exception) {
        }

        // Fallback to any installed email client
        try {
            val genericMail = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:${Uri.encode(to)}")
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(genericMail, "Send via Gmail").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            Toast.makeText(context, "Gmail app is not installed on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWhatsAppChat(context: Context, rawPhone: String, message: String) {
        val digitsOnly = rawPhone.filter { it.isDigit() }.let { d ->
            when {
                d.startsWith("03") && d.length == 11 -> "92${d.substring(1)}"
                d.startsWith("3") && d.length == 10 -> "92$d"
                else -> d
            }
        }
        val encoded = URLEncoder.encode(message, "UTF-8")

        if (digitsOnly.length >= 10) {
            val uri = Uri.parse("https://api.whatsapp.com/send?phone=$digitsOnly&text=$encoded")
            val waPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
            for (pkg in waPackages) {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return
                }
            }
            // Fallback to browser wa.me link
            try {
                val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                return
            } catch (_: Exception) {
            }
        }

        // Generic WhatsApp share picker fallback
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share via WhatsApp").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            Toast.makeText(context, "WhatsApp is not installed on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun vibrateOnMatch(context: Context) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(90L)
                }
            }
        } catch (_: Exception) {
        }
    }
}
