package com.termiusx.service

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
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.termiusx.MainActivity
import com.termiusx.R

/**
 * Foreground service keeping active SSH shells, SFTP transfers, and port-forwarding tunnels
 * alive when the user switches apps or locks the screen.
 */
class SessionForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT_ALL) {
            onDisconnectAllRequested?.invoke()
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val terminals = intent?.getIntExtra(EXTRA_TERMINALS, 0) ?: 0
        val sftp = intent?.getIntExtra(EXTRA_SFTP, 0) ?: 0
        val tunnels = intent?.getIntExtra(EXTRA_TUNNELS, 0) ?: 0
        val transfers = intent?.getIntExtra(EXTRA_TRANSFERS, 0) ?: 0

        if (terminals + sftp + tunnels + transfers <= 0) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification(terminals, sftp, tunnels, transfers)
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            isServiceRunning = true
            acquireWakeLock()
        } catch (_: Throwable) {
            // Gracefully degrade if OS blocks FGS launch from background
            stopSelfCleanly()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isServiceRunning = false
        releaseWakeLock()
        super.onDestroy()
    }

    private fun stopSelfCleanly() {
        isServiceRunning = false
        releaseWakeLock()
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TermiusX::ActiveSessions").apply {
                setReferenceCounted(false)
                acquire(4 * 60 * 60 * 1000L) // 4h safety cap
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
            wakeLock = null
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_sessions_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_sessions_desc)
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        terminals: Int,
        sftp: Int,
        tunnels: Int,
        transfers: Int
    ): Notification {
        val parts = buildList {
            if (terminals > 0) add("$terminals SSH")
            if (sftp > 0) add("$sftp SFTP")
            if (tunnels > 0) add("$tunnels Tunnel${if (tunnels == 1) "" else "s"}")
            if (transfers > 0) add("$transfers Transfer${if (transfers == 1) "" else "s"}")
        }
        val summary = parts.joinToString(" · ").ifEmpty { "Active connections" }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, SessionForegroundService::class.java).apply {
            action = ACTION_DISCONNECT_ALL
        }
        val disconnectPending = PendingIntent.getService(
            this,
            101,
            disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(summary)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(
                0,
                getString(R.string.notif_action_disconnect_all),
                disconnectPending
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "termiusx_active_sessions"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_DISCONNECT_ALL = "com.termiusx.service.ACTION_DISCONNECT_ALL"
        private const val EXTRA_TERMINALS = "extra_terminals"
        private const val EXTRA_SFTP = "extra_sftp"
        private const val EXTRA_TUNNELS = "extra_tunnels"
        private const val EXTRA_TRANSFERS = "extra_transfers"

        @Volatile
        var onDisconnectAllRequested: (() -> Unit)? = null

        @Volatile
        private var isServiceRunning: Boolean = false

        fun syncState(
            context: Context,
            terminals: Int,
            sftp: Int,
            tunnels: Int,
            transfers: Int
        ) {
            val total = terminals + sftp + tunnels + transfers
            runCatching {
                val intent = Intent(context, SessionForegroundService::class.java).apply {
                    putExtra(EXTRA_TERMINALS, terminals)
                    putExtra(EXTRA_SFTP, sftp)
                    putExtra(EXTRA_TUNNELS, tunnels)
                    putExtra(EXTRA_TRANSFERS, transfers)
                }
                if (total > 0) {
                    if (isServiceRunning) {
                        val started = runCatching { context.startService(intent) }.isSuccess
                        if (!started) {
                            ContextCompat.startForegroundService(context, intent)
                        }
                    } else {
                        ContextCompat.startForegroundService(context, intent)
                    }
                } else if (isServiceRunning) {
                    context.stopService(intent)
                }
            }
        }
    }
}
