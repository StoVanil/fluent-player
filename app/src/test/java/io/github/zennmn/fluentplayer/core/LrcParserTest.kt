package io.github.zennmn.fluentplayer.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesStandardLrcWithMultipleTimestampsAndTranslation() {
        val raw = """
            [ti:测试歌曲]
            [by:LyricKt]
            [offset:500]
            [00:01.00][00:10.00]第一句副歌
            [00:01.00]First chorus line
            [00:05.50]第二句
        """.trimIndent()

        val (song, format) = LrcParser.parse(raw, fallbackDurationMs = 15_000L)
        assertEquals(LyricsFormat.LRC_LINE, format)
        assertEquals("Line", song.timing)
        assertEquals(listOf("LyricKt"), song.credits)
        assertEquals(3, song.lines.size)

        // offset=500 subtracts 500ms -> 00:01.00 becomes 500ms
        assertEquals(500L, song.lines[0].begin)
        assertEquals(5000L, song.lines[0].end)
        assertEquals("第一句副歌", song.lines[0].main.text)
        assertEquals("First chorus line", song.lines[0].main.translation)

        assertEquals(5000L, song.lines[1].begin)
        assertEquals(9500L, song.lines[2].begin)
        assertEquals("第一句副歌", song.lines[2].main.text)
    }

    @Test
    fun parsesEnhancedWordLrc() {
        val raw = "[00:02.00]<00:02.00>你<00:02.50>好<00:03.00>世<00:03.60>界"
        val (song, format) = LrcParser.parse(raw, fallbackDurationMs = 10_000L)
        assertEquals(LyricsFormat.LRC_WORD, format)
        assertEquals("Word", song.timing)
        assertEquals(1, song.lines.size)
        val tokens = song.lines[0].main.tokens
        assertEquals(4, tokens.size)
        assertEquals("你", tokens[0].text)
        assertEquals(2000L, tokens[0].begin)
        assertEquals(2500L, tokens[0].end)
        assertEquals("界", tokens[3].text)
        assertEquals(3600L, tokens[3].begin)
    }

    @Test
    fun parsesPlainTextWithSectionBreaks() = runBlocking {
        val raw = """
            第一段第一行
            第一段第二行

            第二段第一行
        """.trimIndent()
        val (song, format) = LyricDocumentLoader.parse(raw)
        assertEquals(LyricsFormat.PLAIN_TEXT, format)
        assertEquals("None", song.timing)
        assertEquals(3, song.lines.size)
        assertFalse(song.lines[0].sectionBreakBefore)
        assertFalse(song.lines[1].sectionBreakBefore)
        assertTrue(song.lines[2].sectionBreakBefore)
    }

    @Test
    fun parsesSyltEntries() {
        val (song, format) = LyricDocumentLoader.fromSylt(
            listOf(
                SyncedLyricEntry(1000L, "Hello"),
                SyncedLyricEntry(3500L, "World"),
            ),
            fallbackDurationMs = 8000L,
        )
        assertEquals(LyricsFormat.ID3_SYLT, format)
        assertEquals(2, song.lines.size)
        assertEquals(1000L, song.lines[0].begin)
        assertEquals(3500L, song.lines[0].end)
        assertEquals(8000L, song.lines[1].end)
    }
}
