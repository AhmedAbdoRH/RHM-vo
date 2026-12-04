package com.rhmvo.office

import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.util.ChatSyncHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatCursorSyncUnitTest {

    @Test
    fun `findGreatestUpdatedAt returns highest updatedAtIso from message batch`() {
        val messages = listOf(
            ChatMessage(
                id = "1",
                roomId = "group",
                sender = "ahmed",
                text = "first",
                createdAtIso = "2026-11-28T00:00:00Z",
                createdAtMillis = 1000L,
                updatedAtIso = "2026-11-28T00:00:00Z",
                updatedAtMillis = 1000L
            ),
            ChatMessage(
                id = "2",
                roomId = "group",
                sender = "shawkat",
                text = "second",
                createdAtIso = "2026-11-28T00:01:00Z",
                createdAtMillis = 2000L,
                updatedAtIso = "2026-11-28T00:05:00Z",
                updatedAtMillis = 5000L
            ),
            ChatMessage(
                id = "3",
                roomId = "group",
                sender = "abol3zm",
                text = "third",
                createdAtIso = "2026-11-28T00:02:00Z",
                createdAtMillis = 3000L,
                updatedAtIso = "2026-11-28T00:02:00Z",
                updatedAtMillis = 3000L
            )
        )

        val greatest = ChatSyncHelper.findGreatestUpdatedAt(messages)
        assertEquals("2026-11-28T00:05:00Z", greatest)
    }

    @Test
    fun `findGreatestUpdatedAt falls back to createdAtIso when updatedAtIso is blank`() {
        val messages = listOf(
            ChatMessage(
                id = "old1",
                roomId = "group",
                sender = "ahmed",
                text = "legacy",
                createdAtIso = "2026-11-28T00:03:00Z",
                createdAtMillis = 3000L,
                updatedAtIso = "",
                updatedAtMillis = 0L
            )
        )

        val greatest = ChatSyncHelper.findGreatestUpdatedAt(messages)
        assertEquals("2026-11-28T00:03:00Z", greatest)
    }

    @Test
    fun `findGreatestUpdatedAt on empty list returns null`() {
        assertNull(ChatSyncHelper.findGreatestUpdatedAt(emptyList()))
    }

    @Test
    fun `mergeMessages deduplicates by id and updates reactions and text while preserving in-memory media`() {
        val existing = listOf(
            ChatMessage(
                id = "msg1",
                roomId = "group",
                sender = "ahmed",
                text = "original text",
                reactions = mapOf("ahmed" to "like"),
                hasImage = true,
                imageBase64 = "base64_cached_image_data",
                createdAtIso = "2026-11-28T00:00:00Z",
                createdAtMillis = 1000L
            ),
            ChatMessage(
                id = "msg2",
                roomId = "group",
                sender = "abol3zm",
                text = "voice note",
                hasAudio = true,
                audioBase64 = "base64_cached_audio_data",
                audioDurationSec = 14,
                createdAtIso = "2026-11-28T00:01:00Z",
                createdAtMillis = 2000L
            )
        )

        // Polled incoming batch with select projection (no imageBase64 or audioBase64), but updated reactions
        val incoming = listOf(
            ChatMessage(
                id = "msg1",
                roomId = "group",
                sender = "ahmed",
                text = "original text",
                reactions = mapOf("ahmed" to "like", "shawkat" to "yellow_heart"),
                hasImage = true,
                imageBase64 = null, // projected out in poll
                createdAtIso = "2026-11-28T00:00:00Z",
                createdAtMillis = 1000L,
                updatedAtIso = "2026-11-28T00:04:00Z",
                updatedAtMillis = 4000L
            ),
            ChatMessage(
                id = "msg3",
                roomId = "group",
                sender = "assistant",
                text = "new message in room",
                createdAtIso = "2026-11-28T00:03:00Z",
                createdAtMillis = 3000L,
                updatedAtIso = "2026-11-28T00:03:00Z",
                updatedAtMillis = 3000L
            )
        )

        val merged = ChatSyncHelper.mergeMessages(existing, incoming)

        assertEquals(3, merged.size)
        // Deduplicated: msg1 appears only once
        val msg1 = merged.first { it.id == "msg1" }
        assertEquals(mapOf("ahmed" to "like", "shawkat" to "yellow_heart"), msg1.reactions)
        // In-memory media preserved even though incoming had null imageBase64
        assertEquals("base64_cached_image_data", msg1.imageBase64)
        assertTrue(msg1.hasImage)

        // Existing msg2 untouched
        val msg2 = merged.first { it.id == "msg2" }
        assertEquals("base64_cached_audio_data", msg2.audioBase64)
        assertEquals(14, msg2.audioDurationSec)

        // New msg3 appended
        val msg3 = merged.first { it.id == "msg3" }
        assertEquals("new message in room", msg3.text)

        // Chronological order by createdAtMillis
        assertEquals(listOf("msg1", "msg2", "msg3"), merged.map { it.id })
    }

    @Test
    fun `buildBootstrapQueryJson includes roomId filter, orderBy updatedAt desc, and limit 20`() {
        val queryJson = ChatSyncHelper.buildBootstrapQueryJson("group", "updatedAt", 20)
        assertTrue(queryJson.contains(""""collectionId":"messages""""))
        assertTrue(queryJson.contains(""""fieldPath":"roomId""""))
        assertTrue(queryJson.contains(""""stringValue":"group""""))
        assertTrue(queryJson.contains(""""fieldPath":"updatedAt""""))
        assertTrue(queryJson.contains(""""direction":"DESCENDING""""))
        assertTrue(queryJson.contains(""""limit":20"""))
    }

    @Test
    fun `buildIncrementalQueryJson includes select projection, roomId and updatedAt greater than cursor, and limit 20`() {
        val cursorIso = "2026-11-28T00:10:00.000Z"
        val queryJson = ChatSyncHelper.buildIncrementalQueryJson("group", cursorIso, 20)

        // Limit
        assertTrue(queryJson.contains(""""limit":20"""))
        // Order by updatedAt ASCENDING
        assertTrue(queryJson.contains(""""fieldPath":"updatedAt""""))
        assertTrue(queryJson.contains(""""direction":"ASCENDING""""))
        // Filter GREATER_THAN cursor
        assertTrue(queryJson.contains(""""op":"GREATER_THAN""""))
        assertTrue(queryJson.contains(""""timestampValue":"$cursorIso""""))
        // RoomId equality filter
        assertTrue(queryJson.contains(""""op":"EQUAL""""))
        assertTrue(queryJson.contains(""""stringValue":"group""""))

        // Select projection contains required fields
        for (field in ChatSyncHelper.PROJECTION_FIELDS) {
            assertTrue("Expected field $field in select projection", queryJson.contains(""""fieldPath":"$field""""))
        }

        // Never requests heavy media base64
        assertFalse(queryJson.contains(""""fieldPath":"imageBase64""""))
        assertFalse(queryJson.contains(""""fieldPath":"audioBase64""""))
    }

    @Test
    fun `buildCommitMessageJson writes hasImage and hasAudio booleans and updatedAt timestamp`() {
        val docId = "msgTest123"
        val imageCommitJson = FirebaseRestClient.buildCommitMessageJson(
            docId = docId,
            roomId = "group",
            sender = "ahmed",
            text = "Check this",
            imageBase64 = "abc123image"
        )
        assertTrue(imageCommitJson.contains(""""hasImage":{"booleanValue":true}"""))
        assertTrue(imageCommitJson.contains(""""hasAudio":{"booleanValue":false}"""))
        assertTrue(imageCommitJson.contains(""""fieldPath":"updatedAt""""))
        assertTrue(imageCommitJson.contains(""""setToServerValue":"REQUEST_TIME""""))

        val audioCommitJson = FirebaseRestClient.buildCommitMessageJson(
            docId = docId,
            roomId = "group",
            sender = "abol3zm",
            text = "",
            audioBase64 = "aud123data",
            audioDurationSec = 30
        )
        assertTrue(audioCommitJson.contains(""""hasImage":{"booleanValue":false}"""))
        assertTrue(audioCommitJson.contains(""""hasAudio":{"booleanValue":true}"""))
        assertTrue(audioCommitJson.contains(""""audioDurationSec":{"integerValue":"30"}"""))
    }

    @Test
    fun `reaction PATCH includes updatedAt in updateMask and body`() {
        val patchUrl = FirebaseRestClient.buildReactionPatchUrl("docXYZ", "ahmed")
        assertTrue(patchUrl.contains("updateMask.fieldPaths=reactions.ahmed"))
        assertTrue(patchUrl.contains("updateMask.fieldPaths=updatedAt"))

        val testTime = "2026-11-28T00:15:00.000Z"
        val addBody = FirebaseRestClient.buildReactionPatchBodyJson("ahmed", "like", testTime)
        assertTrue(addBody.contains(""""ahmed":{"stringValue":"like"}"""))
        assertTrue(addBody.contains(""""updatedAt":{"timestampValue":"$testTime"}"""))

        val removeBody = FirebaseRestClient.buildReactionPatchBodyJson("ahmed", null, testTime)
        assertTrue(removeBody.contains(""""updatedAt":{"timestampValue":"$testTime"}"""))
        assertFalse(removeBody.contains(""""like""""))
    }

    @Test
    fun `projection fields list matches the required chat sync fields`() {
        val expected = listOf(
            "roomId",
            "sender",
            "text",
            "mentions",
            "replyToId",
            "replyToSender",
            "replyToPreview",
            "reactions",
            "hasImage",
            "hasAudio",
            "audioDurationSec",
            "createdAt",
            "updatedAt",
            "mode"
        )
        assertEquals(expected, ChatSyncHelper.PROJECTION_FIELDS)
    }

    @Test
    fun `backlog drain constants specify limit 20 and max 5 rounds`() {
        assertEquals(20, ChatSyncHelper.BATCH_LIMIT)
        assertEquals(5, ChatSyncHelper.MAX_DRAIN_ROUNDS)
    }
}
