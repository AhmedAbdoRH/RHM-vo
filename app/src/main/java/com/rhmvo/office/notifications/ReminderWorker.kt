package com.rhmvo.office.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.android.gms.tasks.Task
import com.rhmvo.office.data.OfficeFirestoreProvider
import com.rhmvo.office.data.SessionStore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Runs once a day at the reminder time, reads the starred tasks and posts one notification.
 * It reads only the starred documents (a single small query) so it costs almost no quota.
 */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val username = SessionStore(context).getSavedUsername() ?: return Result.success()
        return try {
            OfficeFirestoreProvider.ensureAuthenticated(context, username)
            val snapshot = OfficeFirestoreProvider.getFirestore(context)
                .collection("tasks")
                .whereEqualTo("starred", true)
                .get()
                .awaitTask()
            val lines = snapshot.documents.mapNotNull { document ->
                if (document.id.startsWith("_")) return@mapNotNull null
                val text = document.getString("text")?.trim().orEmpty()
                val done = document.getBoolean("done") ?: false
                val archived = document.getBoolean("archived") ?: false
                if (text.isEmpty() || done || archived) null else text
            }.distinct().take(8)
            if (lines.isNotEmpty()) {
                NotificationHelper.notifyTaskReminder(context, lines)
            }
            Result.success()
        } catch (e: Throwable) {
            // A quota or network failure must not turn into a retry storm.
            Result.success()
        }
    }
}

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result -> continuation.resume(result) }
    addOnFailureListener { error -> continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}
