package com.rhmvo.office.model

import androidx.compose.ui.graphics.Color
import com.rhmvo.office.data.ProfileCache

val EmployeePersonaPalette: List<Color> = listOf(
    Color(0xFF0E7490),
    Color(0xFFB45309),
    Color(0xFF5B21B6),
    Color(0xFF15803D),
    Color(0xFFBE185D),
    Color(0xFF1D4ED8),
    Color(0xFF9A3412),
    Color(0xFF374151)
)

data class EmployeeChatPersona(
    val trackName: String,
    val displayName: String,
    val color: Color,
    val colorIndex: Int,
    val hairIndex: Int
)

data class TrackBadgeInfo(
    val trackName: String,
    val label: String,
    val color: Color,
    val hairIndex: Int
)

object EmployeePersonaHelper {
    private val bracketTagRegex = Regex("""\[(?:موظف\s+مسار|موظف|مسار)\s*:?\s*([^\]\n]+)\]""")
    private val linePrefixRegex = Regex("""^\s*(?:موظف\s+مسار|موظف)\s+([^\n:：—–|]{2,40})(?:\s*[:：]|\s*\r?\n)""")
    private val trackRoleRegex = Regex("""بصفتك\s+(?:موظف\s+)?مسار\s+[«"]?([^»"\n—–|,،]{2,40})[»"]?""")

    fun extractTrackName(
        message: ChatMessage,
        tracks: List<TaskTrack> = emptyList()
    ): String? {
        val explicit = message.track?.trim().orEmpty()
        if (explicit.isNotEmpty()) {
            return cleanTrackToken(explicit)
        }
        return extractTrackNameFromText(message.text, tracks)
    }

    fun extractTrackNameFromText(
        text: String,
        tracks: List<TaskTrack> = emptyList()
    ): String? {
        if (text.isBlank()) return null

        val marker = "المسار:"
        val markerIdx = text.indexOf(marker)
        if (markerIdx >= 0) {
            val rest = text.substring(markerIdx + marker.length).trim()
            val stopIdx = listOf(
                rest.indexOf('—'),
                rest.indexOf('–'),
                rest.indexOf('|'),
                rest.indexOf('\n'),
                rest.indexOf(']')
            ).filter { it >= 0 }.minOrNull() ?: rest.length
            val candidate = cleanTrackToken(rest.substring(0, stopIdx))
            if (candidate != null) return candidate
        }

        bracketTagRegex.find(text)?.let { match ->
            cleanTrackToken(match.groupValues[1])?.let { return it }
        }

        trackRoleRegex.find(text)?.let { match ->
            cleanTrackToken(match.groupValues[1])?.let { return it }
        }

        linePrefixRegex.find(text)?.let { match ->
            cleanTrackToken(match.groupValues[1])?.let { return it }
        }

        val firstLineTrimmed = text.lineSequence().firstOrNull()?.trim().orEmpty()
        if (firstLineTrimmed.startsWith("موظف ")) {
            val candidate = cleanTrackToken(firstLineTrimmed.removePrefix("موظف "))
            if (candidate != null) {
                val matchedTrack = tracks.firstOrNull {
                    it.name.trim().equals(candidate, ignoreCase = true) ||
                        it.id.equals(candidate, ignoreCase = true)
                }
                if (matchedTrack != null || text.trim().equals(firstLineTrimmed)) {
                    return matchedTrack?.name?.trim() ?: candidate
                }
            }
        }

        return null
    }

    private fun cleanTrackToken(raw: String): String? {
        val cleaned = raw
            .trim()
            .trim('«', '»', '"', '\'', '،', ',', '.', ':', '؛', ' ')
            .removePrefix("مسار ")
            .trim()
        return cleaned.takeIf { it.isNotBlank() }
    }

    fun orderedTracks(tracks: List<TaskTrack>): List<TaskTrack> =
        tracks.sortedWith(compareBy({ it.order }, { it.name }))

    fun resolveTrackColor(track: TaskTrack, tracks: List<TaskTrack>): Color {
        val ordered = orderedTracks(tracks)
        val index = ordered.indexOfFirst { it.id == track.id }
            .takeIf { it >= 0 }
            ?: positiveHash(track.name.lowercase())
        return EmployeePersonaPalette[index % EmployeePersonaPalette.size]
    }

    fun resolveColorForTrackName(trackName: String, tracks: List<TaskTrack>): Pair<Color, Int> {
        val ordered = orderedTracks(tracks)
        val cleanTarget = cleanTrackToken(trackName) ?: trackName.trim()
        val matchedIndex = ordered.indexOfFirst { track ->
            track.name.trim().equals(cleanTarget, ignoreCase = true) ||
                track.id.equals(cleanTarget, ignoreCase = true)
        }
        val colorIndex = if (matchedIndex >= 0) {
            matchedIndex
        } else {
            positiveHash(cleanTarget.lowercase())
        }
        val color = EmployeePersonaPalette[colorIndex % EmployeePersonaPalette.size]
        return color to colorIndex
    }

    fun formatPersonaDisplayName(trackName: String): String {
        val clean = trackName.trim()
        return if (clean.startsWith("موظف")) clean else "موظف $clean"
    }

    fun resolveTrackNameWithContext(
        message: ChatMessage,
        quotedMessage: ChatMessage?,
        precedingMessages: List<ChatMessage>,
        tracks: List<TaskTrack>
    ): String? {
        extractTrackName(message, tracks)?.let { return it }
        if (!message.sender.equals(OfficeDirectory.ASSISTANT_USERNAME, ignoreCase = true)) {
            return null
        }
        if (quotedMessage != null) {
            extractTrackName(quotedMessage, tracks)?.let { return it }
        }
        // Check preceding messages back to the latest non-assistant message
        val maxWindowMs = 15L * 60L * 1000L
        for (i in precedingMessages.indices.reversed()) {
            val prev = precedingMessages[i]
            if (message.createdAtMillis > 0L && prev.createdAtMillis > 0L &&
                message.createdAtMillis - prev.createdAtMillis > maxWindowMs
            ) {
                break
            }
            val prevTrack = extractTrackName(prev, tracks)
            val isPrevAssistant = prev.sender.equals(OfficeDirectory.ASSISTANT_USERNAME, ignoreCase = true)
            if (!isPrevAssistant) {
                return prevTrack
            }
            if (prevTrack != null) {
                return prevTrack
            }
        }
        return null
    }

    fun resolveEmployeePersona(
        message: ChatMessage,
        tracks: List<TaskTrack>,
        resolvedTrackOverride: String? = null
    ): EmployeeChatPersona? {
        if (!message.sender.equals(OfficeDirectory.ASSISTANT_USERNAME, ignoreCase = true)) {
            return null
        }
        val rawTrack = resolvedTrackOverride ?: extractTrackName(message, tracks) ?: return null
        val ordered = orderedTracks(tracks)
        val matched = ordered.firstOrNull { track ->
            track.name.trim().equals(rawTrack, ignoreCase = true) ||
                track.id.equals(rawTrack, ignoreCase = true)
        }
        val canonicalTrackName = matched?.name?.trim()?.takeIf { it.isNotEmpty() } ?: rawTrack
        val (color, colorIndex) = resolveColorForTrackName(canonicalTrackName, tracks)
        return EmployeeChatPersona(
            trackName = canonicalTrackName,
            displayName = formatPersonaDisplayName(canonicalTrackName),
            color = color,
            colorIndex = colorIndex,
            hairIndex = colorIndex % 4
        )
    }

    fun resolveTrackBadge(
        message: ChatMessage,
        tracks: List<TaskTrack>
    ): TrackBadgeInfo? {
        val rawTrack = extractTrackName(message, tracks) ?: return null
        val ordered = orderedTracks(tracks)
        val matched = ordered.firstOrNull { track ->
            track.name.trim().equals(rawTrack, ignoreCase = true) ||
                track.id.equals(rawTrack, ignoreCase = true)
        }
        val canonicalTrackName = matched?.name?.trim()?.takeIf { it.isNotEmpty() } ?: rawTrack
        val (color, colorIndex) = resolveColorForTrackName(canonicalTrackName, tracks)
        return TrackBadgeInfo(
            trackName = canonicalTrackName,
            label = formatPersonaDisplayName(canonicalTrackName),
            color = color,
            hairIndex = colorIndex % 4
        )
    }

    fun formatDisplayBodyText(rawText: String, trackName: String?): String {
        if (trackName.isNullOrBlank() || rawText.isBlank()) return rawText
        val trimmed = rawText.trim()

        val headerLineRegex = Regex(
            """^\s*(?:@Bo7sen(?:\s+Ai)?\s*)?(?:موظف\s+(?:مسار\s+)?${Regex.escape(trackName.trim())}|\[موظف(?:\s+مسار)?\s*:?\s*${Regex.escape(trackName.trim())}\])\s*(?:[:：—–-]\s*|\r?\n|$)""",
            RegexOption.IGNORE_CASE
        )
        val match = headerLineRegex.find(trimmed)
        if (match != null) {
            return trimmed.substring(match.range.last + 1).trimStart()
        }

        // Handle legacy format "@Bo7sen Ai تنفيذ مهمة من مكتب RHM — المسار: X — المهمة: Y"
        val legacyExecRegex = Regex(
            """^@?Bo7sen(?:\s+Ai)?\s+تنفيذ مهمة من مكتب RHM\s*[—–-]\s*المسار:\s*${Regex.escape(trackName.trim())}\s*[—–-]\s*المهمة:\s*""",
            RegexOption.IGNORE_CASE
        )
        val legacyExecMatch = legacyExecRegex.find(trimmed)
        if (legacyExecMatch != null) {
            val taskText = trimmed.substring(legacyExecMatch.range.last + 1).trimStart()
            return if (taskText.isEmpty()) "" else "ابدأ في تنفيذ مهمة: $taskText"
        }

        val legacyDirectedRegex = Regex(
            """^(?:@?Bo7sen(?:\s+Ai)?\s*[—–-]\s*)?المسار:\s*${Regex.escape(trackName.trim())}\s*(?:[—–-]\s*|$)""",
            RegexOption.IGNORE_CASE
        )
        val legacyDirectedMatch = legacyDirectedRegex.find(trimmed)
        if (legacyDirectedMatch != null) {
            return trimmed.substring(legacyDirectedMatch.range.last + 1).trimStart()
        }

        return rawText
    }

    fun resolveSenderGroupingKey(
        message: ChatMessage,
        tracks: List<TaskTrack>,
        resolvedTrackOverride: String? = null
    ): String {
        val persona = resolveEmployeePersona(message, tracks, resolvedTrackOverride)
        return if (persona != null) {
            "${OfficeDirectory.ASSISTANT_USERNAME}|track:${persona.trackName.lowercase()}"
        } else {
            message.sender
        }
    }

    fun resolveSenderDisplayName(
        message: ChatMessage,
        tracks: List<TaskTrack>,
        profiles: Map<String, UserProfile>,
        resolvedTrackOverride: String? = null
    ): String {
        val persona = resolveEmployeePersona(message, tracks, resolvedTrackOverride)
        if (persona != null) return persona.displayName
        return ProfileCache.resolveDisplayName(message.sender, profiles)
    }

    fun buildDirectedMessageText(trackName: String, rawUserText: String): String {
        val trimmed = rawUserText.trim()
        if (trimmed.isEmpty()) return ""
        val cleanTrack = trackName.trim()
        val header = formatPersonaDisplayName(cleanTrack)
        if (trimmed.startsWith(header)) {
            return trimmed
        }
        return "$header\n$trimmed"
    }

    private fun positiveHash(value: String): Int {
        val raw = value.hashCode()
        return if (raw == Int.MIN_VALUE) 0 else kotlin.math.abs(raw)
    }
}
