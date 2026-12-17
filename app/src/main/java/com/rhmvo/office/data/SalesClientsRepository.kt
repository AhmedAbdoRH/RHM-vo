package com.rhmvo.office.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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
    val whatsapps: List<String> = emptyList(),
    // 0 means unrated; 1..5 is the star rating shown on the card.
    val rating: Int = 0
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

    // When Firestore refuses a write (the free daily quota is the usual reason) the whole client
    // list is kept here and pushed again the next time the page loads or saves.
    private const val PENDING_PREFS = "sales_clients_pending"
    private const val PENDING_KEY = "pending_items"

    suspend fun load(context: Context, username: String): Result<List<SalesClient>> =
        withContext(Dispatchers.IO) {
            val pending = readPending(context)
            try {
                OfficeFirestoreProvider.ensureAuthenticated(context, username)
                val document = OfficeFirestoreProvider.getFirestore(context)
                    .collection(TASKS_COLLECTION)
                    .document(DOC_ID)
                    .get()
                    .awaitSalesTask()
                val stored = parse(document.data)
                if (pending.isNotEmpty()) {
                    // A change made while the database was refusing writes wins over the server
                    // copy, and the moment a write gets through the queue is cleared.
                    runCatching { save(context, username, pending) }
                    Result.success(pending)
                } else if (stored.isNotEmpty()) {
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
                if (pending.isNotEmpty()) {
                    Result.success(pending)
                } else {
                    val seeded = seedFromAsset(context)
                    if (seeded.isNotEmpty()) {
                        Result.success(seeded)
                    } else {
                        Result.failure(e)
                    }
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
                "items" to clientMaps(clients),
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to username
            )
            OfficeFirestoreProvider.getFirestore(context)
                .collection(TASKS_COLLECTION)
                .document(DOC_ID)
                .set(payload)
                .awaitSalesTask()
            clearPending(context)
            Result.success(Unit)
        } catch (e: Throwable) {
            // Keep the change on the device so a rating taken while the quota is exhausted is
            // not lost; the next successful load or save pushes it.
            writePending(context, clients)
            Result.failure(e)
        }
    }

    private fun clientMaps(clients: List<SalesClient>): List<Map<String, Any>> = clients.map { client ->
        hashMapOf<String, Any>(
            "id" to client.id,
            "name" to client.name,
            "company" to client.company,
            "website" to client.website,
            "needs" to client.needs,
            "notes" to client.notes,
            "concerns" to client.concerns,
            "whatsapps" to client.whatsapps,
            "rating" to client.rating
        )
    }

    private fun pendingPrefs(context: Context) =
        context.getSharedPreferences(PENDING_PREFS, Context.MODE_PRIVATE)

    private fun writePending(context: Context, clients: List<SalesClient>) {
        runCatching {
            val array = JSONArray()
            clients.forEach { client ->
                val item = JSONObject()
                item.put("id", client.id)
                item.put("name", client.name)
                item.put("company", client.company)
                item.put("website", client.website)
                item.put("needs", JSONArray(client.needs))
                item.put("notes", JSONArray(client.notes))
                item.put("concerns", JSONArray(client.concerns))
                item.put("whatsapps", JSONArray(client.whatsapps))
                item.put("rating", client.rating)
                array.put(item)
            }
            pendingPrefs(context).edit().putString(PENDING_KEY, array.toString()).apply()
        }
    }

    private fun clearPending(context: Context) {
        runCatching { pendingPrefs(context).edit().remove(PENDING_KEY).apply() }
    }

    private fun readPending(context: Context): List<SalesClient> = runCatching {
        val raw = pendingPrefs(context).getString(PENDING_KEY, null) ?: return emptyList()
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
                whatsapps = readStringList(item.optJSONArray("whatsapps")),
                rating = item.optInt("rating", 0)
            )
        }
    }.getOrDefault(emptyList())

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
                whatsapps = readStringList(item.optJSONArray("whatsapps")),
                rating = item.optInt("rating", 0)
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
                whatsapps = stringList(map["whatsapps"]),
                rating = (map["rating"] as? Number)?.toInt()?.coerceIn(0, 5) ?: 0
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
