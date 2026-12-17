package com.rhmvo.office.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * A client on the sales page: the same fields the old sales web page carried
 * (name, company, website, needs, notes, concerns, WhatsApp numbers), stored natively.
 */
data class SalesClient(
    val id: String,
    val name: String,
    val company: String = "",
    val website: String = "",
    val needs: List<String> = emptyList(),
    val notes: List<String> = emptyList(),
    val concerns: List<String> = emptyList(),
    val whatsapps: List<String> = emptyList()
)

/**
 * Stored as the reserved document tasks/_clients inside the existing tasks collection, so the
 * sales page needs no new collection and no Firestore rules change. The clients that used to
 * live on the old sales web page ship as an asset and seed the store the first time it opens
 * empty.
 */
object SalesClientsRepository {
    const val TASKS_COLLECTION = "tasks"
    const val DOC_ID = "_clients"
    const val SEED_ASSET = "sales_clients.json"

    suspend fun load(context: Context, username: String): Result<List<SalesClient>> =
        withContext(Dispatchers.IO) {
            try {
                OfficeFirestoreProvider.ensureAuthenticated(context, username)
                val document = OfficeFirestoreProvider.getFirestore(context)
                    .collection(TASKS_COLLECTION)
                    .document(DOC_ID)
                    .get()
                    .awaitSalesTask()
                val stored = parse(document.data)
                if (stored.isNotEmpty()) {
                    Result.success(stored)
                } else {
                    val seeded = seedFromAsset(context)
                    if (seeded.isNotEmpty()) {
                        // Best effort: keep the seed even if the write is blocked today.
                        runCatching { save(context, username, seeded) }
                        Result.success(seeded)
                    } else {
                        Result.success(emptyList())
                    }
                }
            } catch (e: Throwable) {
                val seeded = seedFromAsset(context)
                if (seeded.isNotEmpty()) {
                    Result.success(seeded)
                } else {
                    Result.failure(e)
                }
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
                        "concerns" to client.concerns,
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

    private fun seedFromAsset(context: Context): List<SalesClient> = runCatching {
        val raw = context.assets.open(SEED_ASSET).bufferedReader().use { it.readText() }
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name").trim()
            if (name.isEmpty()) return@mapNotNull null
            SalesClient(
                id = item.optString("id").ifBlank { newId() },
                name = name,
                company = item.optString("company").trim(),
                website = item.optString("website").trim(),
                needs = readStringList(item.optJSONArray("needs")),
                notes = readStringList(item.optJSONArray("notes")),
                concerns = readStringList(item.optJSONArray("concerns")),
                whatsapps = readStringList(item.optJSONArray("whatsapps"))
            )
        }
    }.getOrDefault(emptyList())

    private fun readStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return (0 until array.length())
            .mapNotNull { array.optString(it)?.trim() }
            .filter { it.isNotEmpty() }
    }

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
                needs = stringList(map["needs"]),
                notes = stringList(map["notes"]),
                concerns = stringList(map["concerns"]),
                whatsapps = stringList(map["whatsapps"])
            )
        }
    }

    private fun stringList(value: Any?): List<String> {
        val list = value as? List<*> ?: return emptyList()
        return list.mapNotNull { (it as? String)?.trim() }.filter { it.isNotEmpty() }
    }
}

private suspend fun <T> Task<T>.awaitSalesTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result -> continuation.resume(result) }
    addOnFailureListener { error -> continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}
