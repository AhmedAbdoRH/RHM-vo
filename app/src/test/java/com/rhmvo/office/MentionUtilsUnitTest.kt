package com.rhmvo.office

import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.util.MentionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MentionUtilsUnitTest {

    @Test
    fun `mention display names default to Ahmed Abol3zm Bo7sen Ai and use profile names when set`() {
        assertEquals("Ahmed", OfficeDirectory.mentionDisplayName("ahmed"))
        assertEquals("Abol3zm", OfficeDirectory.mentionDisplayName("abol3zm"))
        assertEquals("Bo7sen Ai", OfficeDirectory.mentionDisplayName("assistant"))
        assertEquals("shawkat", OfficeDirectory.mentionDisplayName("shawkat"))

        val profiles = mapOf(
            "ahmed" to UserProfile("ahmed", "أحمد عبده"),
            "abol3zm" to UserProfile("abol3zm", "أبو العزم"),
            "assistant" to UserProfile("assistant", "CustomNameIgnored")
        )
        assertEquals("أحمد عبده", OfficeDirectory.mentionDisplayName("ahmed", profiles))
        assertEquals("أبو العزم", OfficeDirectory.mentionDisplayName("abol3zm", profiles))
        assertEquals("Bo7sen Ai", OfficeDirectory.mentionDisplayName("assistant", profiles))
    }

    @Test
    fun `suggestion filtering matches all on empty query and narrows by typed characters`() {
        val all = MentionParser.filterSuggestions("")
        assertEquals(listOf("Ahmed", "Abol3zm", "Bo7sen Ai"), all.map { it.displayName })

        val boMatches = MentionParser.filterSuggestions("bo")
        assertEquals(listOf("abol3zm", "assistant"), boMatches.map { it.username })

        val bo7Match = MentionParser.filterSuggestions("bo7")
        assertEquals(listOf("assistant"), bo7Match.map { it.username })

        assertTrue(MentionParser.filterSuggestions("SHAW").isEmpty())

        val customProfiles = mapOf("ahmed" to UserProfile("ahmed", "م. أحمد"))
        val arabicMatch = MentionParser.filterSuggestions("م. أح", customProfiles)
        assertEquals(listOf("ahmed"), arabicMatch.map { it.username })
    }

    @Test
    fun `active mention query detects @ token after start or whitespace and ignores email addresses`() {
        val q1 = MentionParser.extractActiveMentionQuery("@bo7", 4)
        assertEquals(0, q1?.atIndex)
        assertEquals("bo7", q1?.query)

        val q2 = MentionParser.extractActiveMentionQuery("مرحبا @Ahm", 10)
        assertEquals(6, q2?.atIndex)
        assertEquals("Ahm", q2?.query)

        assertNull(MentionParser.extractActiveMentionQuery("user@example.com", 16))
        assertNull(MentionParser.extractActiveMentionQuery("@ \nah", 5))
    }

    @Test
    fun `selecting suggestion inserts @Name followed by space and updates cursor`() {
        val candidate = MentionParser.filterSuggestions("bo7").single()
        val (updated, cursor) = MentionParser.applyMentionSelection(
            text = "مرحبا @bo7 كيف الحال",
            cursorIndex = 10,
            candidate = candidate
        )
        assertEquals("مرحبا @Bo7sen Ai  كيف الحال", updated)
        assertEquals("مرحبا @Bo7sen Ai ".length, cursor)
    }

    @Test
    fun `mention parsing extracts canonical usernames and exact highlight spans`() {
        val profiles = mapOf(
            "ahmed" to UserProfile("ahmed", "أحمد عبده")
        )
        val text = "أهلاً @Bo7sen Ai و @أحمد عبده، راجع @Abol3zm!"
        val spans = MentionParser.findMentionSpans(text, profiles)
        assertEquals(3, spans.size)
        assertEquals("@Bo7sen Ai", text.substring(spans[0].start, spans[0].end))
        assertEquals("@أحمد عبده", text.substring(spans[1].start, spans[1].end))
        assertEquals("@Abol3zm", text.substring(spans[2].start, spans[2].end))

        val usernames = MentionParser.extractMentionedUsernames(text, profiles)
        assertEquals(listOf("assistant", "ahmed", "abol3zm"), usernames)

        assertTrue(MentionParser.extractMentionedUsernames("رسالة عادية بدون إشارة").isEmpty())
    }

    @Test
    fun `isUserMentioned checks mentions field accurately`() {
        val msg = ChatMessage(
            id = "m1",
            roomId = "group",
            sender = "ahmed",
            text = "مرحبا @Bo7sen Ai",
            mentions = listOf("assistant"),
            createdAtIso = "2026-11-27T11:00:00Z",
            createdAtMillis = 1_000L
        )
        assertTrue(MentionParser.isUserMentioned(msg, "assistant"))
        assertFalse(MentionParser.isUserMentioned(msg, "abol3zm"))
    }

    @Test
    fun `mentions field serializer omits empty lists and formats Firestore REST arrayValue`() {
        assertNull(FirebaseRestClient.formatMentionsArrayValueJson(emptyList()))
        assertNull(FirebaseRestClient.formatMentionsArrayValueJson(listOf("  ")))

        val json = FirebaseRestClient.formatMentionsArrayValueJson(
            listOf("assistant", "abol3zm", "assistant")
        )
        assertEquals(
            """{"arrayValue":{"values":[{"stringValue":"assistant"},{"stringValue":"abol3zm"}]}}""",
            json
        )
    }

    @Test
    fun `mentions field parser handles optional absent empty and populated Firestore REST arrayValue`() {
        assertTrue(FirebaseRestClient.parseMentionsArrayValueJson(null).isEmpty())
        assertTrue(FirebaseRestClient.parseMentionsArrayValueJson("""{"arrayValue":{}}""").isEmpty())

        val fieldJson = """
            {
              "arrayValue": {
                "values": [
                  { "stringValue": "assistant" },
                  { "stringValue": "abol3zm" }
                ]
              }
            }
        """.trimIndent()

        assertEquals(
            listOf("assistant", "abol3zm"),
            FirebaseRestClient.parseMentionsArrayValueJson(fieldJson)
        )
    }
}
