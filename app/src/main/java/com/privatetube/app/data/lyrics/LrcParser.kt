package com.privatetube.app.data.lyrics

data class LyricLine(
    val timeMs: Long,
    val text: String
)

object LrcParser {
    private val LINE_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

    fun parse(lrcText: String): List<LyricLine> {
        if (lrcText.isBlank()) return emptyList()
        val lines = mutableListOf<LyricLine>()
        for (rawLine in lrcText.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            val match = LINE_REGEX.matchEntire(trimmed) ?: continue
            val mins = match.groupValues[1].toLongOrNull() ?: continue
            val secs = match.groupValues[2].toLongOrNull() ?: continue
            val fracRaw = match.groupValues[3]
            val millis = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                val totalMs = (mins * 60_000L) + (secs * 1_000L) + millis
                lines.add(LyricLine(totalMs, text))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun cleanYouTubeTitle(rawTitle: String): String {
        return rawTitle
            .replace(Regex("""\((?i)(official|lyric|audio|video|hd|4k|full song|feat\.?|ft\.?)[^)]*\)"""), "")
            .replace(Regex("""\[(?i)(official|lyric|audio|video|hd|4k|full song)[^]]*]"""), "")
            .replace(Regex("""\|.*$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
