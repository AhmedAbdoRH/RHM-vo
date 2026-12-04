package com.rhmvo.office.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object FirestoreBackoffTracker {
    const val COOLDOWN_MS = 60_000L // Minimum 60s backoff on 429 / RESOURCE_EXHAUSTED
    const val MAX_CONSECUTIVE_AUTO_RETRIES = 3
    val BACKOFF_STEPS_MS: LongArray = longArrayOf(
        60_000L,    // 1 minute
        120_000L,   // 2 minutes
        300_000L,   // 5 minutes
        900_000L,   // 15 minutes
        1_800_000L  // 30 minutes cap
    )

    private val stateLock = Any()
    private val foregroundListeners = CopyOnWriteArrayList<() -> Unit>()

    @Volatile
    private var lastQuotaExhaustedEpochMs: Long = 0L

    @Volatile
    private var activeCooldownMs: Long = 0L

    @Volatile
    private var consecutiveFailures: Int = 0

    @Volatile
    private var autoRetryPaused: Boolean = false

    @Volatile
    private var appForeground: Boolean = false

    fun addForegroundListener(listener: () -> Unit) {
        if (!foregroundListeners.contains(listener)) {
            foregroundListeners.add(listener)
        }
    }

    fun setAppForeground(
        inForeground: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val becameForeground = synchronized(stateLock) {
            val wasForeground = appForeground
            appForeground = inForeground
            if (inForeground) {
                autoRetryPaused = false
            }
            !wasForeground && inForeground
        }
        if (becameForeground) {
            // Re-evaluate pending backoff or paused listeners on foreground return
            for (listener in foregroundListeners) {
                runCatching { listener() }
            }
        }
    }

    fun isAppForeground(): Boolean = appForeground

    fun recordQuotaExhausted(nowMillis: Long = System.currentTimeMillis()): Long {
        return synchronized(stateLock) {
            consecutiveFailures += 1
            val stepIndex = (consecutiveFailures - 1).coerceIn(0, BACKOFF_STEPS_MS.lastIndex)
            val stepMs = BACKOFF_STEPS_MS[stepIndex]
            lastQuotaExhaustedEpochMs = nowMillis
            activeCooldownMs = stepMs
            if (consecutiveFailures >= MAX_CONSECUTIVE_AUTO_RETRIES) {
                autoRetryPaused = true
            }
            stepMs
        }
    }

    fun recordQuotaExhaustedIfNotCoolingDown(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return synchronized(stateLock) {
            if (remainingCooldownMsLocked(nowMillis) > 0L) {
                false
            } else {
                consecutiveFailures += 1
                val stepIndex = (consecutiveFailures - 1).coerceIn(0, BACKOFF_STEPS_MS.lastIndex)
                val stepMs = BACKOFF_STEPS_MS[stepIndex]
                lastQuotaExhaustedEpochMs = nowMillis
                activeCooldownMs = stepMs
                if (consecutiveFailures >= MAX_CONSECUTIVE_AUTO_RETRIES) {
                    autoRetryPaused = true
                }
                true
            }
        }
    }

    fun recordSuccess() {
        synchronized(stateLock) {
            consecutiveFailures = 0
            lastQuotaExhaustedEpochMs = 0L
            activeCooldownMs = 0L
            autoRetryPaused = false
        }
    }

    fun prepareManualRetry() {
        synchronized(stateLock) {
            autoRetryPaused = false
            lastQuotaExhaustedEpochMs = 0L
            activeCooldownMs = 0L
        }
    }

    fun resetForTesting(appForeground: Boolean = true) {
        synchronized(stateLock) {
            consecutiveFailures = 0
            lastQuotaExhaustedEpochMs = 0L
            activeCooldownMs = 0L
            autoRetryPaused = false
            this.appForeground = appForeground
        }
    }

    fun consecutiveFailuresCount(): Int = consecutiveFailures

    fun currentCooldownMs(): Long = synchronized(stateLock) { activeCooldownMs }

    fun isAutoRetryPaused(): Boolean = autoRetryPaused

    fun shouldScheduleAutoRetry(): Boolean = synchronized(stateLock) {
        appForeground && !autoRetryPaused
    }

    fun isQuotaCoolingDown(nowMillis: Long = System.currentTimeMillis()): Boolean =
        remainingCooldownMs(nowMillis) > 0L

    fun remainingCooldownMs(nowMillis: Long = System.currentTimeMillis()): Long {
        return synchronized(stateLock) {
            remainingCooldownMsLocked(nowMillis)
        }
    }

    private fun remainingCooldownMsLocked(nowMillis: Long): Long {
        val last = lastQuotaExhaustedEpochMs
        val duration = activeCooldownMs
        if (last == 0L || duration <= 0L) return 0L
        val elapsed = nowMillis - last
        return if (elapsed in 0 until duration) {
            duration - elapsed
        } else {
            0L
        }
    }

    fun remainingCooldownSec(nowMillis: Long = System.currentTimeMillis()): Long {
        val remainMs = remainingCooldownMs(nowMillis)
        return if (remainMs > 0L) {
            ((remainMs + 999L) / 1000L).coerceAtLeast(1L)
        } else {
            0L
        }
    }

    fun isResourceExhausted(err: Throwable?): Boolean {
        var current = err
        var depth = 0
        while (current != null && depth < 8) {
            if (current is FirebaseFirestoreException &&
                current.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
            ) {
                return true
            }
            if (current is FirebaseRestException && current.statusCode == 429) {
                return true
            }
            val msg = current.message.orEmpty()
            if (msg.contains("429") ||
                msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                msg.contains("Quota exceeded", ignoreCase = true)
            ) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }

    fun formatBackoffMessage(nowMillis: Long = System.currentTimeMillis()): String {
        val sec = remainingCooldownSec(nowMillis)
        val paused = autoRetryPaused
        return when {
            paused && sec <= 0L ->
                "تم تجاوز الحد اليومي للقراءة/الكتابة (429). اضغط «إعادة المحاولة» عند جاهزية الشبكة."
            paused ->
                "تم تجاوز الحد اليومي للقراءة/الكتابة (429). تم إيقاف المحاولات التلقائية مؤقتاً (${formatWaitLabel(sec)})."
            sec > 0L ->
                "تم تجاوز حد القراءة/الكتابة مؤقتاً (429)، يرجى الانتظار ${formatWaitLabel(sec)} قبل المحاولة."
            else ->
                "تم تجاوز حد القراءة/الكتابة مؤقتاً (429)، حاول بعد 60 ثانية."
        }
    }

    private fun formatWaitLabel(sec: Long): String {
        return if (sec >= 120L) {
            val mins = (sec + 59L) / 60L
            "$mins دقيقة"
        } else {
            "$sec ثانية"
        }
    }
}

object PresenceThrottler {
    const val THROTTLE_INTERVAL_MS = 5 * 60 * 1000L // 5 minutes throttle
    private val lastWriteEpochMs = AtomicLong(0L)

    fun canWrite(): Boolean {
        val last = lastWriteEpochMs.get()
        if (last == 0L) return true
        return (System.currentTimeMillis() - last) >= THROTTLE_INTERVAL_MS
    }

    fun recordWrite() {
        lastWriteEpochMs.set(System.currentTimeMillis())
    }

    suspend fun throttleWrite(block: suspend () -> Unit): Boolean {
        val now = System.currentTimeMillis()
        val last = lastWriteEpochMs.get()
        if (last != 0L && (now - last) < THROTTLE_INTERVAL_MS) {
            return false // throttled
        }
        if (!lastWriteEpochMs.compareAndSet(last, now)) {
            return false
        }
        block()
        return true
    }
}

object OfficeFirestoreProvider {
    const val FIREBASE_API_KEY = "AIzaSyDIqMlGDV2-8x7ltCt36odRH5u3L5bT1ZY"
    const val PROJECT_ID = "iron-watch-d0w9t"
    const val DATABASE_ID = "ai-studio-36bd1394-923e-483a-9fe9-1a02e24de53c"
    private const val SYNTHETIC_APP_ID = "1:100000000000:android:rhmvo00000000000"
    private const val TASKS_APP_NAME = "rhmvo_tasks"

    private val authMutex = Mutex()
    @Volatile
    private var firebaseAppInstance: FirebaseApp? = null
    @Volatile
    private var firestoreInstance: FirebaseFirestore? = null

    fun getFirebaseApp(context: Context): FirebaseApp {
        val appContext = context.applicationContext
        return firebaseAppInstance ?: synchronized(this) {
            firebaseAppInstance ?: run {
                val existing = FirebaseApp.getApps(appContext).firstOrNull { it.name == TASKS_APP_NAME }
                val app = existing ?: run {
                    val options = FirebaseOptions.Builder()
                        .setApiKey(FIREBASE_API_KEY)
                        .setProjectId(PROJECT_ID)
                        .setApplicationId(SYNTHETIC_APP_ID)
                        .build()
                    FirebaseApp.initializeApp(appContext, options, TASKS_APP_NAME)
                }
                firebaseAppInstance = app
                app
            }
        }
    }

    fun getFirebaseAuth(context: Context): FirebaseAuth {
        return FirebaseAuth.getInstance(getFirebaseApp(context))
    }

    fun getFirestore(context: Context): FirebaseFirestore {
        return firestoreInstance ?: synchronized(this) {
            firestoreInstance ?: run {
                val app = getFirebaseApp(context)
                val db = FirebaseFirestore.getInstance(app, DATABASE_ID)
                // Enable persistent local cache across sessions
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
                runCatching {
                    db.firestoreSettings = settings
                }
                firestoreInstance = db
                db
            }
        }
    }

    suspend fun ensureAuthenticated(context: Context, username: String) {
        val auth = getFirebaseAuth(context)
        authMutex.withLock {
            val expectedEmail = "$username@rhmvo.app"
            val password = "rhmvo-$username-office-2026"
            val current = auth.currentUser
            if (current != null && current.email.equals(expectedEmail, ignoreCase = true)) {
                return
            }
            if (current != null) {
                auth.signOut()
            }
            try {
                auth.signInWithEmailAndPassword(expectedEmail, password).awaitResult()
            } catch (e: FirebaseAuthInvalidUserException) {
                auth.createUserWithEmailAndPassword(expectedEmail, password).awaitResult()
            }
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
