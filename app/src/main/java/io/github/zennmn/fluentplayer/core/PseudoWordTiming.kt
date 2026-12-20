package io.github.zennmn.fluentplayer.core

import io.github.zennmn.lyrickt.LyricSong
import io.github.zennmn.lyrickt.LyricToken
import io.github.zennmn.lyrickt.LyricVoice
import java.text.BreakIterator
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Port of Folia's `parserCore.ts#buildTimedWords` and `pseudo-lrc/gen-pseudo-word-lrc.mjs`.
 * Synthesizes word-level sweep timings for line-timed lyrics without modifying native word-timed songs.
 */
enum class PseudoWordGranularity(val label: String) {
    CJK("中日韩逐字 + 西文整词"),
    GRAPHEME("全部逐字素"),
}

data class PseudoWordOptions(
    val granularity: PseudoWordGranularity = PseudoWordGranularity.CJK,
    val activeRatio: Double = 0.9,
    val minDurationMs: Long = 50L,
    val readCapPerCharMs: Double = 500.0,
    val readCapPadMs: Double = 2000.0,
    val readCapMinDurationMs: Double = 5000.0,
)

object PseudoWordTiming {
    private val cjkRegex = Regex("[\\u4E00-\\u9FA5\\u3040-\\u30FF\\uAC00-\\uD7AF]")
    private val weightlessPunctRegex = Regex("[，。！？、：；\"'）]")
    private val graphemePunctOrSpaceRegex = Regex("^[\\s\\p{P}\\p{S}]$")
    private val whitespaceSplitRegex = Regex("\\s+")

    private data class WeightedToken(val text: String, val weight: Double)

    fun applyPseudoWordTiming(
        song: LyricSong,
        options: PseudoWordOptions = PseudoWordOptions(),
    ): LyricSong {
        if (song.timing != "Line" || song.lines.isEmpty()) return song

        val updatedLines = song.lines.map { line ->
            val effectiveEnd = computeEffectiveEnd(line.begin, line.end, line.main.text, options)
            val mainTokens = synthesizeVoice(line.main, line.begin, effectiveEnd, options)
            val bgVoice = if (line.background.text.isNotBlank() && line.background.tokens.isEmpty()) {
                val bgBegin = line.background.begin ?: line.begin
                val bgEnd = computeEffectiveEnd(bgBegin, line.background.end ?: effectiveEnd, line.background.text, options)
                line.background.copy(tokens = synthesizeTokens(line.background.text, bgBegin, bgEnd, options))
            } else line.background

            line.copy(
                main = line.main.copy(tokens = mainTokens),
                background = bgVoice,
            )
        }
        return song.copy(timing = "Word", lines = updatedLines)
    }

    private fun synthesizeVoice(
        voice: LyricVoice,
        beginMs: Long,
        endMs: Long,
        options: PseudoWordOptions,
    ): List<LyricToken> {
        if (voice.tokens.isNotEmpty() || voice.text.isBlank()) return voice.tokens
        return synthesizeTokens(voice.text, beginMs, endMs, options)
    }

    internal fun computeEffectiveEnd(
        beginMs: Long,
        endMs: Long,
        text: String,
        options: PseudoWordOptions,
    ): Long {
        var duration = (endMs - beginMs).coerceAtLeast(100L).toDouble()
        if (options.readCapPerCharMs > 0.0) {
            val estimatedReading = text.length * options.readCapPerCharMs + options.readCapPadMs
            if (duration > estimatedReading && duration > options.readCapMinDurationMs) {
                duration = min(duration, estimatedReading)
            }
        }
        return beginMs + duration.roundToLong()
    }

    internal fun synthesizeTokens(
        text: String,
        startMs: Long,
        endMs: Long,
        options: PseudoWordOptions = PseudoWordOptions(),
    ): List<LyricToken> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val duration = max(endMs - startMs, 100L).toDouble()
        val weighted = buildWeightedTokens(trimmed, options.granularity)
        if (weighted.isEmpty()) return emptyList()

        val totalWeight = weighted.sumOf { it.weight }.let { if (it <= 0.0) 1.0 else it }
        val activeDuration = duration * options.activeRatio.coerceIn(0.1, 1.0)
        val timePerWeight = activeDuration / totalWeight
        val minDur = options.minDurationMs.coerceAtLeast(1L).toDouble()

        val rawStarts = DoubleArray(weighted.size)
        val rawEnds = DoubleArray(weighted.size)
        var cursor = startMs.toDouble()
        for (i in weighted.indices) {
            val w = weighted[i].weight
            val wordDur = w * timePerWeight
            rawStarts[i] = cursor
            rawEnds[i] = cursor + max(wordDur, minDur)
            cursor += if (w > 0.0) wordDur else minDur
        }

        // Rescale proportionally if cumulative min durations exceeded endMs
        val lastEnd = rawEnds.last()
        val targetEnd = startMs + duration
        if (lastEnd > targetEnd && lastEnd > startMs.toDouble()) {
            val scale = (targetEnd - startMs.toDouble()) / (lastEnd - startMs.toDouble())
            for (i in weighted.indices) {
                rawStarts[i] = startMs + (rawStarts[i] - startMs) * scale
                rawEnds[i] = startMs + (rawEnds[i] - startMs) * scale
            }
        }

        val initial = weighted.indices.map { i ->
            LyricToken(
                begin = rawStarts[i].roundToLong(),
                end = max(rawEnds[i].roundToLong(), rawStarts[i].roundToLong()),
                text = weighted[i].text,
            )
        }
        return alignTokensToText(trimmed, initial)
    }

    private fun buildWeightedTokens(text: String, granularity: PseudoWordGranularity): List<WeightedToken> {
        val result = ArrayList<WeightedToken>()
        if (granularity == PseudoWordGranularity.GRAPHEME) {
            for (g in splitGraphemes(text)) {
                val weight = if (graphemePunctOrSpaceRegex.matches(g)) 0.0 else 1.0
                result += WeightedToken(g, weight)
            }
            return result
        }

        for (piece in text.split(whitespaceSplitRegex)) {
            if (piece.isEmpty()) continue
            if (cjkRegex.containsMatchIn(piece)) {
                var idx = 0
                while (idx < piece.length) {
                    val cp = piece.codePointAt(idx)
                    val ch = String(Character.toChars(cp))
                    val weight = if (weightlessPunctRegex.matches(ch)) 0.0 else 1.0
                    result += WeightedToken(ch, weight)
                    idx += Character.charCount(cp)
                }
            } else {
                result += WeightedToken(piece, 1.0 + piece.length * 0.15)
            }
        }
        return result
    }

    private fun splitGraphemes(text: String): List<String> {
        val iter = BreakIterator.getCharacterInstance()
        iter.setText(text)
        val out = ArrayList<String>()
        var start = iter.first()
        var end = iter.next()
        while (end != BreakIterator.DONE) {
            out += text.substring(start, end)
            start = end
            end = iter.next()
        }
        return out
    }

    /**
     * Preserves original spaces/punctuation between tokens by setting `spaceAfter`
     * or attaching non-space gaps onto neighboring tokens.
     */
    private fun alignTokensToText(source: String, tokens: List<LyricToken>): List<LyricToken> {
        if (tokens.isEmpty()) return tokens
        val joined = tokens.joinToString("") { it.text }
        if (joined == source) return tokens

        val out = ArrayList<LyricToken>(tokens.size)
        var cursor = 0
        var leading = ""
        for (token in tokens) {
            val needle = token.text.trim()
            val idx = if (needle.isNotEmpty()) source.indexOf(needle, cursor) else -1
            if (idx < 0) return tokens

            val gap = source.substring(cursor, idx)
            if (out.isNotEmpty()) {
                val prev = out[out.lastIndex]
                val hasSpace = gap.any { it.isWhitespace() }
                val nonSpaceGap = gap.filterNot { it.isWhitespace() }
                out[out.lastIndex] = prev.copy(
                    text = prev.text + nonSpaceGap,
                    spaceAfter = prev.spaceAfter || hasSpace,
                )
            } else {
                leading = gap
            }
            out += token.copy(text = needle, spaceAfter = false)
            cursor = idx + needle.length
        }

        if (out.isNotEmpty()) {
            out[0] = out[0].copy(text = leading + out[0].text)
            val tail = source.substring(cursor)
            if (tail.isNotEmpty()) {
                val last = out.last()
                out[out.lastIndex] = last.copy(text = last.text + tail.trimEnd())
            }
        }
        return out
    }
}
