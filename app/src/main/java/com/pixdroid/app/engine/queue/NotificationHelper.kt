package com.pixdroid.app.engine.queue

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pixdroid.app.MainActivity
import com.pixdroid.app.R
import com.pixdroid.app.core.model.NotificationSettings

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_PROGRESS = "pixdroid_progress"
        const val CHANNEL_RESULTS = "pixdroid_results"
        const val CHANNEL_ALERTS = "pixdroid_alerts"
        const val FOREGROUND_ID = 4201
    }

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channels = listOf(
                NotificationChannel(CHANNEL_PROGRESS, "Generation progress", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Live stage updates while Pixdroid processes images." },
                NotificationChannel(CHANNEL_RESULTS, "Finished images", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Batch and image completion." },
                NotificationChannel(CHANNEL_ALERTS, "Alerts", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Failures, storage warnings and credit warnings." }
            )
            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    private fun openApp(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun foreground(
        active: Int,
        queued: Int,
        stage: String,
        settings: NotificationSettings,
        paused: Boolean
    ): Notification {
        val text = when {
            paused -> "Paused   $active active   $queued queued"
            active > 0 -> "$stage   $active active   $queued queued"
            else -> "$queued waiting"
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Pixdroid is creating")
            .setContentText(text)
            .setContentIntent(openApp())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
        if (settings.progress && !paused) {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    fun updateForeground(notification: Notification) {
        runCatching { manager.notify(FOREGROUND_ID, notification) }
    }

    fun batchComplete(title: String, saved: Int, failed: Int, settings: NotificationSettings) {
        if (!settings.batchDone) return
        val text = buildString {
            append("$saved image")
            if (saved != 1) append("s")
            append(" saved")
            if (failed > 0) append("   $failed failed")
        }
        notify(CHANNEL_RESULTS, 5001, title, text, settings)
    }

    fun imageSaved(count: Int, settings: NotificationSettings) {
        if (!settings.imageDone) return
        notify(CHANNEL_RESULTS, 5002, "Image ready", "$count new image${if (count == 1) "" else "s"} saved to Pictures/Pixdroid", settings)
    }

    fun failure(message: String, settings: NotificationSettings) {
        if (!settings.failures) return
        val appState = android.app.ActivityManager.RunningAppProcessInfo()
        android.app.ActivityManager.getMyMemoryState(appState)
        if (appState.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) return
        notify(CHANNEL_ALERTS, 5003, "Generation needs attention", message, settings)
    }

    fun downloadFailure(fileName: String, settings: NotificationSettings) {
        if (!settings.downloadFailures) return
        notify(CHANNEL_ALERTS, 5004, "Download failed", fileName, settings)
    }

    fun lowStorage(freeMb: Long, settings: NotificationSettings) {
        if (!settings.lowStorage) return
        notify(CHANNEL_ALERTS, 5005, "Storage is running low", "Only $freeMb MB free. Pixdroid may pause new saves.", settings)
    }

    fun lowCredits(credits: Double, settings: NotificationSettings) {
        if (!settings.lowCredit) return
        notify(CHANNEL_ALERTS, 5006, "Low VModel credits", "About ${"%.2f".format(credits)} credits remain.", settings)
    }

    private fun notify(
        channel: String,
        id: Int,
        title: String,
        text: String,
        settings: NotificationSettings
    ) {
        ensureChannels()
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .setSilent(!settings.sound)
        if (settings.vibration) {
            builder.setVibrate(longArrayOf(0, 120, 60, 120))
        }
        runCatching { NotificationManagerCompat.from(context).notify(id, builder.build()) }
    }
}
