package io.github.zennmn.fluentplayer.core

import io.github.zennmn.lyrickt.LyricLine
import io.github.zennmn.lyrickt.LyricSong
import io.github.zennmn.lyrickt.LyricVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PseudoWordTimingTest {

    @Test
    fun synthesizesMixedCjkAndEnglishWordsWithSpaces() {
        val song = LyricSong(
            timing = "Line",
            duration = 6_000L,
            lines = listOf(
                LyricLine(
                    begin = 1_000L,
                    end = 4_000L,
                    main = LyricVoice(text = "你好 Hello world，"),
                ),
            ),
        )
        val result = PseudoWordTiming.applyPseudoWordTiming(song)
        assertEquals("Word", result.timing)
        val tokens = result.lines.first().main.tokens
        assertEquals(listOf("你", "好", "Hello", "world，"), tokens.map { it.text })
        assertTrue(tokens[1].spaceAfter)
        assertTrue(tokens[2].spaceAfter)
        assertTrue(tokens.first().begin >= 1_000L)
        assertTrue(tokens.last().end <= 4_000L)
        for (i in 0 until tokens.lastIndex) {
            assertTrue(tokens[i].begin <= tokens[i + 1].begin)
        }
    }

    @Test
    fun capsLongLineDurationByReadingTime() {
        val end = PseudoWordTiming.computeEffectiveEnd(
            beginMs = 0L,
            endMs = 20_000L,
            text = "一二三四",
            options = PseudoWordOptions(),
        )
        // 4 * 500ms + 2000ms = 4000ms
        assertEquals(4_000L, end)
    }

    @Test
    fun graphemeModeSplitsByCharacter() {
        val tokens = PseudoWordTiming.synthesizeTokens(
            text = "Hello",
            startMs = 0L,
            endMs = 2_000L,
            options = PseudoWordOptions(granularity = PseudoWordGranularity.GRAPHEME),
        )
        assertEquals(5, tokens.size)
        assertEquals("H", tokens[0].text)
        assertEquals("o", tokens[4].text)
    }
}
