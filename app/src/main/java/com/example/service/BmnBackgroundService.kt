package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class BmnBackgroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                onStopFromNotification?.invoke()
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_UPDATE -> {
                val seriesTitle = intent.getStringExtra(EXTRA_SERIES).orEmpty().ifBlank { "Series Search" }
                val currentQuery = intent.getStringExtra(EXTRA_QUERY).orEmpty().ifBlank { "Initializing..." }
                val speedLabel = intent.getStringExtra(EXTRA_SPEED).orEmpty().ifBlank { "MEDIUM" }
                val matchedCount = intent.getIntExtra(EXTRA_MATCHED_COUNT, 0)

                acquireWakeLock()
                val notification = buildOngoingNotification(seriesTitle, currentQuery, speedLabel, matchedCount)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        ONGOING_NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(ONGOING_NOTIFICATION_ID, notification)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HidayatBMN::SearchWakeLock").apply {
            setReferenceCounted(false)
            acquire(6L * 60L * 60L * 1000L) // Up to 6h continuous session, released immediately on STOP
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
    }

    private fun buildOngoingNotification(
        seriesTitle: String,
        currentQuery: String,
        speedLabel: String,
        matchedCount: Int
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BmnBackgroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Hidayat BMN · $seriesTitle ($speedLabel)")
            .setContentText("Searching: $currentQuery  |  Found: $matchedCount")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_media_pause, "STOP", stopPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ONGOING = "bmn_search_monitor_channel"
        private const val CHANNEL_ALERTS = "bmn_match_alerts_channel"
        private const val ONGOING_NOTIFICATION_ID = 4101
        private const val MATCH_ALERT_NOTIFICATION_ID = 4102

        const val ACTION_START = "com.example.bmn.ACTION_START"
        const val ACTION_UPDATE = "com.example.bmn.ACTION_UPDATE"
        const val ACTION_STOP = "com.example.bmn.ACTION_STOP"

        const val EXTRA_SERIES = "extra_series"
        const val EXTRA_QUERY = "extra_query"
        const val EXTRA_SPEED = "extra_speed"
        const val EXTRA_MATCHED_COUNT = "extra_matched_count"

        @Volatile
        var onStopFromNotification: (() -> Unit)? = null

        fun createNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val ongoing = NotificationChannel(
                    CHANNEL_ONGOING,
                    context.getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.notif_channel_desc)
                    setShowBadge(false)
                }
                val alerts = NotificationChannel(
                    CHANNEL_ALERTS,
                    context.getString(R.string.notif_alert_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notif_alert_channel_desc)
                    enableVibration(true)
                }
                nm.createNotificationChannel(ongoing)
                nm.createNotificationChannel(alerts)
            }
        }

        fun startOrUpdate(
            context: Context,
            seriesTitle: String,
            currentQuery: String,
            speedLabel: String,
            matchedCount: Int
        ) {
            val intent = Intent(context, BmnBackgroundService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_SERIES, seriesTitle)
                putExtra(EXTRA_QUERY, currentQuery)
                putExtra(EXTRA_SPEED, speedLabel)
                putExtra(EXTRA_MATCHED_COUNT, matchedCount)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BmnBackgroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.stopService(intent)
            } catch (_: Exception) {
            }
        }

        fun notifyNewMatch(context: Context, formattedNumber: String, seriesLabel: String) {
            createNotificationChannels(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                201,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Available Number Found!")
                .setContentText("$formattedNumber  ($seriesLabel)")
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pending)
                .build()

            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(MATCH_ALERT_NOTIFICATION_ID, notification)
            } catch (_: Exception) {
            }
        }
    }
}
