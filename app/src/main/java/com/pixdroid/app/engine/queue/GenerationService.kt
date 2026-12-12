package com.pixdroid.app.engine.queue

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.pixdroid.app.PixdroidApplication
import com.pixdroid.app.core.AppContainer
import com.pixdroid.app.engine.queue.NotificationHelper.Companion.FOREGROUND_ID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Foreground service that keeps the persistent queue alive while the app is in the
 * background. It shows real stages from the queue, never invented percentages.
 */
class GenerationService : Service() {

    companion object {
        const val ACTION_START = "com.pixdroid.app.action.START_GENERATION"
        const val ACTION_STOP = "com.pixdroid.app.action.STOP_GENERATION"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var observer: Job? = null
    private lateinit var container: AppContainer
    private var startedForeground = false

    override fun onCreate() {
        super.onCreate()
        container = (application as PixdroidApplication).container
        container.notifications.ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (startedForeground) return START_STICKY
        val snap = container.queue.snapshot.value
        val notification = container.notifications.foreground(
            snap.active, snap.queued, snap.stage,
            container.settings.current.notifications,
            snap.paused
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(FOREGROUND_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(FOREGROUND_ID, notification)
        }
        startedForeground = true
        observe()
        return START_STICKY
    }

    private fun observe() {
        if (observer?.isActive == true) return
        observer = scope.launch {
            var lastNotification: String? = null
            while (true) {
                val snap = container.queue.snapshot.value
                if (!startedForeground) return@launch
                val notificationKey = "${snap.active}:${snap.queued}:${snap.stage}:${snap.paused}"
                if (lastNotification != notificationKey) {
                val notification = container.notifications.foreground(
                    snap.active, snap.queued, snap.stage,
                    container.settings.current.notifications,
                    snap.paused
                )
                container.notifications.updateForeground(notification)
                lastNotification = notificationKey
                }
                if (!snap.running && snap.active == 0 && snap.queued == 0) {
                    // Give the queue a moment in case a new task is being inserted.
                    val again = withTimeoutOrNull(4000) {
                        container.queue.snapshot.first { it.running || it.active > 0 || it.queued > 0 }
                    }
                    if (again == null) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return@launch
                    }
                } else {
                    delay(1200)
                }
            }
        }
    }

    override fun onDestroy() {
        observer?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
