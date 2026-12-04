package com.rhmvo.office

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.style.TextDecoration
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.util.ChatLinkParser
import com.rhmvo.office.util.ChatTextSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkUtilsUnitTest {

    @Test
    fun `extracts single url from plain english text and preserves surrounding segments`() {
        val message = "Check https://example.com/docs?page=2 for details"
        val spans = ChatLinkParser.findUrlSpans(message)

        assertEquals(1, spans.size)
        assertEquals("https://example.com/docs?page=2", spans[0].url)
        assertEquals("https://example.com/docs?page=2", message.substring(spans[0].start, spans[0].end))

        val segments = ChatLinkParser.parseSegments(message)
        assertEquals(
            listOf(
                ChatTextSegment.Plain(start = 0, end = 6, text = "Check "),
                ChatTextSegment.Link(
                    start = 6,
                    end = 37,
                    text = "https://example.com/docs?page=2",
                    url = "https://example.com/docs?page=2"
                ),
                ChatTextSegment.Plain(start = 37, end = 49, text = " for details")
            ),
            segments
        )
    }

    @Test
    fun `extracts url surrounded by arabic text without altering rest of text`() {
        val message = "راجع الرابط https://rhmvo.com/tasks?tab=1 الآن من فضلك"
        val spans = ChatLinkParser.findUrlSpans(message)

        assertEquals(1, spans.size)
        assertEquals("https://rhmvo.com/tasks?tab=1", spans[0].url)

        val segments = ChatLinkParser.parseSegments(message)
        assertEquals(3, segments.size)
        assertEquals("راجع الرابط ", (segments[0] as ChatTextSegment.Plain).text)
        assertEquals("https://rhmvo.com/tasks?tab=1", (segments[1] as ChatTextSegment.Link).url)
        assertEquals(" الآن من فضلك", (segments[2] as ChatTextSegment.Plain).text)
        assertEquals(message, segments.joinToString("") {
            when (it) {
                is ChatTextSegment.Plain -> it.text
                is ChatTextSegment.Link -> it.text
            }
        })
    }

    @Test
    fun `returns no url spans when message has no http or https url`() {
        val plainArabic = "رسالة عادية بدون روابط، فقط نص عربي"
        assertTrue(ChatLinkParser.findUrlSpans(plainArabic).isEmpty())

        val segments = ChatLinkParser.parseSegments(plainArabic)
        assertEquals(1, segments.size)
        assertEquals(ChatTextSegment.Plain(0, plainArabic.length, plainArabic), segments.single())

        assertTrue(ChatLinkParser.findUrlSpans("example.com ftp://files.example.com").isEmpty())
        assertTrue(ChatLinkParser.findUrlSpans("https://").isEmpty())
    }

    @Test
    fun `strips trailing comma period closing bracket and arabic comma from urls`() {
        val commaMsg = "Link http://example.com/a, next"
        assertEquals(listOf("http://example.com/a"), ChatLinkParser.extractUrls(commaMsg))

        val periodMsg = "Visit https://example.com/report."
        assertEquals(listOf("https://example.com/report"), ChatLinkParser.extractUrls(periodMsg))

        val bracketMsg = "شوف (https://example.com/page) وبعدين [https://test.org/x]"
        assertEquals(
            listOf("https://example.com/page", "https://test.org/x"),
            ChatLinkParser.extractUrls(bracketMsg)
        )

        val arabicCommaMsg = "افتح https://example.com/sheet، وبعدين كمل"
        val arabicSpans = ChatLinkParser.findUrlSpans(arabicCommaMsg)
        assertEquals(1, arabicSpans.size)
        assertEquals("https://example.com/sheet", arabicSpans[0].url)
        assertEquals("، وبعدين كمل", arabicCommaMsg.substring(arabicSpans[0].end))

        val balancedParensMsg = "https://en.wikipedia.org/wiki/Kotlin_(programming_language)"
        assertEquals(
            listOf("https://en.wikipedia.org/wiki/Kotlin_(programming_language)"),
            ChatLinkParser.extractUrls(balancedParensMsg)
        )
    }

    @Test
    fun `builds single AnnotatedString combining LinkAnnotation Url and mentions while keeping full text`() {
        val linkStyles = TextLinkStyles(
            style = SpanStyle(color = Color.Blue, textDecoration = TextDecoration.Underline)
        )
        val profiles = mapOf("ahmed" to UserProfile("ahmed", "أحمد عبده"))

        assertNull(
            ChatLinkParser.buildMessageAnnotatedString(
                text = "نص عادي بدون روابط أو إشارات",
                profiles = profiles,
                mentionAccentColor = Color.Green,
                linkStyles = linkStyles,
                linkInteractionListener = {}
            )
        )

        val message = "@أحمد عبده شوف https://example.com/@ahmed/info، لو سمحت"
        val annotated = ChatLinkParser.buildMessageAnnotatedString(
            text = message,
            profiles = profiles,
            mentionAccentColor = Color.Green,
            linkStyles = linkStyles,
            linkInteractionListener = {}
        )

        assertNotNull(annotated)
        assertEquals(message, annotated!!.text)
        val linkAnnotations = annotated.getLinkAnnotations(0, annotated.length)
        assertEquals(1, linkAnnotations.size)
        assertEquals(
            "https://example.com/@ahmed/info",
            (linkAnnotations[0].item as LinkAnnotation.Url).url
        )
    }
}
