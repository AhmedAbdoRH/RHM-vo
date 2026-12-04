package com.rhmvo.office

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.rhmvo.office.data.FirestoreBackoffTracker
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
        }
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
