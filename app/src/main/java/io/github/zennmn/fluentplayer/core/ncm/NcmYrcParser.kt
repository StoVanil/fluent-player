package io.github.zennmn.fluentplayer.core.ncm

import io.github.zennmn.fluentplayer.core.LrcParser
import io.github.zennmn.lyrickt.LyricLine
import io.github.zennmn.lyrickt.LyricSong
import io.github.zennmn.lyrickt.LyricToken
import io.github.zennmn.lyrickt.LyricVoice
import kotlin.math.abs

/**
 * Parses Netease Cloud Music word-by-word YRC lyrics from `/api/song/lyric/v1`
 * and merges timestamp-aligned translation (`tlyric`) / romanization (`romalrc`).
 */
object NcmYrcParser {
    private val lineRegex = Regex("""^\[(\d+),(\d+)](.*)$""")
    private val wordRegex = Regex("""\((\d+),(\d+),\d+\)([^(]*)""")
    private val lrcLineRegex = Regex("""^\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?](.*)$""")

    fun parseToLyricSong(
        yrcText: String,
        translationLrc: String = "",
        romanizationLrc: String = "",
        fallbackLrc: String = "",
    ): LyricSong? {
        val cleanYrc = yrcText.trim()
        if (cleanYrc.isNotEmpty()) {
            val transEntries = parseSimpleLrc(translationLrc)
            val romaEntries = parseSimpleLrc(romanizationLrc)
            val lines = ArrayList<LyricLine>()
            val credits = ArrayList<String>()

            cleanYrc.lineSequence().forEach { rawLine ->
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty()) return@forEach
                val jsonMeta = LrcParser.parseNeteaseJsonMetadataLine(trimmed)
                if (jsonMeta != null) {
                    if (jsonMeta.second.isNotBlank()) credits += jsonMeta.second
                    return@forEach
                }
                if (trimmed.startsWith("{")) return@forEach
                val match = lineRegex.matchEntire(trimmed) ?: return@forEach
                val lineBegin = match.groupValues[1].toLongOrNull() ?: return@forEach
                val lineDur = match.groupValues[2].toLongOrNull() ?: 0L
                val lineEnd = (lineBegin + lineDur).coerceAtLeast(lineBegin + 100L)
                val body = match.groupValues[3]

                val tokens = ArrayList<LyricToken>()
                val fullText = StringBuilder()
                val matches = wordRegex.findAll(body).toList()
                for (i in matches.indices) {
                    val m = matches[i]
                    val start = m.groupValues[1].toLongOrNull() ?: lineBegin
                    val dur = m.groupValues[2].toLongOrNull() ?: 0L
                    val text = m.groupValues[3]
                    if (text.isEmpty()) continue
                    val spaceAfter = text.endsWith(" ")
                    val tokenText = if (spaceAfter && text.trim().isNotEmpty()) text.trimEnd() else text
                    fullText.append(text)
                    tokens += LyricToken(
                        text = tokenText,
                        begin = start,
                        end = (start + dur).coerceAtLeast(start + 1L),
                        spaceAfter = spaceAfter,
                    )
                }

                val text = fullText.toString().trim()
                if (text.isEmpty() || tokens.isEmpty()) return@forEach
                val trans = findNearest(transEntries, lineBegin)
                val roma = findNearest(romaEntries, lineBegin)
                lines += LyricLine(
                    begin = lineBegin,
                    end = lineEnd,
                    main = LyricVoice(
                        text = text,
                        tokens = tokens,
                        translation = trans,
                        pronunciation = roma,
                    ),
                )
            }

            if (lines.isNotEmpty()) {
                return LyricSong(
                    timing = "Word",
                    lines = lines,
                    credits = credits.distinct(),
                )
            }
        }

        if (fallbackLrc.isNotBlank()) {
            val base = LrcParser.parse(fallbackLrc).first
            if (translationLrc.isBlank() && romanizationLrc.isBlank()) return base
            val transEntries = parseSimpleLrc(translationLrc)
            val romaEntries = parseSimpleLrc(romanizationLrc)
            return base.copy(
                lines = base.lines.map { line ->
                    line.copy(
                        main = line.main.copy(
                            translation = line.main.translation.ifBlank { findNearest(transEntries, line.begin) },
                            pronunciation = line.main.pronunciation.ifBlank { findNearest(romaEntries, line.begin) },
                        ),
                    )
                },
            )
        }
        return null
    }

    private fun parseSimpleLrc(lrc: String): List<Pair<Long, String>> {
        if (lrc.isBlank()) return emptyList()
        val list = ArrayList<Pair<Long, String>>()
        lrc.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("{")) return@forEach
            val m = lrcLineRegex.matchEntire(trimmed) ?: return@forEach
            val min = m.groupValues[1].toLongOrNull() ?: return@forEach
            val sec = m.groupValues[2].toLongOrNull() ?: return@forEach
            val fracRaw = m.groupValues[3]
            val ms = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val text = m.groupValues[4].trim()
            if (text.isNotEmpty() && text != "//") {
                list += (min * 60_000L + sec * 1_000L + ms) to text
            }
        }
        return list.sortedBy { it.first }
    }

    private fun findNearest(entries: List<Pair<Long, String>>, targetMs: Long, toleranceMs: Long = 500L): String {
        if (entries.isEmpty()) return ""
        var bestText = ""
        var bestDiff = toleranceMs + 1L
        for ((ts, text) in entries) {
            val diff = abs(ts - targetMs)
            if (diff < bestDiff) {
                bestDiff = diff
                bestText = text
            } else if (ts > targetMs + toleranceMs) {
                break
            }
        }
        return bestText
    }
}
