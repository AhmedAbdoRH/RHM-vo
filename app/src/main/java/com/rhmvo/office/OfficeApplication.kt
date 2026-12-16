package com.rhmvo.office

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.rhmvo.office.data.AutomationsRepository
import com.rhmvo.office.data.FirestoreBackoffTracker
import com.rhmvo.office.data.MessagesRepository
import com.rhmvo.office.data.SessionStore
import com.rhmvo.office.data.TasksRepository
import java.util.concurrent.atomic.AtomicInteger

class OfficeApplication : Application(), Application.ActivityLifecycleCallbacks {
    private val startedActivityCount = AtomicInteger(0)

    override fun onCreate() {
        super.onCreate()
        FirestoreBackoffTracker.setAppForeground(false)
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) {
        if (startedActivityCount.incrementAndGet() > 0) {
            FirestoreBackoffTracker.setAppForeground(true)
            resumeRealtimeSync()
        }
    }

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) {
        val remaining = startedActivityCount.updateAndGet { current ->
            (current - 1).coerceAtLeast(0)
        }
        if (remaining == 0) {
            FirestoreBackoffTracker.setAppForeground(false)
            pauseRealtimeSync()
        }
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit

    // Realtime listeners are foreground-only. With the app closed the foreground
    // service polls the incremental path, so no 30-message snapshot is paid in background.
    private fun resumeRealtimeSync() {
        val username = SessionStore(this).getSavedUsername() ?: return
        MessagesRepository.getInstance(this).startObserving(username, forceManual = true)
        TasksRepository.getInstance(this).startObserving(username, forceManual = true)
        AutomationsRepository.getInstance(this).startObserving(username, forceManual = true)
    }

    private fun pauseRealtimeSync() {
        MessagesRepository.getInstance(this).stopObserving()
        TasksRepository.getInstance(this).stopObserving(clearData = false)
        AutomationsRepository.getInstance(this).stopObserving(clearData = false)
    }
}
