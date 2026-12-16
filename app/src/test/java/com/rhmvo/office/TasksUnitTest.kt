package com.rhmvo.office

import androidx.compose.ui.graphics.Color
import com.rhmvo.office.model.TaskHelper
import com.rhmvo.office.model.TaskItem
import com.rhmvo.office.model.TaskSeedData
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.model.TaskTrackHelper
import com.rhmvo.office.ui.screens.EgyptOfficeLighting
import com.rhmvo.office.ui.screens.OfficeLayoutRules
import com.rhmvo.office.ui.screens.OfficeRoomZone
import com.rhmvo.office.ui.screens.VirtualOfficePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TasksUnitTest {

    @Test
    fun `seed list has exactly 17 tasks with fixed ids task_01 to task_17 and 2 starred`() {
        val seeds = TaskSeedData.initialTasks
        assertEquals(17, seeds.size)
        assertEquals(2, seeds.count { it.starred })

        seeds.forEachIndexed { index, entry ->
            val expectedId = "task_%02d".format(java.util.Locale.US, index + 1)
            assertEquals(expectedId, entry.id)
            assertEquals((index + 1).toLong(), entry.order)
            assertEquals(index < 2, entry.starred)
        }
    }

    @Test
    fun `seed list preserves exact strings including double spaces and Tagr Online prefixes`() {
        val expectedTexts = listOf(
            "نكلم عميل  ميداني",
            "متابعة المختبرين للتطبيقات الباقية.",
            "ظبط عرض سعر كويس ل ميديا ستور",
            "ظبط رابط لوحة تحكم البي تو بي",
            "تخليص أوراق المكتب.",
            "تصليح علو استخدام cpu الهوست او فصله",
            "فصل قاعدة بييانات انفكس",
            "متابعة تنفيذ استراتيجيات انتشار المكتب.",
            "طباعة كروت جديدة.",
            "Tagr Online - مونتاج فيديو تاجر اونلاين",
            "Tagr Online - Tagr Online - ميزة رابط الوصف",
            "Tagr Online - Tagr Online - غير اسم تطبيق تاجر اونلاين",
            "Tagr Online - Tagr Online - تفعيل دفع جوجل بلاي",
            "Tagr Online - Tagr Online - اخذ ارار عملاءنا ف المبيعات",
            "Tagr Online - الوصف  محتاج الخط بتاع الوصف يبقى اعرض",
            "Tagr Online - حط امكانيه الاشتراك او تجديد الاشتراك من خلال جوجل بلاي",
            "Tagr Online - ميزة رابط الوصف"
        )
        assertEquals(expectedTexts, TaskSeedData.initialTasks.map { it.text })
    }

    @Test
    fun `sortTasks places starred items first then sorts by order keeping done tasks in list`() {
        val items = listOf(
            TaskItem(id = "task_03", text = "c", done = false, starred = false, order = 3),
            TaskItem(id = "task_01", text = "a", done = true, starred = true, order = 1),
            TaskItem(id = "task_04", text = "d", done = true, starred = false, order = 4),
            TaskItem(id = "task_02", text = "b", done = false, starred = true, order = 2)
        )

        val sorted = TaskHelper.sortTasks(items)
        assertEquals(listOf("task_01", "task_02", "task_03", "task_04"), sorted.map { it.id })
    }

    @Test
    fun `group swap guard and reorder computation preserve starred boundary and update order`() {
        val t1 = TaskItem(id = "task_01", text = "1", starred = true, order = 1)
        val t2 = TaskItem(id = "task_02", text = "2", starred = true, order = 2)
        val t3 = TaskItem(id = "task_03", text = "3", starred = false, order = 3)
        val t4 = TaskItem(id = "task_04", text = "4", starred = false, order = 4)

        assertTrue(TaskHelper.canSwapInSameGroup(t1, t2))
        assertFalse(TaskHelper.canSwapInSameGroup(t2, t3))

        val movedUnstarred = listOf(t1, t2, t4, t3)
        val updates = TaskHelper.computeOrderUpdatesForGroupMove(movedUnstarred, "task_04")
        assertEquals(listOf("task_04" to 3L, "task_03" to 4L), updates)
    }

    @Test
    fun `tasks with missing blank or unknown trackId belong to default track عام`() {
        val tracks = TaskTrackHelper.ensureDefaultAndSort(
            listOf(
                TaskTrack(id = "dev", name = "التطوير", order = 2L, pinned = false)
            )
        )
        assertEquals(TaskTrack.DEFAULT_ID, tracks.first().id)
        assertEquals("عام", tracks.first().name)

        val legacyNoTrack = TaskItem(id = "t1", text = "مهمة قديمة", done = false, trackId = null)
        val blankTrack = TaskItem(id = "t2", text = "مهمة فارغة", done = false, trackId = "   ")
        val orphanTrack = TaskItem(id = "t3", text = "مسار محذوف", done = true, trackId = "missing_id")
        val devOpenTask = TaskItem(id = "t4", text = "تطوير", done = false, trackId = "dev")
        val devDoneTask = TaskItem(id = "t5", text = "تطوير منجز", done = true, trackId = "dev")

        assertEquals(TaskTrack.DEFAULT_ID, TaskTrackHelper.resolveTaskTrackId(legacyNoTrack, tracks))
        assertEquals(TaskTrack.DEFAULT_ID, TaskTrackHelper.resolveTaskTrackId(blankTrack, tracks))
        assertEquals(TaskTrack.DEFAULT_ID, TaskTrackHelper.resolveTaskTrackId(orphanTrack, tracks))
        assertEquals("dev", TaskTrackHelper.resolveTaskTrackId(devOpenTask, tracks))

        val allTasks = listOf(legacyNoTrack, blankTrack, orphanTrack, devOpenTask, devDoneTask)
        val defaultList = TaskTrackHelper.tasksForTrack(allTasks, TaskTrack.DEFAULT_ID, tracks)
        assertEquals(listOf("t1", "t2", "t3"), defaultList.map { it.id })

        val devList = TaskTrackHelper.tasksForTrack(allTasks, "dev", tracks)
        assertEquals(listOf("t4", "t5"), devList.map { it.id })

        val openCounts = TaskTrackHelper.openTaskCountsByTrack(allTasks, tracks)
        assertEquals(2, openCounts[TaskTrack.DEFAULT_ID])
        assertEquals(1, openCounts["dev"])
    }

    @Test
    fun `deleting a track removes it and moves its tasks to default track عام`() {
        val tracks = listOf(
            TaskTrack.defaultTrack(order = 1L),
            TaskTrack(id = "sales", name = "المبيعات", order = 2L),
            TaskTrack(id = "tech", name = "التقنية", order = 3L)
        )
        val tasks = listOf(
            TaskItem(id = "t1", text = "في العام", trackId = null),
            TaskItem(id = "t2", text = "مبيعات 1", trackId = "sales"),
            TaskItem(id = "t3", text = "مبيعات 2", trackId = "sales"),
            TaskItem(id = "t4", text = "تقنية 1", trackId = "tech")
        )

        val (remainingTracks, updatedTasks) = TaskTrackHelper.deleteTrackAndMoveTasks(
            currentTracks = tracks,
            currentTasks = tasks,
            trackIdToDelete = "sales"
        )

        assertEquals(listOf(TaskTrack.DEFAULT_ID, "tech"), remainingTracks.map { it.id })
        assertNull(updatedTasks.first { it.id == "t2" }.trackId)
        assertNull(updatedTasks.first { it.id == "t3" }.trackId)
        assertEquals("tech", updatedTasks.first { it.id == "t4" }.trackId)

        val defaultTasks = TaskTrackHelper.tasksForTrack(updatedTasks, TaskTrack.DEFAULT_ID, remainingTracks)
        assertEquals(listOf("t1", "t2", "t3"), defaultTasks.map { it.id })
    }

    @Test
    fun `pinning track places it at the front and default track cannot be deleted`() {
        val tracks = listOf(
            TaskTrack.defaultTrack(order = 1L),
            TaskTrack(id = "a", name = "أ", order = 2L),
            TaskTrack(id = "b", name = "ب", order = 3L)
        )
        val pinnedB = TaskTrackHelper.togglePinTrack(tracks, "b")
        assertEquals(listOf("b", TaskTrack.DEFAULT_ID, "a"), pinnedB.map { it.id })
        assertTrue(pinnedB.first().pinned)

        val (afterDefaultDeleteAttempt, _) = TaskTrackHelper.deleteTrackAndMoveTasks(
            currentTracks = pinnedB,
            currentTasks = emptyList(),
            trackIdToDelete = TaskTrack.DEFAULT_ID
        )
        assertEquals(listOf("b", TaskTrack.DEFAULT_ID, "a"), afterDefaultDeleteAttempt.map { it.id })
    }

    @Test
    fun `parseFromMap defaults missing archived to false and respects explicit archived values`() {
        val legacyDoc = TaskHelper.parseFromMap(
            id = "task_old",
            data = mapOf(
                TaskHelper.FIELD_TEXT to "مهمة قديمة",
                TaskHelper.FIELD_DONE to true,
                TaskHelper.FIELD_STARRED to false,
                TaskHelper.FIELD_ORDER to 5L
            ),
            createdAtMillis = 100L
        )
        assertEquals("task_old", legacyDoc?.id)
        assertEquals("مهمة قديمة", legacyDoc?.text)
        assertTrue(legacyDoc?.done == true)
        assertFalse(legacyDoc?.archived == true)

        val archivedDoc = TaskHelper.parseFromMap(
            id = "task_arch",
            data = mapOf(
                TaskHelper.FIELD_TEXT to "مهمة مؤرشفة",
                TaskHelper.FIELD_DONE to true,
                TaskHelper.FIELD_STARRED to true,
                TaskHelper.FIELD_ORDER to 2L,
                TaskHelper.FIELD_TRACK_ID to "dev",
                TaskHelper.FIELD_ARCHIVED to true
            )
        )
        assertTrue(archivedDoc?.archived == true)
        assertEquals("dev", archivedDoc?.trackId)

        val stringArchived = TaskHelper.parseFromMap(
            id = "task_str",
            data = mapOf(
                TaskHelper.FIELD_TEXT to "نصي",
                TaskHelper.FIELD_ARCHIVED to "true"
            )
        )
        assertTrue(stringArchived?.archived == true)

        val numberUnarchived = TaskHelper.parseFromMap(
            id = "task_num",
            data = mapOf(
                TaskHelper.FIELD_TEXT to "رقمي",
                TaskHelper.FIELD_ARCHIVED to 0
            )
        )
        assertFalse(numberUnarchived?.archived == true)

        assertNull(TaskHelper.parseFromMap(id = "_tracks", data = mapOf(TaskHelper.FIELD_TEXT to "ignored")))
        assertNull(TaskHelper.parseFromMap(id = "missing_text", data = mapOf(TaskHelper.FIELD_DONE to false)))
    }

    @Test
    fun `archived tasks are excluded from main track list and open counts and appear in archive`() {
        val tracks = listOf(
            TaskTrack.defaultTrack(order = 1L),
            TaskTrack(id = "sales", name = "المبيعات", order = 2L)
        )
        val openDefault = TaskItem(id = "t1", text = "مفتوحة", done = false, archived = false, order = 1L)
        val doneNotArchived = TaskItem(id = "t2", text = "منتهية غير مؤرشفة", done = true, archived = false, order = 2L)
        val doneArchived = TaskItem(id = "t3", text = "مؤرشفة 1", done = true, starred = true, archived = true, order = 3L)
        val salesArchived = TaskItem(
            id = "t4",
            text = "مؤرشفة مبيعات",
            done = true,
            archived = true,
            trackId = "sales",
            order = 4L
        )
        val salesOpen = TaskItem(
            id = "t5",
            text = "مبيعات مفتوحة",
            done = false,
            archived = false,
            trackId = "sales",
            order = 5L
        )
        val allTasks = listOf(openDefault, doneNotArchived, doneArchived, salesArchived, salesOpen)

        assertEquals(listOf("t1", "t2", "t5"), TaskHelper.activeTasks(allTasks).map { it.id })
        assertEquals(listOf("t3", "t4"), TaskHelper.archivedTasks(allTasks).map { it.id })

        val defaultTrackTasks = TaskTrackHelper.tasksForTrack(allTasks, TaskTrack.DEFAULT_ID, tracks)
        assertEquals(listOf("t1", "t2"), defaultTrackTasks.map { it.id })

        val salesTrackTasks = TaskTrackHelper.tasksForTrack(allTasks, "sales", tracks)
        assertEquals(listOf("t5"), salesTrackTasks.map { it.id })

        val counts = TaskTrackHelper.openTaskCountsByTrack(allTasks, tracks)
        assertEquals(1, counts[TaskTrack.DEFAULT_ID])
        assertEquals(1, counts["sales"])
    }

    @Test
    fun `buildArchiveUpdatePayload always preserves required task text and metadata`() {
        val task = TaskItem(
            id = "t1",
            text = "إغلاق الحسابات",
            done = true,
            starred = true,
            order = 7L,
            archived = false
        )

        val archivePayload = TaskHelper.buildArchiveUpdatePayload(task, archived = true)
        assertEquals("إغلاق الحسابات", archivePayload[TaskHelper.FIELD_TEXT])
        assertEquals(true, archivePayload[TaskHelper.FIELD_DONE])
        assertEquals(true, archivePayload[TaskHelper.FIELD_STARRED])
        assertEquals(7L, archivePayload[TaskHelper.FIELD_ORDER])
        assertEquals(true, archivePayload[TaskHelper.FIELD_ARCHIVED])

        val restorePayload = TaskHelper.buildArchiveUpdatePayload(task.copy(archived = true), archived = false)
        assertEquals("إغلاق الحسابات", restorePayload[TaskHelper.FIELD_TEXT])
        assertEquals(false, restorePayload[TaskHelper.FIELD_ARCHIVED])
    }

    @Test
    fun `shouldAllowSeedingOnSnapshot never runs from cache, after error, during quota block, or when already seeded`() {
        assertTrue(
            TaskHelper.shouldAllowSeedingOnSnapshot(
                isSeededLocally = false,
                taskDocCount = 0,
                isFromCache = false,
                hadError = false,
                isQuotaBlocked = false
            )
        )
        assertFalse(
            TaskHelper.shouldAllowSeedingOnSnapshot(
                isSeededLocally = false,
                taskDocCount = 0,
                isFromCache = true,
                hadError = false,
                isQuotaBlocked = false
            )
        )
        assertFalse(
            TaskHelper.shouldAllowSeedingOnSnapshot(
                isSeededLocally = false,
                taskDocCount = 0,
                isFromCache = false,
                hadError = true,
                isQuotaBlocked = false
            )
        )
        assertFalse(
            TaskHelper.shouldAllowSeedingOnSnapshot(
                isSeededLocally = false,
                taskDocCount = 0,
                isFromCache = false,
                hadError = false,
                isQuotaBlocked = true
            )
        )
        assertFalse(
            TaskHelper.shouldAllowSeedingOnSnapshot(
                isSeededLocally = true,
                taskDocCount = 0,
                isFromCache = false,
                hadError = false,
                isQuotaBlocked = false
            )
        )
        assertFalse(
            TaskHelper.shouldAllowSeedingOnSnapshot(
                isSeededLocally = false,
                taskDocCount = 3,
                isFromCache = false,
                hadError = false,
                isQuotaBlocked = false
            )
        )
    }

    @Test
    fun `adding task directly to a track updates track list and wakes idle virtual office employee`() {
        val tracks = listOf(
            TaskTrack.defaultTrack(order = 1L),
            TaskTrack(id = "sales", name = "المبيعات", order = 2L)
        )
        val initialTasks = emptyList<TaskItem>()
        val idleEmployees = VirtualOfficePlanner.buildEmployees(tracks, initialTasks)
        val salesBefore = idleEmployees.first { it.track.id == "sales" }
        assertTrue(salesBefore.isIdle)
        assertEquals(0, salesBefore.openTasks.size)

        val newOrder = TaskHelper.nextOrderForNewTask(initialTasks)
        val afterAddTasks = listOf(
            TaskItem(
                id = "new_sales_task",
                text = "التواصل مع عميل جديد",
                done = false,
                starred = true,
                order = newOrder,
                trackId = "sales"
            )
        )

        val trackTasks = TaskTrackHelper.tasksForTrack(afterAddTasks, "sales", tracks)
        assertEquals(listOf("new_sales_task"), trackTasks.map { it.id })

        val updatedEmployees = VirtualOfficePlanner.buildEmployees(tracks, afterAddTasks)
        val salesAfter = updatedEmployees.first { it.track.id == "sales" }
        assertFalse(salesAfter.isIdle)
        assertEquals(1, salesAfter.openTasks.size)
        assertEquals("التواصل مع عميل جديد", salesAfter.openTasks.first().text)
    }

    @Test
    fun `egypt office lighting transitions smoothly across day, sunset, night, and dawn in Cairo time`() {
        val midday = EgyptOfficeLighting.paletteForMinuteOfDay(12f * 60f)
        assertEquals(0f, midday.nightFactor, 0.001f)
        assertEquals(0f, midday.duskGlowFactor, 0.001f)
        assertEquals(Color(0xFFF8F1E2), midday.headerBg)
        assertEquals(Color(0xFFF3EAD7), midday.wallLeftTop)
        assertEquals(Color(0xFFDFC39B), midday.floorTileLight)

        val sunset = EgyptOfficeLighting.paletteForMinuteOfDay(17f * 60f)
        assertTrue(sunset.duskGlowFactor > 0.4f)
        assertTrue(sunset.nightFactor > 0f && sunset.nightFactor < 0.5f)

        val night = EgyptOfficeLighting.paletteForMinuteOfDay(22f * 60f)
        assertEquals(1f, night.nightFactor, 0.001f)
        assertEquals(Color(0xFF101828), night.headerBg)
        assertEquals(Color(0xFF070D22), night.windowSkyTop)

        val dawn = EgyptOfficeLighting.paletteForMinuteOfDay(5f * 60f + 30f)
        assertTrue(dawn.nightFactor > 0.2f && dawn.nightFactor < 1f)
        assertTrue(dawn.duskGlowFactor > 0.2f)
    }

    @Test
    fun `egypt office lighting resolves current minute strictly in Africa Cairo timezone`() {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 4, 18, 30, 0)
        }
        val cairoMinute = EgyptOfficeLighting.currentCairoMinuteOfDay(utcCal.timeInMillis)
        // December in Cairo is UTC+2 -> 18:30 UTC == 20:30 Cairo (1230 minutes)
        assertEquals(20f * 60f + 30f, cairoMinute, 0.001f)
        val palette = EgyptOfficeLighting.paletteForCairoTime(utcCal.timeInMillis)
        assertEquals(1f, palette.nightFactor, 0.001f)
    }

    @Test
    fun `ahmed and aboelazm move between managers room and lounge based on open tasks`() {
        val tracks = listOf(
            TaskTrack(id = "sales", name = "المبيعات", order = 1L),
            TaskTrack(id = "ops", name = "التشغيل", order = 2L)
        )

        val idleEmployees = VirtualOfficePlanner.buildEmployees(tracks, emptyList())
        val managersIdle = OfficeLayoutRules.resolveManagers(idleEmployees)
        assertEquals(listOf("Ahmed", "AboelAzm"), managersIdle.map { it.name })
        assertTrue(managersIdle.all { it.zone == OfficeRoomZone.LOUNGE_ROOM })
        managersIdle.forEach { mgr ->
            assertTrue(mgr.seatGx > 0f && mgr.seatGx < OfficeLayoutRules.ROOM_WIDTH)
            assertTrue(mgr.seatGy < 0f && mgr.seatGy > -OfficeLayoutRules.ROOM_DEPTH)
        }

        val activeTasks = listOf(
            TaskItem(id = "t1", text = "مهمة مفتوحة", done = false, trackId = "sales")
        )
        val activeEmployees = VirtualOfficePlanner.buildEmployees(tracks, activeTasks)
        val managersActive = OfficeLayoutRules.resolveManagers(activeEmployees)
        assertEquals(listOf("Ahmed", "AboelAzm"), managersActive.map { it.name })
        assertTrue(managersActive.all { it.zone == OfficeRoomZone.MANAGERS_ROOM })
        managersActive.forEach { mgr ->
            assertTrue(mgr.seatGx < 0f && mgr.seatGx > -OfficeLayoutRules.ROOM_DEPTH)
            assertTrue(mgr.seatGy > 0f && mgr.seatGy < OfficeLayoutRules.ROOM_WIDTH)
        }
    }

    @Test
    fun `working desks never overlap upper lounge or managers partition walls`() {
        for (workingCount in 1..9) {
            for (tallAspect in listOf(false, true)) {
                val desks = OfficeLayoutRules.computeWorkingDeskPositions(workingCount, tallAspect)
                assertEquals(workingCount, desks.size)
                desks.forEach { (gx, gy, _) ->
                    assertTrue("Desk gx=$gx too close to gx=0 partition", gx >= OfficeLayoutRules.MIN_DESK_G)
                    assertTrue("Desk gy=$gy too close to gy=0 partition", gy >= OfficeLayoutRules.MIN_DESK_G)
                }
            }
        }
    }

    @Test
    fun `lounge seats are strictly inside lounge bounds and distinct for employees plus managers`() {
        val coords = (0 until 8).map { OfficeLayoutRules.seatForOccupant(it) }
        coords.forEach { slot ->
            assertTrue(slot.gx > 0.1f && slot.gx < OfficeLayoutRules.ROOM_WIDTH - 0.1f)
            assertTrue(slot.gy < -0.1f && slot.gy > -OfficeLayoutRules.ROOM_DEPTH + 0.1f)
        }
        val uniquePairs = coords.map { "${it.gx}:${it.gy}" }.toSet()
        assertEquals(coords.size, uniquePairs.size)
    }
}
