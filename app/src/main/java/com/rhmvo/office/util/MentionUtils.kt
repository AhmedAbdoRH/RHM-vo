package com.rhmvo.office.util

import androidx.compose.ui.graphics.Color
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.UserProfile

data class MentionCandidate(
    val username: String,
    val displayName: String,
    val photoBase64: String?,
    val badgeColor: Color
)

data class ActiveMentionQuery(
    val atIndex: Int,
    val query: String
)

data class MentionSpan(
    val start: Int,
    val end: Int,
    val username: String
)

object MentionParser {
    private val BOUNDARY_BEFORE_CHARS = setOf('(', '[', '{', '"', '\'', '«', '،', ',', '.', ':', ';', '!', '?', '؟')
    private val BOUNDARY_AFTER_CHARS = setOf(')', ']', '}', '"', '\'', '»', '،', ',', '.', ':', ';', '!', '?', '؟')

    fun buildCandidates(profiles: Map<String, UserProfile> = emptyMap()): List<MentionCandidate> {
        return OfficeDirectory.members.map { member ->
            MentionCandidate(
                username = member.username,
                displayName = OfficeDirectory.mentionDisplayName(member.username, profiles),
                photoBase64 = profiles[member.username]?.photoBase64?.takeIf { it.isNotBlank() },
                badgeColor = member.badgeColor
            )
        }
    }

    fun filterSuggestions(
        query: String,
        profiles: Map<String, UserProfile> = emptyMap()
    ): List<MentionCandidate> {
        val candidates = buildCandidates(profiles)
        if (query.isEmpty()) return candidates
        return candidates.filter { candidate ->
            candidate.displayName.contains(query, ignoreCase = true) ||
                candidate.username.contains(query, ignoreCase = true)
        }
    }

    fun extractActiveMentionQuery(text: String, cursorIndex: Int): ActiveMentionQuery? {
        if (text.isEmpty()) return null
        val safeCursor = cursorIndex.coerceIn(0, text.length)
        for (i in (safeCursor - 1) downTo 0) {
            val ch = text[i]
            if (ch == '\n' || ch == '\r') {
                return null
            }
            if (ch == '@') {
                val validBoundary = i == 0 ||
                    text[i - 1].isWhitespace() ||
                    text[i - 1] in BOUNDARY_BEFORE_CHARS
                if (!validBoundary) return null

                val query = text.substring(i + 1, safeCursor)
                if (query.firstOrNull()?.isWhitespace() == true) {
                    return null
                }
                return ActiveMentionQuery(atIndex = i, query = query)
            }
        }
        return null
    }

    fun applyMentionSelection(
        text: String,
        cursorIndex: Int,
        candidate: MentionCandidate
    ): Pair<String, Int> {
        val safeCursor = cursorIndex.coerceIn(0, text.length)
        val insertion = "@${candidate.displayName} "
        val active = extractActiveMentionQuery(text, safeCursor)
        return if (active != null) {
            val prefix = text.substring(0, active.atIndex)
            val suffix = text.substring(safeCursor)
            val newText = prefix + insertion + suffix
            newText to (active.atIndex + insertion.length)
        } else {
            val prefix = text.substring(0, safeCursor)
            val suffix = text.substring(safeCursor)
            val newText = prefix + insertion + suffix
            newText to (safeCursor + insertion.length)
        }
    }

    fun findMentionSpans(
        text: String,
        profiles: Map<String, UserProfile> = emptyMap()
    ): List<MentionSpan> {
        if (!text.contains('@')) return emptyList()
        val aliases = buildAliasLookup(profiles)
        if (aliases.isEmpty()) return emptyList()

        val spans = mutableListOf<MentionSpan>()
        var index = 0
        while (index < text.length) {
            if (text[index] == '@') {
                val validStart = index == 0 ||
                    text[index - 1].isWhitespace() ||
                    text[index - 1] in BOUNDARY_BEFORE_CHARS
                if (validStart) {
                    var matched: Pair<String, String>? = null
                    for ((alias, username) in aliases) {
                        val after = index + 1 + alias.length
                        if (after <= text.length &&
                            text.regionMatches(index + 1, alias, 0, alias.length, ignoreCase = true) &&
                            (after == text.length || text[after].isWhitespace() || text[after] in BOUNDARY_AFTER_CHARS)
                        ) {
                            matched = alias to username
                            break
                        }
                    }
                    if (matched != null) {
                        val endIndex = index + 1 + matched.first.length
                        spans.add(
                            MentionSpan(
                                start = index,
                                end = endIndex,
                                username = matched.second
                            )
                        )
                        index = endIndex
                        continue
                    }
                }
            }
            index++
        }
        return spans
    }

    fun extractMentionedUsernames(
        text: String,
        profiles: Map<String, UserProfile> = emptyMap()
    ): List<String> {
        return findMentionSpans(text, profiles)
            .map { it.username }
            .distinct()
    }

    fun isUserMentioned(message: ChatMessage, username: String): Boolean {
        return message.mentions.contains(username)
    }

    private fun buildAliasLookup(profiles: Map<String, UserProfile>): List<Pair<String, String>> {
        val seenLower = HashSet<String>()
        val pairs = ArrayList<Pair<String, String>>()

        fun addAlias(rawAlias: String?, username: String) {
            val alias = rawAlias?.trim().orEmpty()
            if (alias.isEmpty()) return
            val key = alias.lowercase()
            if (seenLower.add(key)) {
                pairs.add(alias to username)
            }
        }

        for (member in OfficeDirectory.members) {
            addAlias(OfficeDirectory.mentionDisplayName(member.username, profiles), member.username)
            addAlias(profiles[member.username]?.displayName, member.username)
            addAlias(member.presetDisplayName, member.username)
            addAlias(OfficeDirectory.defaultMentionFallbackName(member.username), member.username)
            addAlias(member.defaultDisplayName, member.username)
            addAlias(member.username, member.username)
        }

        return pairs.sortedByDescending { it.first.length }
    }
}
