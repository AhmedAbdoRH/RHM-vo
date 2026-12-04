package com.rhmvo.office

import androidx.test.core.app.ApplicationProvider
import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.data.SessionStore
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ChatMessageMode
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatModeUnitTest {

    @Test
    fun `default chat mode is ai on model and when missing or invalid`() {
        val defaultMessage = ChatMessage(
            id = "m1",
            roomId = "group",
            sender = "ahmed",
            text = "hello",
            createdAtIso = "2026-12-01T10:00:00Z",
            createdAtMillis = 1_000L
        )
        assertEquals(ChatMessageMode.AI, defaultMessage.mode)
        assertEquals("ai", ChatMessageMode.normalize(null))
        assertEquals("ai", ChatMessageMode.normalize(""))
        assertEquals("ai", ChatMessageMode.normalize("unknown"))
        assertEquals("direct", ChatMessageMode.normalize("DIRECT"))
        assertEquals("direct", ChatMessageMode.toggled("ai"))
        assertEquals("ai", ChatMessageMode.toggled("direct"))
    }

    @Test
    fun `session store saves chat mode per user with ai default and survives logout`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = SessionStore(context)

        assertEquals("ai", store.getChatMode("ahmed"))
        assertEquals("ai", store.getChatMode("abol3zm"))

        store.setChatMode("ahmed", "direct")
        assertEquals("direct", store.getChatMode("ahmed"))
        assertEquals("ai", store.getChatMode("abol3zm"))

        store.clear()
        assertEquals("direct", store.getChatMode("ahmed"))
        assertEquals("ai", store.getChatMode("abol3zm"))
    }

    @Test
    fun `written firestore message documents include mode field for text, image, and voice`() {
        val textCommit = FirebaseRestClient.buildCommitMessageJson(
            docId = "doc_text",
            roomId = "group",
            sender = "ahmed",
            text = "Direct message",
            mode = ChatMessageMode.DIRECT
        )
        assertTrue(textCommit.contains(""""mode":{"stringValue":"direct"}"""))

        val imageCommit = FirebaseRestClient.buildCommitMessageJson(
            docId = "doc_img",
            roomId = "group",
            sender = "ahmed",
            text = "",
            imageBase64 = "abc123image",
            mode = ChatMessageMode.DIRECT
        )
        assertTrue(imageCommit.contains(""""mode":{"stringValue":"direct"}"""))
        assertTrue(imageCommit.contains(""""hasImage":{"booleanValue":true}"""))

        val voiceCommit = FirebaseRestClient.buildCommitMessageJson(
            docId = "doc_voice",
            roomId = "group",
            sender = "abol3zm",
            text = "",
            audioBase64 = "aud123",
            audioDurationSec = 12,
            mode = ChatMessageMode.AI
        )
        assertTrue(voiceCommit.contains(""""mode":{"stringValue":"ai"}"""))
        assertTrue(voiceCommit.contains(""""hasAudio":{"booleanValue":true}"""))

        val defaultCommit = FirebaseRestClient.buildCommitMessageJson(
            docId = "doc_default",
            roomId = "group",
            sender = "ahmed",
            text = "Default mode"
        )
        assertTrue(defaultCommit.contains(""""mode":{"stringValue":"ai"}"""))
    }

    @Test
    fun `parseSingleMessageDoc parses mode field and defaults missing mode to ai`() {
        val legacyDoc = JSONObject(
            """
            {
              "name": "projects/p/databases/(default)/documents/messages/old1",
              "fields": {
                "roomId": { "stringValue": "group" },
                "sender": { "stringValue": "ahmed" },
                "text": { "stringValue": "Legacy message" },
                "createdAt": { "timestampValue": "2026-11-28T00:00:00Z" }
              }
            }
            """.trimIndent()
        )
        val parsedLegacy = FirebaseRestClient.parseSingleMessageDoc(legacyDoc)
        assertNotNull(parsedLegacy)
        assertEquals("ai", parsedLegacy?.mode)

        val directDoc = JSONObject(
            """
            {
              "name": "projects/p/databases/(default)/documents/messages/dir1",
              "fields": {
                "roomId": { "stringValue": "group" },
                "sender": { "stringValue": "abol3zm" },
                "text": { "stringValue": "Direct only" },
                "mode": { "stringValue": "direct" },
                "createdAt": { "timestampValue": "2026-12-01T00:00:00Z" }
              }
            }
            """.trimIndent()
        )
        val parsedDirect = FirebaseRestClient.parseSingleMessageDoc(directDoc)
        assertNotNull(parsedDirect)
        assertEquals("direct", parsedDirect?.mode)
    }
}
