package io.github.zennmn.fluentplayer.core.ncm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class NcmYrcParserTest {
    @Test
    fun parseYrc_skipsJsonHeaderAndMergesTranslations() {
        val yrc = """
            {"t":0,"c":[{"tx":"作词: "},{"tx":"测试"}]}
            [1000,2000](1000,500,0)你(1500,500,0)好(2000,1000,0)世界
            [3500,1500](3500,700,0)Hello (4200,800,0)World
        """.trimIndent()
        val trans = """
            [00:01.00]Hello World Translation
            [00:03.60]你好世界译文
        """.trimIndent()

        val song = NcmYrcParser.parseToLyricSong(
            yrcText = yrc,
            translationLrc = trans,
        )
        assertNotNull(song)
        assertEquals("Word", song!!.timing)
        assertEquals(2, song.lines.size)
        assertEquals("你好世界", song.lines[0].main.text)
        assertEquals(3, song.lines[0].main.tokens.size)
        assertEquals("Hello World Translation", song.lines[0].main.translation)
        assertEquals("Hello World", song.lines[1].main.text)
        assertEquals("你好世界译文", song.lines[1].main.translation)
    }

    @Test
    fun parseYrc_fallsBackToLrcWhenYrcEmpty() {
        val lrc = """
            [00:01.00]First line
            [00:04.00]Second line
        """.trimIndent()
        val song = NcmYrcParser.parseToLyricSong(yrcText = "", fallbackLrc = lrc)
        assertNotNull(song)
        assertEquals(2, song!!.lines.size)
        assertEquals("First line", song.lines[0].main.text)
    }
}
