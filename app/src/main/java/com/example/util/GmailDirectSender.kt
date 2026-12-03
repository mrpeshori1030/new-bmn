package com.example.util

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Direct TLS SMTP sender for Gmail (smtp.gmail.com:465) using the user's own bound Gmail
 * address and 16-character Google App Password. Uses standard JDK SSL sockets with zero
 * third-party dependencies and no hardcoded credentials.
 */
object GmailDirectSender {

    private const val SMTP_HOST = "smtp.gmail.com"
    private const val SMTP_PORT = 465
    private const val TIMEOUT_MS = 12_000

    suspend fun sendEmail(
        gmailAddress: String,
        appPassword: String,
        subject: String,
        body: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanEmail = sanitizeHeader(gmailAddress).trim()
        val cleanPass = appPassword.filterNot { it.isWhitespace() }
        if (cleanEmail.isBlank() || cleanPass.length < 8) {
            return@withContext Result.failure(IllegalArgumentException("Gmail or App Password missing"))
        }

        var socket: SSLSocket? = null
        try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val sslSocket = factory.createSocket() as SSLSocket
            socket = sslSocket
            sslSocket.soTimeout = TIMEOUT_MS
            sslSocket.connect(InetSocketAddress(SMTP_HOST, SMTP_PORT), TIMEOUT_MS)
            sslSocket.startHandshake()

            val reader = BufferedReader(InputStreamReader(sslSocket.inputStream, Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(sslSocket.outputStream, Charsets.UTF_8))

            expectCode(reader, 220)
            sendCommand(writer, reader, "EHLO hidayatbmn.local", 250)
            sendCommand(writer, reader, "AUTH LOGIN", 334)
            sendCommand(writer, reader, encodeBase64(cleanEmail), 334)
            sendCommand(writer, reader, encodeBase64(cleanPass), 235)
            sendCommand(writer, reader, "MAIL FROM:<$cleanEmail>", 250)
            sendCommand(writer, reader, "RCPT TO:<$cleanEmail>", 250)
            sendCommand(writer, reader, "DATA", 354)

            val safeSubject = sanitizeHeader(subject)
            val safeBody = body
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .split("\n")
                .joinToString("\r\n") { line -> if (line.startsWith(".")) ".$line" else line }

            writer.write("From: Hidayat BMN <$cleanEmail>\r\n")
            writer.write("To: <$cleanEmail>\r\n")
            writer.write("Subject: $safeSubject\r\n")
            writer.write("MIME-Version: 1.0\r\n")
            writer.write("Content-Type: text/plain; charset=UTF-8\r\n")
            writer.write("\r\n")
            writer.write(safeBody)
            writer.write("\r\n.\r\n")
            writer.flush()

            expectCode(reader, 250)
            try {
                sendCommand(writer, reader, "QUIT", 221)
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun sendCommand(
        writer: BufferedWriter,
        reader: BufferedReader,
        command: String,
        expectedCode: Int
    ) {
        writer.write(command)
        writer.write("\r\n")
        writer.flush()
        expectCode(reader, expectedCode)
    }

    private fun expectCode(reader: BufferedReader, expectedCode: Int) {
        var lastLine = ""
        while (true) {
            val line = reader.readLine() ?: throw IllegalStateException("SMTP connection closed")
            lastLine = line
            if (line.length < 4 || line[3] == ' ') break
        }
        val code = lastLine.take(3).toIntOrNull()
        if (code != expectedCode) {
            throw IllegalStateException("Gmail SMTP error: $lastLine")
        }
    }

    private fun encodeBase64(value: String): String {
        return Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    private fun sanitizeHeader(value: String): String {
        return value.replace("\r", "").replace("\n", "")
    }
}
