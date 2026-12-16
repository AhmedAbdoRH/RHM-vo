package com.rhmvo.office.notifications

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.rhmvo.office.data.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MessageSyncForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = NotificationHelper.buildForegroundSyncNotification(applicationContext)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        val startedForeground = runCatching {
            ServiceCompat.startForeground(
                this,
                NotificationHelper.SYNC_NOTIFICATION_ID,
                notification,
                fgType
            )
        }.isSuccess
        if (!startedForeground) {
            stopSelf()
            return START_NOT_STICKY
        }

        val sessionStore = SessionStore(applicationContext)
        val username = sessionStore.getSavedUsername()
        if (username == null || !sessionStore.isNotificationsServiceEnabled()) {
            stopSelf()
            return START_NOT_STICKY
        }

        startPolling()

        return START_STICKY
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = serviceScope.launch {
            while (isActive) {
                if (!QuietHours.isQuietNow()) {
                    android.util.Log.d(POLL_LOG_TAG, "poll tick")
                    runCatching { MessageSyncEngine.checkForNewMessagesAndNotify(applicationContext) }
                } else {
                    android.util.Log.d(POLL_LOG_TAG, "quiet hours, skipped")
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    override fun onDestroy() {
        pollJob?.cancel()
        pollJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
        super.onTimeout(startId, fgsType)
    }

    companion object {
        const val POLL_LOG_TAG = "RhmVoPoll"
        const val POLL_INTERVAL_MS = 60_000L
    }
}

