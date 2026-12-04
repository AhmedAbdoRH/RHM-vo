package com.rhmvo.office.notifications

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.rhmvo.office.data.MessagesRepository
import com.rhmvo.office.data.SessionStore

class MessageSyncForegroundService : Service() {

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

        // Reuse the single process-wide messages snapshot listener (with 60s 429 backoff; no polling)
        MessagesRepository.getInstance(applicationContext).startObserving(username)

        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
        super.onTimeout(startId, fgsType)
    }
}
