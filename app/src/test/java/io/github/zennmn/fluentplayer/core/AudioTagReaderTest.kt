package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

class AudioTagReaderTest {

    @Test
    fun parsesId3v24WithTextUsltAndSylt() {
        val frames = ByteArrayOutputStream()
        // TIT2 (UTF-8)
        frames.write(id3v24Frame("TIT2", byteArrayOf(3) + "测试标题".toByteArray(StandardCharsets.UTF_8)))
        // TPE1 (UTF-8)
        frames.write(id3v24Frame("TPE1", byteArrayOf(3) + "测试歌手".toByteArray(StandardCharsets.UTF_8)))
        // USLT (UTF-8, lang="chi", desc="", text)
        frames.write(
            id3v24Frame(
                "USLT",
                byteArrayOf(3, 'c'.code.toByte(), 'h'.code.toByte(), 'i'.code.toByte(), 0) +
                    "[00:01.00]内嵌歌词".toByteArray(StandardCharsets.UTF_8),
            ),
        )
        // SYLT (UTF-8, lang="eng", ms=2, type=1, desc="", "Hello"\0 + 1200ms)
        val syltBody = ByteArrayOutputStream()
        syltBody.write(byteArrayOf(3, 'e'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte(), 2, 1, 0))
        syltBody.write("Hello".toByteArray(StandardCharsets.UTF_8))
        syltBody.write(0)
        syltBody.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(1200).array())
        frames.write(id3v24Frame("SYLT", syltBody.toByteArray()))

        val frameBytes = frames.toByteArray()
        val id3 = ByteArrayOutputStream()
        id3.write("ID3".toByteArray(StandardCharsets.US_ASCII))
        id3.write(byteArrayOf(4, 0, 0))
        id3.write(encodeSyncsafe(frameBytes.size))
        id3.write(frameBytes)

        val parsed = AudioTagReader.parseContainerBytes(id3.toByteArray())
        assertEquals("MP3 / ID3v2", parsed.containerFormat)
        assertEquals("测试标题", parsed.title)
        assertEquals("测试歌手", parsed.artist)
        assertEquals("[00:01.00]内嵌歌词", parsed.embeddedLyrics)
        assertEquals("ID3v2 USLT", parsed.embeddedLyricsSource)
        assertEquals(1, parsed.embeddedSyncedLines.size)
        assertEquals(1200L, parsed.embeddedSyncedLines[0].timestampMs)
        assertEquals("Hello", parsed.embeddedSyncedLines[0].text)
    }

    @Test
    fun parsesFlacStreamInfoAndVorbisComment() {
        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray(StandardCharsets.US_ASCII))

        // STREAMINFO (type=0, not last, len=34)
        val streamInfo = ByteArray(34)
        // sampleRate=44100 (0x0AC44), channels=2 (encoded 1), bps=16 (encoded 15), totalSamples=441000
        streamInfo[10] = 0x0A
        streamInfo[11] = 0xC4.toByte()
        streamInfo[12] = 0x42 // 0x4 (low 4 bits sr) | 0x2 (ch=1<<1) | 0x0 (top 1 bit bps)
        streamInfo[13] = 0xF0.toByte() // 0xF (low 4 bits bps=15 -> 16-bit) | 0 (top 4 bits totalSamples)
        ByteBuffer.wrap(streamInfo, 14, 4).order(ByteOrder.BIG_ENDIAN).putInt(441_000)
        out.write(byteArrayOf(0, 0, 0, 34))
        out.write(streamInfo)

        // VORBIS_COMMENT (type=4, isLast=true)
        val vc = buildVorbisComment("libFLAC", listOf("TITLE=FLAC Song", "ARTIST=FLAC Artist", "LYRICS=[00:00.50]无损歌词"))
        out.write(byteArrayOf(0x84.toByte(), ((vc.size shr 16) and 0xFF).toByte(), ((vc.size shr 8) and 0xFF).toByte(), (vc.size and 0xFF).toByte()))
        out.write(vc)

        val parsed = AudioTagReader.parseContainerBytes(out.toByteArray())
        assertEquals("FLAC", parsed.containerFormat)
        assertEquals(44100, parsed.sampleRateHz)
        assertEquals(2, parsed.channelCount)
        assertEquals(16, parsed.bitDepth)
        assertEquals(10_000L, parsed.durationMs)
        assertEquals("FLAC Song", parsed.title)
        assertEquals("FLAC Artist", parsed.artist)
        assertEquals("[00:00.50]无损歌词", parsed.embeddedLyrics)
        assertEquals("FLAC LYRICS", parsed.embeddedLyricsSource)
    }

    @Test
    fun parsesMp4ItunesAtoms() {
        val namData = mp4Box("data", ByteArray(8) { if (it == 3) 1 else 0 } + "M4A Title".toByteArray(StandardCharsets.UTF_8))
        val lyrData = mp4Box("data", ByteArray(8) { if (it == 3) 1 else 0 } + "[00:02.00]MP4 歌词".toByteArray(StandardCharsets.UTF_8))
        val namAtom = mp4Box("©nam", namData)
        val lyrAtom = mp4Box("©lyr", lyrData)
        val ilst = mp4Box("ilst", namAtom + lyrAtom)
        val meta = mp4Box("meta", ByteArray(4) + ilst)
        val udta = mp4Box("udta", meta)
        val moov = mp4Box("moov", udta)
        val ftyp = mp4Box("ftyp", "M4A ".toByteArray(StandardCharsets.US_ASCII) + ByteArray(4))

        val parsed = AudioTagReader.parseContainerBytes(ftyp + moov)
        assertEquals("MP4 / M4A", parsed.containerFormat)
        assertEquals("M4A Title", parsed.title)
        assertEquals("[00:02.00]MP4 歌词", parsed.embeddedLyrics)
        assertEquals("MP4 ©lyr", parsed.embeddedLyricsSource)
    }

    @Test
    fun parsesOggOpusTags() {
        val opusHead = ByteArray(19).also {
            System.arraycopy("OpusHead".toByteArray(StandardCharsets.US_ASCII), 0, it, 0, 8)
            it[9] = 2 // channels
            ByteBuffer.wrap(it, 12, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(48000)
        }
        val vc = "OpusTags".toByteArray(StandardCharsets.US_ASCII) +
            buildVorbisComment("libopus", listOf("TITLE=Opus Track", "LYRICS=Hello Opus"))

        val bytes = oggPage(opusHead) + oggPage(vc)
        val parsed = AudioTagReader.parseContainerBytes(bytes)
        assertEquals("OGG", parsed.containerFormat)
        assertEquals("Opus", parsed.codec)
        assertEquals(48000, parsed.sampleRateHz)
        assertEquals(2, parsed.channelCount)
        assertEquals("Opus Track", parsed.title)
        assertEquals("Hello Opus", parsed.embeddedLyrics)
        assertTrue(parsed.rawTags.containsKey("TITLE"))
    }

    private fun id3v24Frame(id: String, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(id.toByteArray(StandardCharsets.ISO_8859_1))
        out.write(encodeSyncsafe(payload.size))
        out.write(byteArrayOf(0, 0))
        out.write(payload)
        return out.toByteArray()
    }

    private fun encodeSyncsafe(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7F).toByte(),
        ((value shr 14) and 0x7F).toByte(),
        ((value shr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte(),
    )

    private fun buildVorbisComment(vendor: String, items: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeLE(v: Int) = out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array())
        val vb = vendor.toByteArray(StandardCharsets.UTF_8)
        writeLE(vb.size)
        out.write(vb)
        writeLE(items.size)
        for (item in items) {
            val ib = item.toByteArray(StandardCharsets.UTF_8)
            writeLE(ib.size)
            out.write(ib)
        }
        return out.toByteArray()
    }

    private fun mp4Box(type: String, payload: ByteArray): ByteArray {
        val total = 8 + payload.size
        val out = ByteArrayOutputStream(total)
        out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(total).array())
        out.write(type.toByteArray(StandardCharsets.ISO_8859_1))
        out.write(payload)
        return out.toByteArray()
    }

    private fun oggPage(payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("OggS".toByteArray(StandardCharsets.US_ASCII))
        out.write(ByteArray(22)) // header fields
        out.write(1) // 1 segment
        out.write(payload.size)
        out.write(payload)
        return out.toByteArray()
    }
}
