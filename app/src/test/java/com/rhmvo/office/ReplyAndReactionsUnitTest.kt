package com.rhmvo.office

import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ReactionType
import com.rhmvo.office.util.ChatInteractionHelper
import com.rhmvo.office.util.ChatSyncHelper
import com.rhmvo.office.util.ReactionChipSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyAndReactionsUnitTest {

    @Test
    fun `reaction types contain only thumbs up, yellow heart, and laugh with no red heart`() {
        val entries = ReactionType.entries
        assertEquals(3, entries.size)
        assertEquals(listOf("like", "yellow_heart", "laugh"), entries.map { it.key })
        assertEquals(listOf("👍", "💛", "😂"), entries.map { it.emoji })
        assertFalse(entries.any { it.emoji == "❤️" || it.emoji == "❤" })
        assertEquals(ReactionType.YELLOW_HEART, ReactionType.fromKey("yellow_heart"))
        assertNull(ReactionType.fromKey("heart"))
    }

    @Test
    fun `reply preview normalizes whitespace, limits to 100 chars, and falls back for photo or voice`() {
        val longText = "سطر أول\nسطر ثاني   " + "أ".repeat(120)
        val textMessage = ChatMessage(
            id = "m1",
            roomId = "group",
            sender = "ahmed",
            text = longText,
            createdAtIso = "2026-11-27T11:00:00Z",
            createdAtMillis = 1_000L
        )
        val preview = ChatInteractionHelper.formatReplyPreview(
            message = textMessage,
            photoFallbackLabel = "صورة",
            voiceFallbackFormat = { dur -> "رسالة صوتية ($dur)" }
        )
        assertTrue(preview.length <= ChatInteractionHelper.MAX_REPLY_PREVIEW_CHARS)
        assertEquals(100, preview.length)
        assertTrue(preview.endsWith("…"))
        assertFalse(preview.contains('\n'))

        val photoMessage = textMessage.copy(text = "", imageBase64 = "abc123")
        assertEquals(
            "صورة",
            ChatInteractionHelper.formatReplyPreview(photoMessage, "صورة") { "رسالة صوتية ($it)" }
        )

        val voiceMessage = textMessage.copy(text = "", audioBase64 = "aud123", audioDurationSec = 14)
        assertEquals(
            "رسالة صوتية (0:14)",
            ChatInteractionHelper.formatReplyPreview(voiceMessage, "صورة") { "رسالة صوتية ($it)" }
        )
    }

    @Test
    fun `reaction toggle adds new reaction, removes same reaction, and replaces different reaction per user`() {
        val initial = mapOf("abol3zm" to "like")

        // Add for ahmed
        val keyAfterAdd = ChatInteractionHelper.computeNextReactionKey(initial, "ahmed", ReactionType.YELLOW_HEART)
        assertEquals("yellow_heart", keyAfterAdd)
        val afterAdd = ChatInteractionHelper.applyReactionChange(initial, "ahmed", keyAfterAdd)
        assertEquals(mapOf("abol3zm" to "like", "ahmed" to "yellow_heart"), afterAdd)

        // Tap different reaction -> replaces only ahmed's reaction
        val keyAfterReplace = ChatInteractionHelper.computeNextReactionKey(afterAdd, "ahmed", ReactionType.LAUGH)
        assertEquals("laugh", keyAfterReplace)
        val afterReplace = ChatInteractionHelper.applyReactionChange(afterAdd, "ahmed", keyAfterReplace)
        assertEquals(mapOf("abol3zm" to "like", "ahmed" to "laugh"), afterReplace)

        // Tap same reaction -> removes only ahmed's reaction
        val keyAfterRemove = ChatInteractionHelper.computeNextReactionKey(afterReplace, "ahmed", ReactionType.LAUGH)
        assertNull(keyAfterRemove)
        val afterRemove = ChatInteractionHelper.applyReactionChange(afterReplace, "ahmed", keyAfterRemove)
        assertEquals(mapOf("abol3zm" to "like"), afterRemove)
    }

    @Test
    fun `reaction aggregation counts occurrences in canonical order and marks current user chip`() {
        val reactions = mapOf(
            "ahmed" to "yellow_heart",
            "shawkat" to "like",
            "abol3zm" to "yellow_heart",
            "assistant" to "laugh"
        )
        val chips = ChatInteractionHelper.aggregateReactions(reactions, "ahmed")
        assertEquals(
            listOf(
                ReactionChipSummary(ReactionType.LIKE, 1, isSelectedByMe = false),
                ReactionChipSummary(ReactionType.YELLOW_HEART, 2, isSelectedByMe = true),
                ReactionChipSummary(ReactionType.LAUGH, 1, isSelectedByMe = false)
            ),
            chips
        )
        assertTrue(ChatInteractionHelper.aggregateReactions(emptyMap(), "ahmed").isEmpty())
    }

    @Test
    fun `firestore polling query limit is 50 messages`() {
        assertEquals(50, FirebaseRestClient.CHAT_MESSAGES_LIMIT)
    }

    @Test
    fun `reaction patch URL and body serialize set and remove via updateMask fieldPaths`() {
        val url = FirebaseRestClient.buildReactionPatchUrl("msgABC123", "ahmed")
        assertTrue(url.contains("updateMask.fieldPaths=reactions.ahmed"))
        assertTrue(url.contains("updateMask.fieldPaths=updatedAt"))

        val testUpdatedAt = "2026-11-27T19:50:00.000Z"
        val setBody = FirebaseRestClient.buildReactionPatchBodyJson("ahmed", "yellow_heart", testUpdatedAt)
        assertEquals(
            """{"fields":{"reactions":{"mapValue":{"fields":{"ahmed":{"stringValue":"yellow_heart"}}}},"updatedAt":{"timestampValue":"2026-11-27T19:50:00.000Z"}}}""",
            setBody
        )

        val deleteBody = FirebaseRestClient.buildReactionPatchBodyJson("ahmed", null, testUpdatedAt)
        assertEquals("""{"fields":{"updatedAt":{"timestampValue":"2026-11-27T19:50:00.000Z"}}}""", deleteBody)
    }

    @Test
    fun `polling select projection excludes imageBase64 and audioBase64`() {
        val selectJson = ChatSyncHelper.buildSelectProjectionJson()
        assertTrue(selectJson.contains(""""fieldPath":"roomId""""))
        assertTrue(selectJson.contains(""""fieldPath":"sender""""))
        assertTrue(selectJson.contains(""""fieldPath":"text""""))
        assertTrue(selectJson.contains(""""fieldPath":"mentions""""))
        assertTrue(selectJson.contains(""""fieldPath":"replyToId""""))
        assertTrue(selectJson.contains(""""fieldPath":"replyToSender""""))
        assertTrue(selectJson.contains(""""fieldPath":"replyToPreview""""))
        assertTrue(selectJson.contains(""""fieldPath":"reactions""""))
        assertTrue(selectJson.contains(""""fieldPath":"hasImage""""))
        assertTrue(selectJson.contains(""""fieldPath":"hasAudio""""))
        assertTrue(selectJson.contains(""""fieldPath":"audioDurationSec""""))
        assertTrue(selectJson.contains(""""fieldPath":"createdAt""""))
        assertTrue(selectJson.contains(""""fieldPath":"updatedAt""""))
        assertFalse(selectJson.contains(""""fieldPath":"imageBase64""""))
        assertFalse(selectJson.contains(""""fieldPath":"audioBase64""""))
    }

    @Test
    fun `buildPollingMessagesQueryJson constructs structuredQuery with updatedAt filter and limit 20`() {
        val jsonStr = ChatSyncHelper.buildIncrementalQueryJson(
            roomId = "group",
            cursorIso = "2026-11-27T11:00:00Z",
            limit = 20
        )
        assertTrue(jsonStr.contains(""""limit":20"""))
        assertTrue(jsonStr.contains(""""op":"AND""""))
        assertTrue(jsonStr.contains(""""fieldPath":"roomId""""))
        assertTrue(jsonStr.contains(""""stringValue":"group""""))
        assertTrue(jsonStr.contains(""""fieldPath":"updatedAt""""))
        assertTrue(jsonStr.contains(""""op":"GREATER_THAN""""))
        assertTrue(jsonStr.contains(""""timestampValue":"2026-11-27T11:00:00Z""""))
        assertTrue(jsonStr.contains(""""direction":"ASCENDING""""))
    }

    @Test
    fun `filterUpdatedMessages filters out older or equal messages and orders ascending by updatedAtMillis`() {
        val m1 = ChatMessage(
            id = "1",
            roomId = "group",
            sender = "ahmed",
            text = "one",
            createdAtIso = "2026-11-27T10:00:00Z",
            createdAtMillis = 1000L,
            updatedAtIso = "2026-11-27T10:00:00Z",
            updatedAtMillis = 1000L
        )
        val m2 = ChatMessage(
            id = "2",
            roomId = "group",
            sender = "shawkat",
            text = "two",
            createdAtIso = "2026-11-27T10:01:00Z",
            createdAtMillis = 2000L,
            updatedAtIso = "2026-11-27T10:01:00Z",
            updatedAtMillis = 2000L
        )
        val m3 = ChatMessage(
            id = "3",
            roomId = "group",
            sender = "abol3zm",
            text = "three",
            createdAtIso = "2026-11-27T10:02:00Z",
            createdAtMillis = 3000L,
            updatedAtIso = "2026-11-27T10:02:00Z",
            updatedAtMillis = 3000L
        )

        val filtered = FirebaseRestClient.filterUpdatedMessages(listOf(m3, m1, m2), lastSeenUpdatedAtMillis = 1500L)
        assertEquals(2, filtered.size)
        assertEquals("2", filtered[0].id)
        assertEquals("3", filtered[1].id)

        val none = FirebaseRestClient.filterUpdatedMessages(listOf(m1, m2), lastSeenUpdatedAtMillis = 2000L)
        assertTrue(none.isEmpty())
    }

    @Test
    fun `reactions mapValue parser supports absent empty and populated REST fields`() {
        assertTrue(FirebaseRestClient.parseReactionsMapFieldJson(null).isEmpty())
        assertTrue(FirebaseRestClient.parseReactionsMapFieldJson("""{"mapValue":{}}""").isEmpty())

        val fieldJson = """
            {
              "mapValue": {
                "fields": {
                  "ahmed": { "stringValue": "like" },
                  "assistant": { "stringValue": "yellow_heart" },
                  "shawkat": { "stringValue": "laugh" }
                }
              }
            }
        """.trimIndent()

        assertEquals(
            mapOf(
                "ahmed" to "like",
                "assistant" to "yellow_heart",
                "shawkat" to "laugh"
            ),
            FirebaseRestClient.parseReactionsMapFieldJson(fieldJson)
        )
    }
}
