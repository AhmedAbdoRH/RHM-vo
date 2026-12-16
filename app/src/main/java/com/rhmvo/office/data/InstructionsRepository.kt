package com.rhmvo.office.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * One standing instruction the assistant reads every morning and follows that day.
 */
data class OfficeInstruction(
    val id: String,
    val text: String,
    val active: Boolean = true,
    val order: Long = 0L
)

/**
 * Stores the office instructions inside the existing tasks collection as the reserved
 * document tasks/_instructions, so no new Firestore collection (and no rules change) is needed.
 * The document deliberately has no "text" field: the tasks snapshot ignores documents that
 * cannot be parsed as a task.
 */
object InstructionsRepository {
    const val TASKS_COLLECTION = "tasks"
    const val DOC_ID = "_instructions"
    const val READ_TIME = "07:00"

    suspend fun load(context: Context, username: String): Result<List<OfficeInstruction>> =
        withContext(Dispatchers.IO) {
            try {
                OfficeFirestoreProvider.ensureAuthenticated(context, username)
                val document = OfficeFirestoreProvider.getFirestore(context)
                    .collection(TASKS_COLLECTION)
                    .document(DOC_ID)
                    .get()
                    .awaitTask()
                Result.success(parseItems(document.data))
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }

    suspend fun save(
        context: Context,
        username: String,
        instructions: List<OfficeInstruction>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            OfficeFirestoreProvider.ensureAuthenticated(context, username)
            val payload = hashMapOf<String, Any>(
                "items" to instructions.map { instruction ->
                    hashMapOf<String, Any>(
                        "id" to instruction.id,
                        "text" to instruction.text,
                        "active" to instruction.active,
                        "order" to instruction.order
                    )
                },
                "readTime" to READ_TIME,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to username
            )
            OfficeFirestoreProvider.getFirestore(context)
                .collection(TASKS_COLLECTION)
                .document(DOC_ID)
                .set(payload)
                .awaitTask()
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun newId(): String = "instr_" + UUID.randomUUID().toString().replace("-", "").take(10)

    private fun parseItems(data: Map<String, Any?>?): List<OfficeInstruction> {
        val raw = data?.get("items") as? List<*> ?: return emptyList()
        return raw.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val text = (map["text"] as? String)?.trim().orEmpty()
            if (text.isEmpty()) return@mapNotNull null
            OfficeInstruction(
                id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: newId(),
                text = text,
                active = (map["active"] as? Boolean) ?: true,
                order = (map["order"] as? Number)?.toLong() ?: 0L
            )
        }.sortedBy { it.order }
    }
}

internal suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result -> continuation.resume(result) }
    addOnFailureListener { error -> continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}
