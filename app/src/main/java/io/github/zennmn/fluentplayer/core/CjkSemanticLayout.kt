package io.github.zennmn.fluentplayer.core

import io.github.zennmn.lyrickt.LyricSong
import io.github.zennmn.lyrickt.LyricToken
import io.github.zennmn.lyrickt.LyricVoice
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.max

/**
 * Port of Folia's `src/utils/lyrics/cjkSemanticLayout.ts`.
 *
 * Complements LyricKt's BudouX + ICU line breaker by:
 * 1. Merging split English contractions (`It` + `’` + `s`) and sticky trailing punctuation
 *    so they never orphan onto a new line.
 * 2. Extracting multi-character CJK semantic phrases via ICU Word BreakIterator to feed
 *    into `NativeLyricsView.setProtectedPhrases(...)`.
 */
object CjkSemanticLayout {
    private val cjkRegex = Regex("[\\u4E00-\\u9FA5\\u3040-\\u30FF\\uAC00-\\uD7AF]")
    private val japaneseKanaRegex = Regex("[\\u3040-\\u30FF\\uFF66-\\uFF9F]")
    private val apostropheOnlyRegex = Regex("^['’]\\s*$")
    private val contractionSuffixRegex = Regex("^(s|t|m|d|ll|re|ve|em)\\s*$", RegexOption.IGNORE_CASE)
    private val directContractionRegex = Regex("^['’](s|t|m|d|ll|re|ve|em)\\s*$", RegexOption.IGNORE_CASE)
    private val trailingApostropheRegex = Regex("['’]\\s*$")
    private val trailingWordCharRegex = Regex("[\\p{L}\\p{N}]$")
    private val stickyTrailingPunctRegex = Regex("^[,.;:!?，。！？、：；）】》」』〉〕］)}\\],\"'’”]+$")

    private const val MAX_PROTECTED_PHRASES = 256

    fun applyStickyPunctuation(song: LyricSong): LyricSong {
        if (song.timing != "Word" || song.lines.isEmpty()) return song
        val updatedLines = song.lines.map { line ->
            line.copy(
                main = applyToVoice(line.main),
                background = applyToVoice(line.background),
            )
        }
        return song.copy(lines = updatedLines)
    }

    private fun applyToVoice(voice: LyricVoice): LyricVoice {
        if (voice.tokens.size <= 1) return voice
        return voice.copy(tokens = mergeStickyTokens(voice.tokens))
    }

    internal fun mergeStickyTokens(tokens: List<LyricToken>): List<LyricToken> {
        if (tokens.size <= 1) return tokens
        val merged = ArrayList<LyricToken>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            val current = tokens[i]
            val previous = merged.lastOrNull()
            if (previous == null || previous.spaceAfter) {
                merged += current
                i++
                continue
            }

            // Avoid collapsing tokens that carry distinct ruby annotations
            val canMerge = previous.ruby.isEmpty() && current.ruby.isEmpty()
            val next = tokens.getOrNull(i + 1)

            if (canMerge &&
                next != null &&
                next.ruby.isEmpty() &&
                !current.spaceAfter &&
                apostropheOnlyRegex.matches(current.text) &&
                trailingWordCharRegex.containsMatchIn(previous.text) &&
                contractionSuffixRegex.matches(next.text)
            ) {
                merged[merged.lastIndex] = previous.copy(
                    text = previous.text + current.text + next.text,
                    end = max(previous.end, max(current.end, next.end)),
                    spaceAfter = next.spaceAfter,
                )
                i += 2
                continue
            }

            if (canMerge &&
                directContractionRegex.matches(current.text) &&
                trailingWordCharRegex.containsMatchIn(previous.text)
            ) {
                merged[merged.lastIndex] = previous.copy(
                    text = previous.text + current.text,
                    end = max(previous.end, current.end),
                    spaceAfter = current.spaceAfter,
                )
                i++
                continue
            }

            if (canMerge &&
                contractionSuffixRegex.matches(current.text) &&
                trailingApostropheRegex.containsMatchIn(previous.text)
            ) {
                merged[merged.lastIndex] = previous.copy(
                    text = previous.text + current.text,
                    end = max(previous.end, current.end),
                    spaceAfter = current.spaceAfter,
                )
                i++
                continue
            }

            if (canMerge &&
                stickyTrailingPunctRegex.matches(current.text.trim()) &&
                trailingWordCharRegex.containsMatchIn(previous.text)
            ) {
                merged[merged.lastIndex] = previous.copy(
                    text = previous.text + current.text,
                    end = max(previous.end, current.end),
                    spaceAfter = current.spaceAfter,
                )
                i++
                continue
            }

            merged += current
            i++
        }
        return merged
    }

    /**
     * Extracts 2..6 char CJK semantic word segments and merged English contractions
     * to register with `NativeLyricsView.setProtectedPhrases(...)`.
     */
    fun extractProtectedPhrases(song: LyricSong): Set<String> {
        val phrases = LinkedHashSet<String>()
        fun collectFromText(text: String) {
            if (text.length < 2 || !cjkRegex.containsMatchIn(text)) return
            val locale = if (japaneseKanaRegex.containsMatchIn(text)) Locale.JAPANESE else Locale.SIMPLIFIED_CHINESE
            // Prefer Android ICU BreakIterator on device (full CJK dictionary); fall back to java.text on bare JVM.
            val segments = segmentWords(text, locale)
            for (raw in segments) {
                if (phrases.size >= MAX_PROTECTED_PHRASES) break
                val seg = raw.trim()
                if (seg.length in 2..6 && cjkRegex.containsMatchIn(seg) && seg.none { it.isWhitespace() }) {
                    phrases += seg
                }
            }
        }

        for (line in song.lines) {
            if (phrases.size >= MAX_PROTECTED_PHRASES) break
            val mainText = line.main.text.ifBlank { line.main.tokens.joinToString("") { it.text } }
            collectFromText(mainText)
            collectFromText(line.main.translation)
            if (line.background.text.isNotBlank()) collectFromText(line.background.text)
        }
        return phrases
    }

    private fun segmentWords(text: String, locale: Locale): List<String> {
        // Try Android ICU first for accurate CJK word boundaries on real devices
        runCatching {
            val icuIter = android.icu.text.BreakIterator.getWordInstance(locale)
            icuIter.setText(text)
            val out = ArrayList<String>()
            var start = icuIter.first()
            var end = icuIter.next()
            while (end != android.icu.text.BreakIterator.DONE) {
                out += text.substring(start, end)
                start = end
                end = icuIter.next()
            }
            if (out.isNotEmpty()) return out
        }
        val javaIter = BreakIterator.getWordInstance(locale)
        javaIter.setText(text)
        val out = ArrayList<String>()
        var start = javaIter.first()
        var end = javaIter.next()
        while (end != BreakIterator.DONE) {
            out += text.substring(start, end)
            start = end
            end = javaIter.next()
        }
        return out
    }
}
