package com.rhmvo.office.data

import android.util.AtomicFile
import com.rhmvo.office.model.TaskHelper
import com.rhmvo.office.model.TaskItem
import com.rhmvo.office.model.TaskTrack
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One server-confirmed snapshot, never backed up and never shared across accounts. */
internal class LastKnownTasksCache(directory: File) {
    private val file = AtomicFile(File(directory, "rhmvo-last-known-tasks-v1.json"))

    fun write(username: String, uid: String, snapshot: TasksSnapshot) {
        if (snapshot.tasks.isEmpty()) {
            clear()
            return
        }
        val data = JSONObject()
            .put("username", username)
            .put("uid", uid)
            .put("tasks", JSONArray(snapshot.tasks.map { it.toJson() }))
            .put("tracks", JSONArray(snapshot.tracks.map {
                JSONObject().put("id", it.id).put("name", it.name)
                    .put("order", it.order).put("pinned", it.pinned)
            }))
            .toString().toByteArray(Charsets.UTF_8)
        if (data.size > MAX_BYTES) {
            clear()
            return
        }
        val stream = file.startWrite()
        try {
            stream.write(data)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    fun read(username: String, uid: String): TasksSnapshot? = runCatching {
        val content = file.openRead().use { stream ->
            if (stream.available() !in 1..MAX_BYTES) return null
            stream.readBytes().toString(Charsets.UTF_8)
        }
        val json = JSONObject(content)
        if (json.getString("username") != username || json.getString("uid") != uid) return null
        val tasks = json.getJSONArray("tasks").objects { task ->
            TaskItem(
                id = task.getString("id"), text = task.getString("text"),
                done = task.getBoolean("done"), starred = task.getBoolean("starred"),
                order = task.getLong("order"), createdAtMillis = task.getLong("createdAtMillis"),
                trackId = task.optString("trackId").ifBlank { null },
                archived = task.getBoolean("archived"),
                kind = task.optString("kind", TaskHelper.KIND_TASK),
                description = task.optString("description"), schedule = task.optString("schedule"),
                unitId = task.optString("unitId").ifBlank { null },
                executionStatus = task.optString("executionStatus"),
                executionResult = task.optString("executionResult"),
                executionRequestedAtMillis = task.optLong("executionRequestedAtMillis"),
                executionCompletedAtMillis = task.optLong("executionCompletedAtMillis")
            )
        }
        if (tasks.isEmpty()) return null
        val tracks = json.getJSONArray("tracks").objects { track ->
            TaskTrack(track.getString("id"), track.getString("name"),
                track.getLong("order"), track.getBoolean("pinned"))
        }
        TasksSnapshot(tasks, tracks)
    }.getOrNull()

    fun clear() = file.delete()

    private fun <T> JSONArray.objects(parse: (JSONObject) -> T): List<T> =
        List(length()) { parse(getJSONObject(it)) }

    private fun TaskItem.toJson(): JSONObject = JSONObject()
        .put("id", id).put("text", text).put("done", done).put("starred", starred)
        .put("order", order).put("createdAtMillis", createdAtMillis).put("trackId", trackId)
        .put("archived", archived).put("kind", kind).put("description", description)
        .put("schedule", schedule).put("unitId", unitId).put("executionStatus", executionStatus)
        .put("executionResult", executionResult)
        .put("executionRequestedAtMillis", executionRequestedAtMillis)
        .put("executionCompletedAtMillis", executionCompletedAtMillis)

    private companion object {
        const val MAX_BYTES = 1024 * 1024
    }
}
