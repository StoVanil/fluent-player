package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater

class LyricMatchScoreAndQrcTest {

    @Test
    fun tripleDesEncryptDecryptRoundTrips() {
        val sample = "[0,1500]你(0,500)好(500,1000)".toByteArray(StandardCharsets.UTF_8)
        val deflater = Deflater()
        deflater.setInput(sample)
        deflater.finish()
        val buf = ByteArray(1024)
        val len = deflater.deflate(buf)
        deflater.end()
        // Pad to 8-byte block multiple like QQ QRC server does
        val paddedLen = ((len + 7) / 8) * 8
        val padded = buf.copyOf(paddedLen)

        val encrypted = QrcDecryptor.tripleDesTransform(padded, encrypt = true)
        val decrypted = QrcDecryptor.tripleDesTransform(encrypted, encrypt = false)
        assertArrayEquals(padded, decrypted)

        val text = QrcDecryptor.decryptBytes(encrypted)
        assertEquals("[0,1500]你(0,500)好(500,1000)", text)
    }

    @Test
    fun parsesQrcWithTranslationAndKrc() {
        val qrcXml = """<Lyric_1 LyricContent="[1000,2000]晨(1000,600)光(1600,1400)"/>"""
        val transLrc = "[00:01.00]Morning light"
        val song = QrcDecryptor.parseQrc(qrcXml, translationLrc = transLrc)
        assertEquals("Word", song.timing)
        assertEquals(1, song.lines.size)
        assertEquals("晨光", song.lines[0].main.text)
        assertEquals("Morning light", song.lines[0].main.translation)
        assertEquals(2, song.lines[0].main.tokens.size)

        val krc = "[500,1500]<0,500,0>Hello <500,1000,0>world"
        val krcSong = QrcDecryptor.parseKrc(krc)
        assertEquals("Word", krcSong.timing)
        assertEquals("Hello world", krcSong.lines[0].main.text)
        assertTrue(krcSong.lines[0].main.tokens[0].spaceAfter)
    }

    @Test
    fun scoresMatchesAndBuildsAmllQueries() {
        val queries = LyricMatchScore.buildAmllSearchQueries("Idol (TV Size) - YOASOBI, Ayase")
        assertEquals(3, queries.size)
        assertEquals("Idol (TV Size)", queries[0].musicName)
        assertEquals("YOASOBI", queries[0].artistName)
        assertEquals("Idol", queries[1].musicName)

        val target = LyricMatchTarget("愛撫誘発性攻撃行動", "可不", "Album", 151_000L)
        val exact = LyricMatchScore.calculateScore(
            target,
            LyricMatchCandidateInfo("爱抚诱发性攻击行动", "可不", "Album", 151_500L),
        )
        val wrongDuration = LyricMatchScore.calculateScore(
            target,
            LyricMatchCandidateInfo("爱抚诱发性攻击行动", "可不", "Album", 210_000L),
        )
        assertTrue("Exact match should be >= 75, got $exact", exact >= 75)
        assertTrue("Wrong duration should score much lower, exact=$exact wrong=$wrongDuration", wrongDuration < exact)
    }

    @Test
    fun lyricSourcePriority_normalizesAndRoundTrips() {
        val custom = listOf(OnlineLyricSource.AUTO, OnlineLyricSource.NETEASE, OnlineLyricSource.QQ, OnlineLyricSource.NETEASE)
        val normalized = normalizeLyricSourcePriority(custom)
        assertEquals(
            listOf(OnlineLyricSource.NETEASE, OnlineLyricSource.QQ, OnlineLyricSource.AMLL, OnlineLyricSource.LRCLIB),
            normalized,
        )
        val serialized = serializeLyricSourcePriority(normalized)
        assertEquals(normalized, deserializeLyricSourcePriority(serialized))
        assertEquals(DefaultLyricSourcePriority, deserializeLyricSourcePriority(null))
    }

    @Test
    fun selectBestCandidatesForSource_picksHighestScoreFirst() {
        val c1 = OnlineLyricCandidate("1", OnlineLyricSource.NETEASE, "Song", "A", score = 78)
        val c2 = OnlineLyricCandidate("2", OnlineLyricSource.NETEASE, "Song", "A", score = 96)
        val c3 = OnlineLyricCandidate("3", OnlineLyricSource.NETEASE, "Song", "A", score = 40)
        val c4 = OnlineLyricCandidate("4", OnlineLyricSource.NETEASE, "Song", "A", score = 88)
        val selected = selectBestCandidatesForSource(listOf(c1, c2, c3, c4), minScore = 60)
        assertEquals(listOf("2", "4", "1"), selected.map { it.id })
    }
}
