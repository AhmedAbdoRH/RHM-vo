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
 * A client on the sales page: the same fields the old sales web page carried
 * (name, company, website, needs, notes, WhatsApp numbers), stored natively.
 */
data class SalesClient(
    val id: String,
    val name: String,
    val company: String = "",
    val website: String = "",
    val needs: List<String> = emptyList(),
    val notes: String = "",
    val whatsapps: List<String> = emptyList()
)

/**
 * Stored as the reserved document tasks/_clients inside the existing tasks collection, so the
 * sales page needs no new collection and no Firestore rules change.
 */
object SalesClientsRepository {
    const val TASKS_COLLECTION = "tasks"
    const val DOC_ID = "_clients"

    suspend fun load(context: Context, username: String): Result<List<SalesClient>> =
        withContext(Dispatchers.IO) {
            try {
                OfficeFirestoreProvider.ensureAuthenticated(context, username)
                val document = OfficeFirestoreProvider.getFirestore(context)
                    .collection(TASKS_COLLECTION)
                    .document(DOC_ID)
                    .get()
                    .awaitSalesTask()
                Result.success(parse(document.data))
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }

    suspend fun save(
        context: Context,
        username: String,
        clients: List<SalesClient>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            OfficeFirestoreProvider.ensureAuthenticated(context, username)
            val payload = hashMapOf<String, Any>(
                "items" to clients.map { client ->
                    hashMapOf<String, Any>(
                        "id" to client.id,
                        "name" to client.name,
                        "company" to client.company,
                        "website" to client.website,
                        "needs" to client.needs,
                        "notes" to client.notes,
                        "whatsapps" to client.whatsapps
                    )
                },
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to username
            )
            OfficeFirestoreProvider.getFirestore(context)
                .collection(TASKS_COLLECTION)
                .document(DOC_ID)
                .set(payload)
                .awaitSalesTask()
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun newId(): String = "client_" + UUID.randomUUID().toString().replace("-", "").take(10)

    private fun parse(data: Map<String, Any?>?): List<SalesClient> {
        val raw = data?.get("items") as? List<*> ?: return emptyList()
        return raw.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val name = (map["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            SalesClient(
                id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: newId(),
                name = name,
                company = (map["company"] as? String)?.trim().orEmpty(),
                website = (map["website"] as? String)?.trim().orEmpty(),
                needs = (map["needs"] as? List<*>)?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }.orEmpty(),
                notes = (map["notes"] as? String)?.trim().orEmpty(),
                whatsapps = (map["whatsapps"] as? List<*>)?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }.orEmpty()
            )
        }
    }
}

private suspend fun <T> Task<T>.awaitSalesTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result -> continuation.resume(result) }
    addOnFailureListener { error -> continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}
