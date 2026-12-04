package com.rhmvo.office.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rhmvo.office.data.SessionStore

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val appContext = context.applicationContext
        val sessionStore = SessionStore(appContext)
        if (sessionStore.getSavedUsername() == null) return

        NotificationHelper.ensureChannels(appContext)
        MessageSyncController.startOrRestoreIfLoggedIn(appContext)
    }
}
