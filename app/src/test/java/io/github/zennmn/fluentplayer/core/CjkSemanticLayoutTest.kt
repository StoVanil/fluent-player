package io.github.zennmn.fluentplayer.core

import io.github.zennmn.lyrickt.LyricLine
import io.github.zennmn.lyrickt.LyricSong
import io.github.zennmn.lyrickt.LyricToken
import io.github.zennmn.lyrickt.LyricVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CjkSemanticLayoutTest {

    @Test
    fun mergesEnglishContractionAndTrailingPunctuation() {
        val tokens = listOf(
            LyricToken(0, 200, "It"),
            LyricToken(200, 300, "’"),
            LyricToken(300, 500, "s", spaceAfter = true),
            LyricToken(500, 900, "magic"),
            LyricToken(900, 1000, "!"),
        )
        val merged = CjkSemanticLayout.mergeStickyTokens(tokens)
        assertEquals(2, merged.size)
        assertEquals("It’s", merged[0].text)
        assertEquals(0L, merged[0].begin)
        assertEquals(500L, merged[0].end)
        assertTrue(merged[0].spaceAfter)
        assertEquals("magic!", merged[1].text)
        assertEquals(1000L, merged[1].end)
    }

    @Test
    fun extractsCjkProtectedPhrases() {
        val song = LyricSong(
            timing = "Word",
            lines = listOf(
                LyricLine(
                    begin = 0L,
                    end = 3000L,
                    main = LyricVoice(text = "晨光 漫过 安静"),
                ),
            ),
        )
        val phrases = CjkSemanticLayout.extractProtectedPhrases(song)
        assertTrue(phrases.isNotEmpty())
        assertTrue(phrases.all { it.length in 2..6 })
    }
}
