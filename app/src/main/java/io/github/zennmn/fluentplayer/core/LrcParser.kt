package io.github.zennmn.fluentplayer.core

import io.github.zennmn.lyrickt.LyricLine
import io.github.zennmn.lyrickt.LyricSong
import io.github.zennmn.lyrickt.LyricToken
import io.github.zennmn.lyrickt.LyricVoice
import io.github.zennmn.lyrickt.TtmlLyricsParser
import kotlin.math.max

enum class LyricsFormat(val displayName: String) {
    TTML("TTML 逐字"),
    QRC("QQ QRC 逐字"),
    KRC("酷狗 KRC 逐字"),
    LRC_WORD("LRC 逐字"),
    LRC_PSEUDO_WORD("伪逐字 LRC"),
    LRC_LINE("LRC 逐行"),
    ID3_SYLT("ID3v2 SYLT"),
    PLAIN_TEXT("纯文本"),
}

data class SyncedLyricEntry(
    val timestampMs: Long,
    val text: String,
)

object LyricDocumentLoader {
    private val ttmlRegex = Regex("<\\s*(?:[a-zA-Z0-9_]+:)?tt[\\s>]", RegexOption.IGNORE_CASE)
    private val lrcTimeRegex = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")

    suspend fun parse(
        rawText: String,
        preferredLanguage: String = "zh-Hans",
        fallbackDurationMs: Long = 0L,
        translationText: String = "",
        romanizationText: String = "",
    ): Pair<LyricSong, LyricsFormat> {
        val cleaned = rawText.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').trim()
        if (cleaned.isEmpty()) {
            return LyricSong(timing = "None", duration = fallbackDurationMs) to LyricsFormat.PLAIN_TEXT
        }

        if (ttmlRegex.containsMatchIn(cleaned)) {
            return try {
                val song = TtmlLyricsParser.parse(cleaned, preferredLanguage = preferredLanguage)
                val format = when (song.timing) {
                    "Word" -> LyricsFormat.TTML
                    "Line" -> LyricsFormat.LRC_LINE
                    else -> LyricsFormat.PLAIN_TEXT
                }
                song to format
            } catch (_: Exception) {
                if (lrcTimeRegex.containsMatchIn(cleaned)) {
                    LrcParser.parse(cleaned, fallbackDurationMs)
                } else {
                    LrcParser.parsePlainText(cleaned, fallbackDurationMs) to LyricsFormat.PLAIN_TEXT
                }
            }
        }

        if (QrcDecryptor.looksLikeQrc(cleaned)) {
            val song = QrcDecryptor.parseQrc(cleaned, translationText, romanizationText, fallbackDurationMs)
            if (song.lines.isNotEmpty()) return song to LyricsFormat.QRC
        }

        if (QrcDecryptor.looksLikeKrc(cleaned)) {
            val song = QrcDecryptor.parseKrc(cleaned, fallbackDurationMs)
            if (song.lines.isNotEmpty()) return song to LyricsFormat.KRC
        }

        if (lrcTimeRegex.containsMatchIn(cleaned)) {
            return LrcParser.parse(cleaned, fallbackDurationMs)
        }

        return LrcParser.parsePlainText(cleaned, fallbackDurationMs) to LyricsFormat.PLAIN_TEXT
    }

    fun fromSylt(
        entries: List<SyncedLyricEntry>,
        fallbackDurationMs: Long = 0L,
    ): Pair<LyricSong, LyricsFormat> {
        val valid = entries
            .filter { it.text.isNotBlank() && it.timestampMs >= 0L }
            .sortedBy { it.timestampMs }
        if (valid.isEmpty()) {
            return LyricSong(timing = "None", duration = fallbackDurationMs) to LyricsFormat.PLAIN_TEXT
        }
        val lines = valid.mapIndexed { index, entry ->
            val nextBegin = valid.getOrNull(index + 1)?.timestampMs
            val end = when {
                nextBegin != null && nextBegin > entry.timestampMs -> nextBegin
                fallbackDurationMs > entry.timestampMs -> fallbackDurationMs
                else -> entry.timestampMs + 5_000L
            }
            LyricLine(
                begin = entry.timestampMs,
                end = end,
                main = LyricVoice(text = entry.text.trim()),
            )
        }
        val duration = max(fallbackDurationMs, lines.last().end)
        return LyricSong(timing = "Line", duration = duration, lines = lines) to LyricsFormat.ID3_SYLT
    }
}

object LrcParser {
    private val lineSplitRegex = Regex("\\r?\\n")
    private val leadingTimestampsRegex = Regex("^(?:\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]\\s*)+")
    private val timestampRegex = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val metaTagRegex = Regex("^\\[(ti|ar|al|by|au|offset):([^\\]]*)]$", RegexOption.IGNORE_CASE)
    private val wordTagRegex = Regex("<(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?>")
    private val jsonTxRegex = Regex(""""tx"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val jsonTimeRegex = Regex(""""t"\s*:\s*(-?\d+)""")

    /**
     * Parses NetEase Cloud Music inline JSON metadata lines such as
     * `{"t":-1,"c":[{"tx":"作曲: "},{"tx":"haruka nakamura"}]}`.
     * Returns null when [line] is not a JSON metadata object.
     */
    fun parseNeteaseJsonMetadataLine(line: String): Pair<Long?, String>? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
        if (!trimmed.contains("\"c\"") && !trimmed.contains("\"tx\"") && !trimmed.contains("\"t\"")) return null
        val txParts = jsonTxRegex.findAll(trimmed)
            .map { match ->
                match.groupValues[1]
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                    .replace("\\n", " ")
                    .replace("\\/", "/")
            }
            .toList()
        val combined = txParts.joinToString("").trim()
        val ts = jsonTimeRegex.find(trimmed)?.groupValues?.get(1)?.toLongOrNull()
        return ts to combined
    }

    private data class RawRow(
        val timestampMs: Long,
        val text: String,
        val tokens: List<LyricToken>,
    )

    fun parse(rawText: String, fallbackDurationMs: Long = 0L): Pair<LyricSong, LyricsFormat> {
        val text = rawText.removePrefix("\uFEFF")
        var offsetMs = 0L
        val credits = ArrayList<String>()
        val rawRows = ArrayList<RawRow>()
        var hasWordTiming = false

        for (rawLine in text.split(lineSplitRegex)) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val jsonMeta = parseNeteaseJsonMetadataLine(line)
            if (jsonMeta != null) {
                if (jsonMeta.second.isNotBlank()) credits += jsonMeta.second
                continue
            }

            val metaMatch = metaTagRegex.matchEntire(line)
            if (metaMatch != null) {
                val key = metaMatch.groupValues[1].lowercase()
                val value = metaMatch.groupValues[2].trim()
                when (key) {
                    "offset" -> offsetMs = value.toLongOrNull() ?: 0L
                    "by", "au" -> if (value.isNotEmpty()) credits += value
                    else -> Unit
                }
                continue
            }

            val prefixMatch = leadingTimestampsRegex.find(line) ?: continue
            val prefix = prefixMatch.value
            val body = line.substring(prefixMatch.range.last + 1).trim()
            val timestamps = timestampRegex.findAll(prefix).map { parseTimestampMs(it) }.toList()
            if (timestamps.isEmpty()) continue

            // Ignore pure blank separator rows unless we already have content
            if (body.isEmpty()) continue

            val parsedTokens = if (timestamps.size == 1 && wordTagRegex.containsMatchIn(body)) {
                parseWordTokens(body, timestamps.first(), offsetMs)
            } else {
                emptyList()
            }

            val plainBody = if (parsedTokens.isNotEmpty()) {
                hasWordTiming = true
                parsedTokens.joinToString("") { if (it.spaceAfter) "${it.text} " else it.text }.trim()
            } else {
                wordTagRegex.replace(body, "").trim()
            }

            if (plainBody.isEmpty()) continue

            for (ts in timestamps) {
                val adjusted = (ts - offsetMs).coerceAtLeast(0L)
                rawRows += RawRow(
                    timestampMs = adjusted,
                    text = plainBody,
                    tokens = if (timestamps.size == 1) parsedTokens else emptyList(),
                )
            }
        }

        if (rawRows.isEmpty()) {
            return parsePlainText(text, fallbackDurationMs) to LyricsFormat.PLAIN_TEXT
        }

        // Preserve order for rows sharing the same timestamp: 1st=main, 2nd=translation, 3rd=pronunciation
        val grouped = linkedMapOf<Long, MutableList<RawRow>>()
        for (row in rawRows) {
            grouped.getOrPut(row.timestampMs) { ArrayList() }.add(row)
        }
        val orderedTimes = grouped.keys.sorted()

        val lines = orderedTimes.mapIndexed { index, beginMs ->
            val group = grouped.getValue(beginMs)
            val mainRow = group[0]
            val translation = group.getOrNull(1)?.text.orEmpty()
            val pronunciation = group.getOrNull(2)?.text.orEmpty()
            val nextBegin = orderedTimes.getOrNull(index + 1)
            val tokenEnd = mainRow.tokens.maxOfOrNull { it.end } ?: 0L
            val endMs = when {
                nextBegin != null && nextBegin > beginMs -> max(nextBegin, tokenEnd.coerceAtMost(nextBegin))
                tokenEnd > beginMs -> tokenEnd
                else -> max(beginMs + 5_000L, fallbackDurationMs)
            }

            val fixedTokens = if (mainRow.tokens.isNotEmpty()) {
                mainRow.tokens.mapIndexed { tIndex, token ->
                    val fallbackEnd = if (tIndex == mainRow.tokens.lastIndex && token.end <= token.begin) {
                        endMs
                    } else {
                        max(token.end, token.begin + 150L)
                    }
                    token.copy(end = fallbackEnd.coerceAtLeast(token.begin))
                }
            } else {
                emptyList()
            }

            LyricLine(
                begin = beginMs,
                end = max(endMs, beginMs + 100L),
                main = LyricVoice(
                    text = mainRow.text,
                    tokens = fixedTokens,
                    translation = translation,
                    pronunciation = pronunciation,
                ),
            )
        }

        val duration = max(fallbackDurationMs, lines.maxOf { it.end })
        val timing = if (hasWordTiming) "Word" else "Line"
        val format = if (hasWordTiming) LyricsFormat.LRC_WORD else LyricsFormat.LRC_LINE
        return LyricSong(
            timing = timing,
            duration = duration,
            lines = lines,
            credits = credits.distinct(),
        ) to format
    }

    fun parsePlainText(rawText: String, fallbackDurationMs: Long = 0L): LyricSong {
        val rawLines = rawText.removePrefix("\uFEFF").split(lineSplitRegex)
        val result = ArrayList<LyricLine>()
        val credits = ArrayList<String>()
        var sawBlankAfterContent = false
        for (raw in rawLines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                if (result.isNotEmpty()) sawBlankAfterContent = true
                continue
            }
            val jsonMeta = parseNeteaseJsonMetadataLine(trimmed)
            if (jsonMeta != null) {
                if (jsonMeta.second.isNotBlank()) credits += jsonMeta.second
                continue
            }
            result += LyricLine(
                begin = 0L,
                end = 0L,
                main = LyricVoice(text = trimmed),
                sectionBreakBefore = sawBlankAfterContent,
            )
            sawBlankAfterContent = false
        }
        val finalLines = if (result.isEmpty() && credits.isNotEmpty()) {
            credits.distinct().map { credit ->
                LyricLine(
                    begin = 0L,
                    end = 0L,
                    main = LyricVoice(text = credit),
                )
            }
        } else {
            result
        }
        return LyricSong(
            timing = "None",
            duration = fallbackDurationMs,
            lines = finalLines,
            credits = credits.distinct(),
        )
    }

    private fun parseWordTokens(body: String, lineTimestampMs: Long, offsetMs: Long): List<LyricToken> {
        val matches = wordTagRegex.findAll(body).toList()
        if (matches.isEmpty()) return emptyList()

        val tokens = ArrayList<LyricToken>()
        val leadingText = body.substring(0, matches.first().range.first)
        if (leadingText.isNotBlank()) {
            val firstWordTime = (parseTimestampMs(matches.first()) - offsetMs).coerceAtLeast(0L)
            val start = (lineTimestampMs - offsetMs).coerceAtLeast(0L)
            val trimmed = leadingText.trimEnd()
            tokens += LyricToken(
                begin = start,
                end = max(firstWordTime, start),
                text = trimmed,
                spaceAfter = leadingText.length > trimmed.length,
            )
        }

        for (i in matches.indices) {
            val match = matches[i]
            val start = (parseTimestampMs(match) - offsetMs).coerceAtLeast(0L)
            val textStart = match.range.last + 1
            val textEnd = matches.getOrNull(i + 1)?.range?.first ?: body.length
            val rawSegment = body.substring(textStart, textEnd)
            if (rawSegment.isEmpty()) continue
            val nextStart = matches.getOrNull(i + 1)?.let {
                (parseTimestampMs(it) - offsetMs).coerceAtLeast(start)
            } ?: (start + 450L)
            val trimmed = rawSegment.trimEnd()
            if (trimmed.isEmpty()) continue
            tokens += LyricToken(
                begin = start,
                end = max(nextStart, start),
                text = trimmed,
                spaceAfter = rawSegment.length > trimmed.length,
            )
        }
        return tokens
    }

    private fun parseTimestampMs(match: MatchResult): Long {
        val minutes = match.groupValues[1].toLong()
        val seconds = match.groupValues[2].toLong()
        val fracRaw = match.groupValues[3]
        val millis = when (fracRaw.length) {
            0 -> 0L
            1 -> fracRaw.toLong() * 100L
            2 -> fracRaw.toLong() * 10L
            else -> fracRaw.take(3).toLong()
        }
        return minutes * 60_000L + seconds * 1_000L + millis
    }
}
