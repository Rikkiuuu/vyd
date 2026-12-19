package com.rikkiuuu.vyd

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
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rikkiuuu.vyd.platform.BackgroundWork

/**
 * Foreground service that exists only while a download is running. It keeps Android from
 * killing the app when you leave it, and shows the progress in a notification.
 */
class DownloadService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val active = intent?.getIntExtra(EXTRA_ACTIVE, 1) ?: 1
        val percent = intent?.getIntExtra(EXTRA_PERCENT, -1) ?: -1
        val notification = build(active, percent)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    private fun build(active: Int, percent: Int): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = if (active == 1) "Downloading" else "Downloading $active files"
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Vyd")
            .setContentText(if (percent >= 0) "$text · $percent%" else text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (percent >= 0) builder.setProgress(100, percent, false) else builder.setProgress(0, 0, true)
        return builder.build()
    }

    companion object {
        const val EXTRA_ACTIVE = "active"
        const val EXTRA_PERCENT = "percent"
        private const val CHANNEL_ID = "downloads"
        private const val NOTIFICATION_ID = 1
    }
}

/** Starts, updates and stops [DownloadService] as downloads come and go. */
class AndroidBackgroundWork(private val context: Context) : BackgroundWork {
    override fun update(active: Int, percent: Int?) {
        val intent = Intent(context, DownloadService::class.java)
        try {
            if (active > 0) {
                intent.putExtra(DownloadService.EXTRA_ACTIVE, active)
                intent.putExtra(DownloadService.EXTRA_PERCENT, percent ?: -1)
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
            }
        } catch (_: Exception) {
            // Android refused to start a service from the background. The download keeps going
            // while the app is open; it just isn't protected.
        }
    }
}
