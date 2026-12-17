package com.rhmvo.office.model

import java.util.Locale

data class TaskTrack(
    val id: String,
    val name: String,
    val order: Long = 0L,
    val pinned: Boolean = false
) {
    val isDefault: Boolean
        get() = id == DEFAULT_ID

    companion object {
        const val DEFAULT_ID = "default"
        const val DEFAULT_NAME = "عام"

        fun defaultTrack(order: Long = 0L, pinned: Boolean = false): TaskTrack =
            TaskTrack(
                id = DEFAULT_ID,
                name = DEFAULT_NAME,
                order = order,
                pinned = pinned
            )
    }
}

data class TaskItem(
    val id: String,
    val text: String,
    val done: Boolean = false,
    val starred: Boolean = false,
    val order: Long = 0L,
    val createdAtMillis: Long = 0L,
    val trackId: String? = null,
    val archived: Boolean = false,
    // Optional automation task fields. Documents written before this existed carry none of
    // them and read back as ordinary tasks.
    val kind: String = TaskHelper.KIND_TASK,
    val description: String = "",
    val schedule: String = "",
    // Which half of the office owns this task/automation. Null on documents written before
    // units existed; OfficeUnitHelper resolves those from their path.
    val unitId: String? = null,
    // Execution state the assistant writes back on the same document when «تنفيذ» is pressed.
    val executionStatus: String = "",
    val executionResult: String = "",
    val executionRequestedAtMillis: Long = 0L,
    val executionCompletedAtMillis: Long = 0L
) {
    val isAutomation: Boolean get() = kind == TaskHelper.KIND_AUTOMATION
}

data class TaskSeedEntry(
    val id: String,
    val text: String,
    val starred: Boolean,
    val order: Long
)

object TaskSeedData {
    private val rawSeedSpecs: List<Pair<String, Boolean>> = listOf(
        "نكلم عميل  ميداني" to true,
        "متابعة المختبرين للتطبيقات الباقية." to true,
        "ظبط عرض سعر كويس ل ميديا ستور" to false,
        "ظبط رابط لوحة تحكم البي تو بي" to false,
        "تخليص أوراق المكتب." to false,
        "تصليح علو استخدام cpu الهوست او فصله" to false,
        "فصل قاعدة بييانات انفكس" to false,
        "متابعة تنفيذ استراتيجيات انتشار المكتب." to false,
        "طباعة كروت جديدة." to false,
        "Tagr Online - مونتاج فيديو تاجر اونلاين" to false,
        "Tagr Online - Tagr Online - ميزة رابط الوصف" to false,
        "Tagr Online - Tagr Online - غير اسم تطبيق تاجر اونلاين" to false,
        "Tagr Online - Tagr Online - تفعيل دفع جوجل بلاي" to false,
        "Tagr Online - Tagr Online - اخذ ارار عملاءنا ف المبيعات" to false,
        "Tagr Online - الوصف  محتاج الخط بتاع الوصف يبقى اعرض" to false,
        "Tagr Online - حط امكانيه الاشتراك او تجديد الاشتراك من خلال جوجل بلاي" to false,
        "Tagr Online - ميزة رابط الوصف" to false
    )

    val initialTasks: List<TaskSeedEntry> = rawSeedSpecs.mapIndexed { index, (text, starred) ->
        TaskSeedEntry(
            id = String.format(Locale.US, "task_%02d", index + 1),
            text = text,
            starred = starred,
            order = (index + 1).toLong()
        )
    }
}

object TaskHelper {
    const val FIELD_TEXT = "text"
    const val FIELD_DONE = "done"
    const val FIELD_STARRED = "starred"
    const val FIELD_ORDER = "order"
    const val FIELD_CREATED_AT = "createdAt"
    const val FIELD_TRACK_ID = "trackId"
    const val FIELD_ARCHIVED = "archived"
    const val FIELD_KIND = "kind"
    const val FIELD_DESCRIPTION = "description"
    const val FIELD_SCHEDULE = "schedule"
    const val FIELD_EXECUTION_STATUS = "executionStatus"
    const val FIELD_EXECUTION_RESULT = "executionResult"
    const val FIELD_EXECUTION_REQUESTED_AT = "executionRequestedAt"
    const val FIELD_EXECUTION_COMPLETED_AT = "executionCompletedAt"
    const val KIND_TASK = "task"
    const val KIND_AUTOMATION = "automation"

    fun parseFromMap(
        id: String,
        data: Map<String, Any?>,
        createdAtMillis: Long = 0L
    ): TaskItem? {
        if (id.isBlank() || id == "_tracks") return null
        val text = (data[FIELD_TEXT] as? String) ?: return null
        val done = parseBoolean(data[FIELD_DONE], default = false)
        val starred = parseBoolean(data[FIELD_STARRED], default = false)
        val order = (data[FIELD_ORDER] as? Number)?.toLong() ?: 0L
        val trackId = (data[FIELD_TRACK_ID] as? String)?.trim()?.takeIf { it.isNotEmpty() }
        val archived = parseBoolean(data[FIELD_ARCHIVED], default = false)
        // Automation fields are optional: any task without them is a normal task.
        val kind = (data[FIELD_KIND] as? String)?.trim()?.lowercase()
            ?.takeIf { it.isNotEmpty() } ?: KIND_TASK
        val description = (data[FIELD_DESCRIPTION] as? String)?.trim().orEmpty()
        val schedule = (data[FIELD_SCHEDULE] as? String)?.trim().orEmpty()
        val unitId = (data[OfficeUnitHelper.FIELD_UNIT_ID] as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val executionStatus = (data[FIELD_EXECUTION_STATUS] as? String)?.trim().orEmpty()
        val executionResult = (data[FIELD_EXECUTION_RESULT] as? String)?.trim().orEmpty()
        val executionRequestedAt = parseMillis(data[FIELD_EXECUTION_REQUESTED_AT])
        val executionCompletedAt = parseMillis(data[FIELD_EXECUTION_COMPLETED_AT])

        return TaskItem(
            id = id,
            text = text,
            done = done,
            starred = starred,
            order = order,
            createdAtMillis = createdAtMillis,
            trackId = trackId,
            archived = archived,
            kind = kind,
            description = description,
            schedule = schedule,
            unitId = unitId,
            executionStatus = executionStatus,
            executionResult = executionResult,
            executionRequestedAtMillis = executionRequestedAt,
            executionCompletedAtMillis = executionCompletedAt
        )
    }

    /** Firestore hands back a Timestamp, a number or an ISO string depending on who wrote it. */
    private fun parseMillis(raw: Any?): Long = when (raw) {
        is Number -> raw.toLong()
        is String -> com.rhmvo.office.util.TimestampUtils.parseIsoToMillis(raw)
        is com.google.firebase.Timestamp -> raw.toDate().time
        else -> 0L
    }

    private fun parseBoolean(raw: Any?, default: Boolean): Boolean {
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> when {
                raw.trim().equals("true", ignoreCase = true) -> true
                raw.trim().equals("false", ignoreCase = true) -> false
                else -> default
            }
            else -> default
        }
    }

    fun activeTasks(tasks: List<TaskItem>): List<TaskItem> {
        return tasks.filterNot { it.archived }
    }

    fun archivedTasks(tasks: List<TaskItem>): List<TaskItem> {
        return sortTasks(tasks.filter { it.archived })
    }

    fun buildArchiveUpdatePayload(task: TaskItem, archived: Boolean): Map<String, Any> {
        return hashMapOf(
            FIELD_TEXT to task.text,
            FIELD_DONE to task.done,
            FIELD_STARRED to task.starred,
            FIELD_ORDER to task.order,
            FIELD_ARCHIVED to archived
        )
    }

    fun buildCompletionUpdatePayload(task: TaskItem, done: Boolean): Map<String, Any> {
        return hashMapOf(
            FIELD_TEXT to task.text,
            FIELD_DONE to done,
            FIELD_STARRED to task.starred,
            FIELD_ORDER to task.order,
            FIELD_ARCHIVED to done
        )
    }

    fun shouldAllowSeedingOnSnapshot(
        isSeededLocally: Boolean,
        taskDocCount: Int,
        isFromCache: Boolean,
        hadError: Boolean,
        isQuotaBlocked: Boolean
    ): Boolean {
        return !isSeededLocally &&
            taskDocCount == 0 &&
            !isFromCache &&
            !hadError &&
            !isQuotaBlocked
    }

    fun sortTasks(tasks: List<TaskItem>): List<TaskItem> {
        return tasks.sortedWith(
            compareByDescending<TaskItem> { it.starred }
                .thenBy { it.order }
                .thenBy { it.createdAtMillis }
                .thenBy { it.id }
        )
    }

    fun nextOrderForNewTask(tasks: List<TaskItem>): Long {
        val maxOrder = tasks.maxOfOrNull { it.order } ?: 0L
        return maxOrder + 1L
    }

    fun canSwapInSameGroup(first: TaskItem, second: TaskItem): Boolean {
        return first.starred == second.starred
    }

    fun computeOrderUpdatesForGroupMove(
        orderedList: List<TaskItem>,
        movedItemId: String
    ): List<Pair<String, Long>> {
        val movedItem = orderedList.firstOrNull { it.id == movedItemId } ?: return emptyList()
        val groupItems = orderedList.filter { it.starred == movedItem.starred }
        val existingOrders = groupItems.map { it.order }.sorted()
        val updates = ArrayList<Pair<String, Long>>()

        // Ensure strictly ascending order values within the group, preserving existing range when distinct
        val useExistingSortedSlots = existingOrders.distinct().size == groupItems.size
        var runningOrder = (existingOrders.firstOrNull() ?: 1L) - 1L
        groupItems.forEachIndexed { index, item ->
            val targetOrder = if (useExistingSortedSlots) {
                existingOrders[index]
            } else {
                runningOrder += 1L
                runningOrder
            }
            if (item.order != targetOrder) {
                updates.add(item.id to targetOrder)
            }
        }
        return updates
    }
}

object TaskTrackHelper {
    fun sortTracks(tracks: List<TaskTrack>): List<TaskTrack> {
        return tracks.sortedWith(
            compareByDescending<TaskTrack> { it.pinned }
                .thenBy { it.order }
                .thenBy { if (it.isDefault) 0 else 1 }
                .thenBy { it.id }
        )
    }

    fun ensureDefaultAndSort(tracks: List<TaskTrack>): List<TaskTrack> {
        val deduped = LinkedHashMap<String, TaskTrack>(tracks.size + 1)
        for (track in tracks) {
            val id = track.id.trim()
            if (id.isEmpty()) continue
            val normalized = if (id == TaskTrack.DEFAULT_ID) {
                track.copy(id = TaskTrack.DEFAULT_ID, name = TaskTrack.DEFAULT_NAME)
            } else {
                val safeName = track.name.trim()
                if (safeName.isEmpty()) continue
                track.copy(id = id, name = safeName)
            }
            deduped.putIfAbsent(normalized.id, normalized)
        }
        if (!deduped.containsKey(TaskTrack.DEFAULT_ID)) {
            deduped[TaskTrack.DEFAULT_ID] = TaskTrack.defaultTrack(order = 0L, pinned = false)
        }
        return sortTracks(deduped.values.toList())
    }

    fun normalizeSequentialOrders(tracks: List<TaskTrack>): List<TaskTrack> {
        return tracks.mapIndexed { index, track ->
            track.copy(order = (index + 1).toLong())
        }
    }

    fun resolveTaskTrackId(
        rawTrackId: String?,
        knownTrackIds: Set<String>? = null
    ): String {
        val trimmed = rawTrackId?.trim()?.takeIf { it.isNotEmpty() } ?: return TaskTrack.DEFAULT_ID
        if (knownTrackIds != null && !knownTrackIds.contains(trimmed)) {
            return TaskTrack.DEFAULT_ID
        }
        return trimmed
    }

    fun resolveTaskTrackId(
        task: TaskItem,
        tracks: List<TaskTrack>? = null
    ): String {
        val knownIds = tracks?.map { it.id }?.toSet()?.plus(TaskTrack.DEFAULT_ID)
        return resolveTaskTrackId(task.trackId, knownIds)
    }

    fun tasksForTrack(
        tasks: List<TaskItem>,
        trackId: String,
        tracks: List<TaskTrack>
    ): List<TaskItem> {
        val knownIds = tracks.map { it.id }.toSet() + TaskTrack.DEFAULT_ID
        val targetId = if (knownIds.contains(trackId)) trackId else TaskTrack.DEFAULT_ID
        return tasks.filter { !it.archived && resolveTaskTrackId(it.trackId, knownIds) == targetId }
    }

    fun openTaskCountsByTrack(
        tasks: List<TaskItem>,
        tracks: List<TaskTrack>
    ): Map<String, Int> {
        val knownIds = tracks.map { it.id }.toSet() + TaskTrack.DEFAULT_ID
        val counts = HashMap<String, Int>(tracks.size + 1)
        for (track in tracks) {
            counts[track.id] = 0
        }
        counts.putIfAbsent(TaskTrack.DEFAULT_ID, 0)
        for (task in tasks) {
            if (!task.archived && !task.done) {
                val resolvedId = resolveTaskTrackId(task.trackId, knownIds)
                counts[resolvedId] = (counts[resolvedId] ?: 0) + 1
            }
        }
        return counts
    }

    fun addTrack(
        currentTracks: List<TaskTrack>,
        newId: String,
        name: String
    ): List<TaskTrack> {
        val trimmedName = name.trim()
        val trimmedId = newId.trim()
        if (trimmedName.isEmpty() || trimmedId.isEmpty() || trimmedId == TaskTrack.DEFAULT_ID) {
            return ensureDefaultAndSort(currentTracks)
        }
        val base = ensureDefaultAndSort(currentTracks)
        if (base.any { it.id == trimmedId }) return base
        val nextOrder = (base.maxOfOrNull { it.order } ?: 0L) + 1L
        val updated = base + TaskTrack(
            id = trimmedId,
            name = trimmedName,
            order = nextOrder,
            pinned = false
        )
        return normalizeSequentialOrders(sortTracks(updated))
    }

    fun renameTrack(
        currentTracks: List<TaskTrack>,
        trackId: String,
        newName: String
    ): List<TaskTrack> {
        val trimmedName = newName.trim()
        if (trimmedName.isEmpty() || trackId == TaskTrack.DEFAULT_ID) {
            return ensureDefaultAndSort(currentTracks)
        }
        val base = ensureDefaultAndSort(currentTracks)
        val updated = base.map { track ->
            if (track.id == trackId) track.copy(name = trimmedName) else track
        }
        return normalizeSequentialOrders(sortTracks(updated))
    }

    fun togglePinTrack(
        currentTracks: List<TaskTrack>,
        trackId: String
    ): List<TaskTrack> {
        val base = ensureDefaultAndSort(currentTracks)
        val target = base.firstOrNull { it.id == trackId } ?: return base
        val nextPinned = !target.pinned
        val updated = if (nextPinned) {
            // Pinning places the tab at the front
            val others = base.filterNot { it.id == trackId }
            listOf(target.copy(pinned = true, order = 0L)) + others
        } else {
            base.map { track ->
                if (track.id == trackId) track.copy(pinned = false) else track
            }.let(::sortTracks)
        }
        return normalizeSequentialOrders(updated)
    }

    fun canSwapTracks(first: TaskTrack, second: TaskTrack): Boolean {
        return first.pinned == second.pinned
    }

    fun deleteTrackAndMoveTasks(
        currentTracks: List<TaskTrack>,
        currentTasks: List<TaskItem>,
        trackIdToDelete: String
    ): Pair<List<TaskTrack>, List<TaskItem>> {
        val baseTracks = ensureDefaultAndSort(currentTracks)
        if (trackIdToDelete == TaskTrack.DEFAULT_ID) {
            return baseTracks to currentTasks
        }
        val remainingTracks = normalizeSequentialOrders(
            sortTracks(baseTracks.filterNot { it.id == trackIdToDelete })
        )
        val updatedTasks = currentTasks.map { task ->
            if (task.trackId == trackIdToDelete) {
                task.copy(trackId = null)
            } else {
                task
            }
        }
        return remainingTracks to updatedTasks
    }
}

