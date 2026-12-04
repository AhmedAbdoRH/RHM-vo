package com.rhmvo.office.notifications

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.rhmvo.office.data.SessionStore

object MessageSyncController {
    private const val PERIODIC_WORK_NAME = "rhmvo_periodic_group_sync"

    fun startOrRestoreIfLoggedIn(context: Context) {
        val appContext = context.applicationContext
        val sessionStore = SessionStore(appContext)
        if (sessionStore.getSavedUsername() == null) return

        NotificationHelper.ensureChannels(appContext)
        // Cancel any legacy periodic polling worker; updates arrive via the single snapshot listener
        WorkManager.getInstance(appContext).cancelUniqueWork(PERIODIC_WORK_NAME)
        if (sessionStore.isNotificationsServiceEnabled()) {
            startForegroundServiceSafely(appContext)
        }
    }

    fun setForegroundServiceEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        val sessionStore = SessionStore(appContext)
        sessionStore.setNotificationsServiceEnabled(enabled)
        NotificationHelper.ensureChannels(appContext)

        if (sessionStore.getSavedUsername() == null) return

        WorkManager.getInstance(appContext).cancelUniqueWork(PERIODIC_WORK_NAME)
        if (enabled) {
            startForegroundServiceSafely(appContext)
        } else {
            stopForegroundService(appContext)
        }
    }

    fun startForegroundServiceSafely(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, MessageSyncForegroundService::class.java)
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    fun stopForegroundService(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(appContext, MessageSyncForegroundService::class.java)
        runCatching {
            appContext.stopService(intent)
        }
    }

    fun stopAllOnLogout(context: Context) {
        val appContext = context.applicationContext
        stopForegroundService(appContext)
        WorkManager.getInstance(appContext).cancelUniqueWork(PERIODIC_WORK_NAME)
    }
}
