package com.rhmvo.office

import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ChatMessageMode
import com.rhmvo.office.model.EmployeePersonaHelper
import com.rhmvo.office.model.EmployeePersonaPalette
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.ui.components.PixelArtAvatars
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmployeePersonaUnitTest {

    private val tracks = listOf(
        TaskTrack(id = "t_marketing", name = "التسويق", order = 0),
        TaskTrack(id = "t_sales", name = "المبيعات", order = 1),
        TaskTrack(id = "t_tech", name = "التطوير", order = 2)
    )

    @Test
    fun `extractTrackName prefers explicit track field and falls back to Arabic markers`() {
        val explicitMsg = ChatMessage(
            id = "m1",
            roomId = "group",
            sender = "assistant",
            text = "تم تنفيذ المطلوب",
            track = "التسويق",
            createdAtIso = "2026-12-01T10:00:00Z",
            createdAtMillis = 1000L
        )
        assertEquals("التسويق", EmployeePersonaHelper.extractTrackName(explicitMsg))

        val dashMarkerMsg = explicitMsg.copy(
            track = null,
            text = "@Bo7sen Ai تنفيذ مهمة من مكتب RHM — المسار: المبيعات — المهمة: متابعة العميل"
        )
        assertEquals("المبيعات", EmployeePersonaHelper.extractTrackName(dashMarkerMsg))

        val bracketMsg = explicitMsg.copy(
            track = null,
            text = "[موظف مسار التطوير]\nبدأت فحص السيرفر الآن."
        )
        assertEquals("التطوير", EmployeePersonaHelper.extractTrackName(bracketMsg))

        val linePrefixMsg = explicitMsg.copy(
            track = null,
            text = "موظف التسويق: تم تحديث الحملة الإعلانية."
        )
        assertEquals("التسويق", EmployeePersonaHelper.extractTrackName(linePrefixMsg))

        val newExecMsg = explicitMsg.copy(
            track = null,
            text = "موظف المبيعات\nابدأ في تنفيذ مهمة: طباعة كروت جديدة."
        )
        assertEquals("المبيعات", EmployeePersonaHelper.extractTrackName(newExecMsg, tracks))

        val plainMsg = explicitMsg.copy(track = null, text = "أهلاً بكم جميعاً في المكتب")
        assertNull(EmployeePersonaHelper.extractTrackName(plainMsg))
    }

    @Test
    fun `resolveEmployeePersona resolves assistant persona with consistent color and ignores non-assistant`() {
        val assistantSales = ChatMessage(
            id = "m1",
            roomId = "group",
            sender = "assistant",
            text = "تم التواصل مع العميل",
            track = "المبيعات",
            createdAtIso = "2026-12-01T10:00:00Z",
            createdAtMillis = 1000L
        )
        val persona = EmployeePersonaHelper.resolveEmployeePersona(assistantSales, tracks)
        assertNotNull(persona)
        assertEquals("المبيعات", persona?.trackName)
        assertEquals("موظف المبيعات", persona?.displayName)
        assertEquals(EmployeePersonaPalette[1], persona?.color)
        assertEquals(1, persona?.hairIndex)

        val humanDirected = assistantSales.copy(sender = "ahmed")
        assertNull(EmployeePersonaHelper.resolveEmployeePersona(humanDirected, tracks))
        val badge = EmployeePersonaHelper.resolveTrackBadge(humanDirected, tracks)
        assertNotNull(badge)
        assertEquals("موظف المبيعات", badge?.label)
        assertEquals(EmployeePersonaPalette[1], badge?.color)
    }

    @Test
    fun `sender grouping key separates different track employees and groups same track`() {
        val msgMarketing1 = ChatMessage(
            id = "m1",
            roomId = "group",
            sender = "assistant",
            text = "رد التسويق 1",
            track = "التسويق",
            createdAtIso = "2026-12-01T10:00:00Z",
            createdAtMillis = 1000L
        )
        val msgMarketing2 = msgMarketing1.copy(
            id = "m2",
            text = "رد التسويق 2",
            createdAtMillis = 2000L
        )
        val msgTech = msgMarketing1.copy(
            id = "m3",
            text = "رد التطوير",
            track = "التطوير",
            createdAtMillis = 3000L
        )
        val msgGeneralAi = msgMarketing1.copy(
            id = "m4",
            text = "رد عام",
            track = null,
            createdAtMillis = 4000L
        )

        assertEquals(
            EmployeePersonaHelper.resolveSenderGroupingKey(msgMarketing1, tracks),
            EmployeePersonaHelper.resolveSenderGroupingKey(msgMarketing2, tracks)
        )
        assertNotEquals(
            EmployeePersonaHelper.resolveSenderGroupingKey(msgMarketing1, tracks),
            EmployeePersonaHelper.resolveSenderGroupingKey(msgTech, tracks)
        )
        assertNotEquals(
            EmployeePersonaHelper.resolveSenderGroupingKey(msgTech, tracks),
            EmployeePersonaHelper.resolveSenderGroupingKey(msgGeneralAi, tracks)
        )
    }

    @Test
    fun `buildDirectedMessageText and formatDisplayBodyText keep employee routing and clean bubble copy`() {
        val first = EmployeePersonaHelper.buildDirectedMessageText("التسويق", "جهز تقرير اليوم")
        assertEquals("موظف التسويق\nجهز تقرير اليوم", first)

        val alreadyDirected = EmployeePersonaHelper.buildDirectedMessageText("التسويق", first)
        assertEquals(first, alreadyDirected)

        assertEquals(
            "جهز تقرير اليوم",
            EmployeePersonaHelper.formatDisplayBodyText(first, "التسويق")
        )
        assertEquals(
            "ابدأ في تنفيذ مهمة: طباعة كروت جديدة.",
            EmployeePersonaHelper.formatDisplayBodyText(
                "موظف المبيعات\nابدأ في تنفيذ مهمة: طباعة كروت جديدة.",
                "المبيعات"
            )
        )
        assertEquals(
            "ابدأ في تنفيذ مهمة: راجع العرض",
            EmployeePersonaHelper.formatDisplayBodyText(
                "@Bo7sen Ai تنفيذ مهمة من مكتب RHM — المسار: المبيعات — المهمة: راجع العرض",
                "المبيعات"
            )
        )
    }

    @Test
    fun `resolveTrackNameWithContext inherits track from quoted or preceding directed message only`() {
        val directedUser = ChatMessage(
            id = "u1",
            roomId = "group",
            sender = "ahmed",
            text = "موظف المبيعات\nابدأ في تنفيذ مهمة: راجع العرض",
            createdAtIso = "2026-12-01T10:00:00Z",
            createdAtMillis = 10_000L
        )
        val untaggedAiReply = ChatMessage(
            id = "a1",
            roomId = "group",
            sender = "assistant",
            text = "تم البدء في مراجعة العرض وسأوافيك بالتفاصيل.",
            createdAtIso = "2026-12-01T10:01:00Z",
            createdAtMillis = 20_000L
        )
        assertEquals(
            "المبيعات",
            EmployeePersonaHelper.resolveTrackNameWithContext(
                message = untaggedAiReply,
                quotedMessage = null,
                precedingMessages = listOf(directedUser),
                tracks = tracks
            )
        )

        val plainUserAfter = ChatMessage(
            id = "u2",
            roomId = "group",
            sender = "ahmed",
            text = "سؤال عام للجميع",
            createdAtIso = "2026-12-01T10:02:00Z",
            createdAtMillis = 30_000L
        )
        val generalAiAfter = untaggedAiReply.copy(id = "a2", createdAtMillis = 40_000L)
        assertNull(
            EmployeePersonaHelper.resolveTrackNameWithContext(
                message = generalAiAfter,
                quotedMessage = null,
                precedingMessages = listOf(directedUser, untaggedAiReply, plainUserAfter),
                tracks = tracks
            )
        )

        val quotedAiAfter = generalAiAfter.copy(replyToId = "u1")
        assertEquals(
            "المبيعات",
            EmployeePersonaHelper.resolveTrackNameWithContext(
                message = quotedAiAfter,
                quotedMessage = directedUser,
                precedingMessages = listOf(directedUser, untaggedAiReply, plainUserAfter),
                tracks = tracks
            )
        )
    }

    @Test
    fun `firestore rest client omits track key on commit to comply with rules and parses incoming track`() {
        val commitJson = FirebaseRestClient.buildCommitMessageJson(
            docId = "doc_track",
            roomId = "group",
            sender = "ahmed",
            text = "موظف المبيعات\nابدأ في تنفيذ مهمة: راجع العرض",
            mentions = listOf("assistant"),
            mode = ChatMessageMode.AI,
            track = "المبيعات"
        )
        assertTrue(!commitJson.contains(""""track":"""))
        assertTrue(commitJson.contains(""""roomId":{"stringValue":"group"}"""))
        assertTrue(commitJson.contains("موظف المبيعات"))

        val doc = JSONObject(
            """
            {
              "name": "projects/p/databases/(default)/documents/messages/msg_emp",
              "fields": {
                "roomId": { "stringValue": "group" },
                "sender": { "stringValue": "assistant" },
                "text": { "stringValue": "تم تجهيز العرض المطلوب" },
                "mode": { "stringValue": "ai" },
                "track": { "stringValue": "المبيعات" },
                "createdAt": { "timestampValue": "2026-12-01T10:05:00Z" }
              }
            }
            """.trimIndent()
        )
        val parsed = FirebaseRestClient.parseSingleMessageDoc(doc)
        assertNotNull(parsed)
        assertEquals("المبيعات", parsed?.track)
        assertEquals("group", parsed?.roomId)
    }

    @Test
    fun `pixel art employee sprites have valid 16x16 grid and apply distinct shirt colors`() {
        val shirtA = 0xFF0E7490.toInt()
        val shirtB = 0xFFB45309.toInt()
        val spriteA = PixelArtAvatars.getEmployeeSprite(shirtA, hairIndex = 0)
        val spriteB = PixelArtAvatars.getEmployeeSprite(shirtB, hairIndex = 1)

        assertEquals(16, spriteA.rows.size)
        assertEquals(16, spriteB.rows.size)
        spriteA.rows.forEach { row ->
            assertEquals(16, row.length)
            row.forEach { ch -> assertTrue(spriteA.palette.containsKey(ch)) }
        }
        assertNotEquals(spriteA.toArgbPixels().toList(), spriteB.toArgbPixels().toList())
    }
}
