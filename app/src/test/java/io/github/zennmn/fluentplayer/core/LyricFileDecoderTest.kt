package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater

class LyricFileDecoderTest {

    @Test
    fun decodesGb18030AndNormalizesLineEndings() {
        val text = "[00:01.00]你好世界\r\n[00:03.00]第二行\r[00:05.00]第三行"
        val bytes = text.toByteArray(Charset.forName("GB18030"))
        val decoded = LyricFileDecoder.decodeLyricBytes(bytes)
        assertEquals("[00:01.00]你好世界\n[00:03.00]第二行\n[00:05.00]第三行", decoded)
    }

    @Test
    fun decodesUtf8BomAndUtf16LeBom() {
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "你好".toByteArray(StandardCharsets.UTF_8)
        assertEquals("你好", LyricFileDecoder.decodeLyricBytes(utf8Bom))

        val utf16LeBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "音乐".toByteArray(StandardCharsets.UTF_16LE)
        assertEquals("音乐", LyricFileDecoder.decodeLyricBytes(utf16LeBom))
    }

    @Test
    fun decryptsKrc1Payload() {
        val krcPlain = "[0,2000]<0,500,0>你<500,500,0>好"
        val input = krcPlain.toByteArray(StandardCharsets.UTF_8)
        val deflater = Deflater()
        deflater.setInput(input)
        deflater.finish()
        val buf = ByteArray(1024)
        val compressedLen = deflater.deflate(buf)
        deflater.end()
        val key = intArrayOf(64, 71, 97, 119, 94, 50, 116, 71, 81, 54, 49, 45, 206, 210, 110, 105)
        val encrypted = ByteArray(4 + compressedLen)
        encrypted[0] = 'k'.code.toByte()
        encrypted[1] = 'r'.code.toByte()
        encrypted[2] = 'c'.code.toByte()
        encrypted[3] = '1'.code.toByte()
        for (i in 0 until compressedLen) {
            encrypted[4 + i] = ((buf[i].toInt() and 0xFF) xor key[i % key.size]).toByte()
        }
        assertTrue(LyricFileDecoder.isEncryptedKrc(encrypted))
        assertEquals(krcPlain, LyricFileDecoder.decodeLyricBytes(encrypted))
    }
}
