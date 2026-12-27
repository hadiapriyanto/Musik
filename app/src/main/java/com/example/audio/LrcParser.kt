package com.example.audio

import com.example.data.model.LyricLine

object LrcParser {
    private val timeTagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(rawLrc: String?): List<LyricLine> {
        if (rawLrc.isNullOrBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()

        rawLrc.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = timeTagRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = timeTagRegex.replace(trimmed, "").trim()
                val displayText = if (lyricText.isEmpty()) "♪" else lyricText
                matches.forEach { match ->
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val fractionStr = match.groupValues[3]
                    val millis = when (fractionStr.length) {
                        0 -> 0L
                        1 -> (fractionStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fractionStr.toLongOrNull() ?: 0L) * 10L
                        else -> fractionStr.take(3).toLongOrNull() ?: 0L
                    }
                    val totalMs = (minutes * 60_000L) + (seconds * 1_000L) + millis
                    result.add(LyricLine(totalMs, displayText))
                }
            }
        }

        // If the user pasted plain lyrics without timestamps, assign even 4-second pacing so real-time highlight still works cleanly.
        if (result.isEmpty()) {
            val plainLines = rawLrc.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("[") }
            plainLines.forEachIndexed { index, text ->
                result.add(LyricLine(index * 4_000L, text))
            }
        }

        return result.sortedBy { it.timestampMs }
    }

    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = 0
        for (i in lines.indices) {
            if (lines[i].timestampMs <= positionMs + 150L) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun formatTime(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(minutes, seconds)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb < 0.1) {
            "${bytes / 1024L} KB"
        } else {
            "%.1f MB".format(mb)
        }
    }
}
