package com.rhmvo.office.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import com.rhmvo.office.model.UserProfile

data class UrlSpan(
    val start: Int,
    val end: Int,
    val url: String
)

sealed interface ChatTextSegment {
    val start: Int
    val end: Int

    data class Plain(
        override val start: Int,
        override val end: Int,
        val text: String
    ) : ChatTextSegment

    data class Link(
        override val start: Int,
        override val end: Int,
        val text: String,
        val url: String
    ) : ChatTextSegment
}

private sealed interface BubbleAnnotationSpan {
    val start: Int
    val end: Int

    data class Mention(
        override val start: Int,
        override val end: Int
    ) : BubbleAnnotationSpan

    data class Url(
        override val start: Int,
        override val end: Int,
        val url: String
    ) : BubbleAnnotationSpan
}

object ChatLinkParser {
    private val URL_CANDIDATE_REGEX = Regex(
        """(?<![A-Za-z0-9_])https?://[^\s<>"'\u0000-\u001F\u200E\u200F\u202A-\u202E\u2066-\u2069]+""",
        RegexOption.IGNORE_CASE
    )

    private val ALWAYS_STRIP_TRAILING = setOf(
        ',', '.', ';', ':', '!', '?', '،', '؛', '؟', '»', '”', '’', '…'
    )

    fun findUrlSpans(text: String): List<UrlSpan> {
        if (text.isEmpty() || !text.contains("://")) return emptyList()

        val spans = mutableListOf<UrlSpan>()
        for (match in URL_CANDIDATE_REGEX.findAll(text)) {
            val start = match.range.first
            var end = match.range.last + 1

            while (end > start) {
                val candidate = text.substring(start, end)
                val lastChar = candidate.last()
                val shouldStrip = when (lastChar) {
                    in ALWAYS_STRIP_TRAILING -> true
                    ')' -> candidate.count { it == ')' } > candidate.count { it == '(' }
                    ']' -> candidate.count { it == ']' } > candidate.count { it == '[' }
                    '}' -> candidate.count { it == '}' } > candidate.count { it == '{' }
                    else -> false
                }
                if (shouldStrip) {
                    end--
                } else {
                    break
                }
            }

            if (end <= start) continue
            val rawUrl = text.substring(start, end)
            if (!hasValidHost(rawUrl)) continue

            spans.add(
                UrlSpan(
                    start = start,
                    end = end,
                    url = normalizeHttpScheme(rawUrl)
                )
            )
        }
        return spans
    }

    fun extractUrls(text: String): List<String> =
        findUrlSpans(text).map { it.url }

    fun parseSegments(text: String): List<ChatTextSegment> {
        if (text.isEmpty()) return emptyList()
        val urlSpans = findUrlSpans(text)
        if (urlSpans.isEmpty()) {
            return listOf(ChatTextSegment.Plain(start = 0, end = text.length, text = text))
        }

        val segments = ArrayList<ChatTextSegment>(urlSpans.size * 2 + 1)
        var cursor = 0
        for (span in urlSpans) {
            if (span.start > cursor) {
                segments.add(
                    ChatTextSegment.Plain(
                        start = cursor,
                        end = span.start,
                        text = text.substring(cursor, span.start)
                    )
                )
            }
            segments.add(
                ChatTextSegment.Link(
                    start = span.start,
                    end = span.end,
                    text = text.substring(span.start, span.end),
                    url = span.url
                )
            )
            cursor = span.end
        }
        if (cursor < text.length) {
            segments.add(
                ChatTextSegment.Plain(
                    start = cursor,
                    end = text.length,
                    text = text.substring(cursor)
                )
            )
        }
        return segments
    }

    fun buildMessageAnnotatedString(
        text: String,
        profiles: Map<String, UserProfile>,
        mentionAccentColor: Color,
        linkStyles: TextLinkStyles,
        linkInteractionListener: LinkInteractionListener
    ): AnnotatedString? {
        val urlSpans = findUrlSpans(text)
        val mentionSpans = MentionParser.findMentionSpans(text, profiles)
        if (urlSpans.isEmpty() && mentionSpans.isEmpty()) {
            return null
        }

        val nonOverlappingMentions = if (urlSpans.isEmpty()) {
            mentionSpans
        } else {
            mentionSpans.filter { mention ->
                urlSpans.none { url -> mention.start < url.end && mention.end > url.start }
            }
        }

        val combined = ArrayList<BubbleAnnotationSpan>(urlSpans.size + nonOverlappingMentions.size).apply {
            urlSpans.forEach { add(BubbleAnnotationSpan.Url(it.start, it.end, it.url)) }
            nonOverlappingMentions.forEach { add(BubbleAnnotationSpan.Mention(it.start, it.end)) }
            sortBy { it.start }
        }

        return buildAnnotatedString {
            var cursor = 0
            for (span in combined) {
                if (span.start > cursor) {
                    append(text.substring(cursor, span.start))
                }
                when (span) {
                    is BubbleAnnotationSpan.Mention -> {
                        withStyle(
                            SpanStyle(
                                color = mentionAccentColor,
                                fontWeight = FontWeight.Bold
                            )
                        ) {
                            append(text.substring(span.start, span.end))
                        }
                    }

                    is BubbleAnnotationSpan.Url -> {
                        withLink(
                            LinkAnnotation.Url(
                                url = span.url,
                                styles = linkStyles,
                                linkInteractionListener = linkInteractionListener
                            )
                        ) {
                            append(text.substring(span.start, span.end))
                        }
                    }
                }
                cursor = span.end
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
        }
    }

    private fun hasValidHost(candidate: String): Boolean {
        val schemeEnd = candidate.indexOf("://")
        if (schemeEnd < 0) return false
        val afterScheme = candidate.substring(schemeEnd + 3)
        if (afterScheme.isEmpty()) return false
        val authority = afterScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        if (authority.isBlank()) return false
        val host = authority.substringAfterLast('@').substringBefore(':')
        return host.trim('.').isNotEmpty() && host.any { it.isLetterOrDigit() }
    }

    private fun normalizeHttpScheme(rawUrl: String): String {
        return when {
            rawUrl.startsWith("https://", ignoreCase = true) -> "https://" + rawUrl.substring(8)
            rawUrl.startsWith("http://", ignoreCase = true) -> "http://" + rawUrl.substring(7)
            else -> rawUrl
        }
    }
}
