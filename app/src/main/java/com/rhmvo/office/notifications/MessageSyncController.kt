package com.rhmvo.office.notifications

import android.content.Context
import androidx.work.WorkManager

object MessageSyncController {
    private const val PERIODIC_WORK_NAME = "rhmvo_periodic_group_sync"

    /** Cancel work left by older app versions. The old foreground service is no longer registered. */
    fun cancelLegacyWork(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(PERIODIC_WORK_NAME)
    }
}
