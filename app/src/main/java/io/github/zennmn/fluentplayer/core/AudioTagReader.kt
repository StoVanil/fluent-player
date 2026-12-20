package io.github.zennmn.fluentplayer.core

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

data class AudioMetadata(
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "",
    val containerFormat: String = "未知",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val year: String = "",
    val genre: String = "",
    val trackNumber: String = "",
    val composer: String = "",
    val comment: String = "",
    val durationMs: Long = 0L,
    val bitrateBps: Long = 0L,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val channelCount: Int = 0,
    val codec: String = "",
    val artworkBytes: ByteArray? = null,
    val embeddedLyrics: String? = null,
    val embeddedSyncedLines: List<SyncedLyricEntry> = emptyList(),
    val embeddedLyricsSource: String? = null,
    val rawTags: Map<String, List<String>> = emptyMap(),
)

internal class ParsedContainerTags(
    var containerFormat: String = "",
    var title: String = "",
    var artist: String = "",
    var album: String = "",
    var albumArtist: String = "",
    var year: String = "",
    var genre: String = "",
    var trackNumber: String = "",
    var composer: String = "",
    var comment: String = "",
    var durationMs: Long = 0L,
    var bitrateBps: Long = 0L,
    var sampleRateHz: Int = 0,
    var bitDepth: Int = 0,
    var channelCount: Int = 0,
    var codec: String = "",
    var artworkBytes: ByteArray? = null,
    var embeddedLyrics: String? = null,
    var embeddedSyncedLines: List<SyncedLyricEntry> = emptyList(),
    var embeddedLyricsSource: String? = null,
    val rawTags: LinkedHashMap<String, MutableList<String>> = LinkedHashMap(),
) {
    fun addRaw(key: String, value: String) {
        val cleanKey = key.trim()
        val cleanVal = value.trimEnd('\u0000').trim()
        if (cleanKey.isEmpty() || cleanVal.isEmpty()) return
        val list = rawTags.getOrPut(cleanKey) { ArrayList() }
        if (cleanVal !in list) list += cleanVal
    }
}

object AudioTagReader {
    private val latin1: Charset = Charset.forName("ISO-8859-1")
    private val utf16Le: Charset = StandardCharsets.UTF_16LE
    private val utf16Be: Charset = StandardCharsets.UTF_16BE
    private val utf8: Charset = StandardCharsets.UTF_8

    fun readFromUri(context: Context, uri: Uri): AudioMetadata {
        val resolver = context.contentResolver
        var fileName = uri.lastPathSegment.orEmpty().substringAfterLast('/')
        var fileSize = 0L
        val mimeType = resolver.getType(uri).orEmpty()

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0) cursor.getString(nameIdx)?.let { fileName = it }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
            }
        }

        val retrieverTags = readWithRetriever { setDataSource(context, uri) }
        val containerTags = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                parseContainerStream(BufferedInputStream(stream, 16 * 1024))
            }
        }.getOrNull() ?: ParsedContainerTags()

        // Fallback ID3v1 tail read when container tags didn't provide title/artist
        if (containerTags.title.isEmpty() && containerTags.artist.isEmpty() && fileSize >= 128L) {
            runCatching {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    java.io.RandomAccessFile(java.io.File("/proc/self/fd/${pfd.fd}"), "r").use { raf ->
                        raf.seek(raf.length() - 128L)
                        val tail = ByteArray(128)
                        raf.readFully(tail)
                        parseId3v1(tail, containerTags)
                    }
                }
            }
        }

        return mergeMetadata(fileName, fileSize, mimeType, retrieverTags, containerTags)
    }

    fun readFromAsset(context: Context, assetName: String, title: String, artist: String, album: String): AudioMetadata {
        val afd = context.assets.openFd(assetName)
        val fileSize = afd.length
        val retrieverTags = afd.use { fd ->
            readWithRetriever { setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
        }
        val containerTags = runCatching {
            context.assets.open(assetName).use { stream ->
                parseContainerStream(BufferedInputStream(stream, 16 * 1024))
            }
        }.getOrNull() ?: ParsedContainerTags()

        if (containerTags.title.isEmpty()) containerTags.title = title
        if (containerTags.artist.isEmpty()) containerTags.artist = artist
        if (containerTags.album.isEmpty()) containerTags.album = album
        return mergeMetadata(assetName, fileSize, "audio/wav", retrieverTags, containerTags)
    }

    internal fun parseContainerBytes(bytes: ByteArray): ParsedContainerTags {
        val result = parseContainerStream(ByteArrayInputStream(bytes))
        if (bytes.size >= 128) {
            parseId3v1(bytes.copyOfRange(bytes.size - 128, bytes.size), result)
        }
        return result
    }

    internal fun parseContainerStream(input: InputStream): ParsedContainerTags {
        val result = ParsedContainerTags()
        val buffered = if (input.markSupported()) input else BufferedInputStream(input, 16 * 1024)
        buffered.mark(16)
        val header = ByteArray(12)
        val n = readUpTo(buffered, header, 12)
        buffered.reset()
        if (n < 4) return result

        when {
            n >= 3 && header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() -> {
                result.containerFormat = "MP3 / ID3v2"
                result.codec = "MP3"
                parseId3v2(buffered, result)
            }
            header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() && header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte() -> {
                result.containerFormat = "FLAC"
                result.codec = "FLAC"
                parseFlac(buffered, result)
            }
            n >= 8 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() && header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte() -> {
                result.containerFormat = "MP4 / M4A"
                parseMp4(buffered, result)
            }
            header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() && header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte() -> {
                result.containerFormat = "OGG"
                parseOgg(buffered, result)
            }
            header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() && header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() -> {
                result.containerFormat = "WAV / RIFF"
                result.codec = "PCM"
                parseWav(buffered, result)
            }
        }
        return result
    }

    private fun readWithRetriever(setup: MediaMetadataRetriever.() -> Unit): ParsedContainerTags {
        val out = ParsedContainerTags()
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setup()
            out.title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
            out.artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
            out.album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
            out.albumArtist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST).orEmpty()
            out.year = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR).orEmpty()
            out.genre = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE).orEmpty()
            out.trackNumber = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER).orEmpty()
            out.composer = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER).orEmpty()
            out.durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            out.bitrateBps = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            out.sampleRateHz = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
            out.codec = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
            out.artworkBytes = runCatching { mmr.embeddedPicture }.getOrNull()
        } catch (_: Exception) {
            // Retriever may fail for uncommon formats; container tags still work
        } finally {
            runCatching { mmr.release() }
        }
        return out
    }

    private fun mergeMetadata(
        fileName: String,
        fileSize: Long,
        mimeType: String,
        retriever: ParsedContainerTags,
        container: ParsedContainerTags,
    ): AudioMetadata {
        val raw = LinkedHashMap<String, List<String>>()
        for ((k, v) in container.rawTags) raw[k] = v.toList()

        val format = container.containerFormat.ifBlank {
            val ext = fileName.substringAfterLast('.', "").uppercase()
            if (ext.isNotEmpty()) ext else mimeType.substringAfterLast('/').uppercase().ifBlank { "未知" }
        }
        val legacyId3 = LegacyTagTextRepair.isLegacyId3Container(format, fileName, mimeType)
        fun fixTag(value: String): String =
            if (legacyId3) LegacyTagTextRepair.repairLatin1DecodedGbkText(value) else value

        return AudioMetadata(
            fileName = fileName,
            fileSizeBytes = fileSize,
            mimeType = mimeType.ifBlank { retriever.codec },
            containerFormat = format,
            title = fixTag(container.title.ifBlank { retriever.title }).ifBlank { fileName.substringBeforeLast('.') },
            artist = fixTag(container.artist.ifBlank { retriever.artist }),
            album = fixTag(container.album.ifBlank { retriever.album }),
            albumArtist = fixTag(container.albumArtist.ifBlank { retriever.albumArtist }),
            year = container.year.ifBlank { retriever.year },
            genre = fixTag(container.genre.ifBlank { retriever.genre }),
            trackNumber = container.trackNumber.ifBlank { retriever.trackNumber },
            composer = fixTag(container.composer.ifBlank { retriever.composer }),
            comment = fixTag(container.comment),
            durationMs = if (container.durationMs > 0L) container.durationMs else retriever.durationMs,
            bitrateBps = if (container.bitrateBps > 0L) container.bitrateBps else retriever.bitrateBps,
            sampleRateHz = if (container.sampleRateHz > 0) container.sampleRateHz else retriever.sampleRateHz,
            bitDepth = container.bitDepth,
            channelCount = container.channelCount,
            codec = container.codec.ifBlank { retriever.codec },
            artworkBytes = retriever.artworkBytes ?: container.artworkBytes,
            embeddedLyrics = container.embeddedLyrics,
            embeddedSyncedLines = container.embeddedSyncedLines,
            embeddedLyricsSource = container.embeddedLyricsSource,
            rawTags = raw,
        )
    }

    // region ID3v2 / ID3v1
    private fun parseId3v2(input: InputStream, out: ParsedContainerTags) {
        val hdr = ByteArray(10)
        if (!readFully(input, hdr)) return
        val major = hdr[3].toInt() and 0xFF
        val flags = hdr[5].toInt() and 0xFF
        val tagSize = readSyncsafeInt(hdr, 6)
        if (tagSize <= 0 || tagSize > 32 * 1024 * 1024) return
        val bodyRaw = ByteArray(tagSize)
        if (!readFully(input, bodyRaw)) return

        val body = if ((flags and 0x80) != 0 && major <= 3) removeUnsync(bodyRaw) else bodyRaw
        var pos = 0
        if ((flags and 0x40) != 0 && pos + 4 <= body.size) {
            // Skip extended header
            val extSize = if (major == 4) readSyncsafeInt(body, pos) else readIntBE(body, pos)
            pos += if (major == 4) extSize else (extSize + 4)
        }

        if (major == 2) {
            while (pos + 6 <= body.size) {
                val id = String(body, pos, 3, latin1)
                if (id[0] == '\u0000') break
                val size = ((body[pos + 3].toInt() and 0xFF) shl 16) or
                    ((body[pos + 4].toInt() and 0xFF) shl 8) or
                    (body[pos + 5].toInt() and 0xFF)
                pos += 6
                if (size <= 0 || pos + size > body.size) break
                val payload = body.copyOfRange(pos, pos + size)
                pos += size
                handleId3Frame(id, payload, out)
            }
            return
        }

        while (pos + 10 <= body.size) {
            val id = String(body, pos, 4, latin1)
            if (id[0] == '\u0000') break
            val size = if (major == 4) readSyncsafeInt(body, pos + 4) else readIntBE(body, pos + 4)
            val frameFlags = ((body[pos + 8].toInt() and 0xFF) shl 8) or (body[pos + 9].toInt() and 0xFF)
            pos += 10
            if (size <= 0 || pos + size > body.size) break
            var payload = body.copyOfRange(pos, pos + size)
            pos += size
            if (major == 4 && (frameFlags and 0x0002) != 0) {
                payload = removeUnsync(payload)
            }
            handleId3Frame(id, payload, out)
        }
    }

    private fun handleId3Frame(id: String, payload: ByteArray, out: ParsedContainerTags) {
        if (payload.isEmpty()) return
        when (id) {
            "TXXX", "TXX" -> {
                val encoding = payload[0].toInt() and 0xFF
                val (desc, value) = splitEncodedPair(payload, 1, encoding)
                if (desc.isNotEmpty() && value.isNotEmpty()) {
                    out.addRaw("TXXX:$desc", value)
                    val upper = desc.uppercase()
                    if (out.embeddedLyrics.isNullOrBlank() &&
                        (upper.contains("LYRIC") || upper == "TTML" || upper == "LRC")
                    ) {
                        out.embeddedLyrics = value
                        out.embeddedLyricsSource = "ID3v2 TXXX:$desc"
                    }
                }
            }
            "USLT", "ULT" -> {
                if (payload.size <= 4) return
                val encoding = payload[0].toInt() and 0xFF
                val (_, text) = splitEncodedPair(payload, 4, encoding)
                if (text.isNotBlank()) {
                    out.addRaw(id, if (text.length > 160) text.take(160) + "…" else text)
                    if (out.embeddedLyrics.isNullOrBlank()) {
                        out.embeddedLyrics = text
                        out.embeddedLyricsSource = "ID3v2 $id"
                    }
                }
            }
            "SYLT" -> parseSyltFrame(payload, out)
            "COMM", "COM" -> {
                if (payload.size <= 4) return
                val encoding = payload[0].toInt() and 0xFF
                val (_, text) = splitEncodedPair(payload, 4, encoding)
                if (text.isNotBlank()) {
                    if (out.comment.isEmpty()) out.comment = text
                    out.addRaw(id, text)
                }
            }
            "APIC" -> {
                if (out.artworkBytes == null) {
                    val parsed = parseApicFrame(payload)
                    if (parsed != null) out.artworkBytes = parsed
                }
            }
            else -> {
                if (id.startsWith("T")) {
                    val encoding = payload[0].toInt() and 0xFF
                    val value = decodeId3String(payload, 1, payload.size - 1, encoding).trim()
                    if (value.isNotEmpty()) {
                        out.addRaw(id, value)
                        when (id) {
                            "TIT2", "TT2" -> if (out.title.isEmpty()) out.title = value
                            "TPE1", "TP1" -> if (out.artist.isEmpty()) out.artist = value
                            "TALB", "TAL" -> if (out.album.isEmpty()) out.album = value
                            "TPE2", "TP2" -> if (out.albumArtist.isEmpty()) out.albumArtist = value
                            "TDRC", "TYER", "TYE" -> if (out.year.isEmpty()) out.year = value.take(10)
                            "TCON", "TCO" -> if (out.genre.isEmpty()) out.genre = value
                            "TRCK", "TRK" -> if (out.trackNumber.isEmpty()) out.trackNumber = value
                            "TCOM", "TCM" -> if (out.composer.isEmpty()) out.composer = value
                        }
                    }
                }
            }
        }
    }

    private fun parseSyltFrame(payload: ByteArray, out: ParsedContainerTags) {
        if (payload.size < 6) return
        val encoding = payload[0].toInt() and 0xFF
        val timeStampFormat = payload[4].toInt() and 0xFF // 2 = milliseconds
        if (timeStampFormat != 2) return
        val termLen = terminatorLength(encoding)
        val descEnd = findTerminator(payload, 6, encoding)
        var pos = if (descEnd >= 0) descEnd + termLen else 6
        val entries = ArrayList<SyncedLyricEntry>()
        while (pos < payload.size) {
            val end = findTerminator(payload, pos, encoding)
            if (end < 0 || end + termLen + 4 > payload.size) break
            val lineText = decodeId3String(payload, pos, end - pos, encoding).trim()
            val ts = readIntBE(payload, end + termLen).toLong() and 0xFFFFFFFFL
            pos = end + termLen + 4
            if (lineText.isNotEmpty()) entries += SyncedLyricEntry(ts, lineText)
        }
        if (entries.isNotEmpty()) {
            out.embeddedSyncedLines = entries
            out.addRaw("SYLT", "${entries.size} 行同步歌词")
            if (out.embeddedLyricsSource.isNullOrBlank()) {
                out.embeddedLyricsSource = "ID3v2 SYLT"
            }
        }
    }

    private fun parseApicFrame(payload: ByteArray): ByteArray? {
        if (payload.size < 4) return null
        val encoding = payload[0].toInt() and 0xFF
        var pos = 1
        while (pos < payload.size && payload[pos] != 0.toByte()) pos++
        pos += 2 // skip mime null + picture type
        if (pos >= payload.size) return null
        val descEnd = findTerminator(payload, pos, encoding)
        if (descEnd < 0) return null
        val dataStart = descEnd + terminatorLength(encoding)
        return if (dataStart < payload.size) payload.copyOfRange(dataStart, payload.size) else null
    }

    private fun parseId3v1(tail: ByteArray, out: ParsedContainerTags) {
        if (tail.size != 128) return
        if (tail[0] != 'T'.code.toByte() || tail[1] != 'A'.code.toByte() || tail[2] != 'G'.code.toByte()) return
        val title = LegacyTagTextRepair.repairLatin1DecodedGbkText(String(tail, 3, 30, latin1).trimEnd('\u0000', ' '))
        val artist = LegacyTagTextRepair.repairLatin1DecodedGbkText(String(tail, 33, 30, latin1).trimEnd('\u0000', ' '))
        val album = LegacyTagTextRepair.repairLatin1DecodedGbkText(String(tail, 63, 30, latin1).trimEnd('\u0000', ' '))
        val year = String(tail, 93, 4, latin1).trimEnd('\u0000', ' ')
        val comment = LegacyTagTextRepair.repairLatin1DecodedGbkText(String(tail, 97, 28, latin1).trimEnd('\u0000', ' '))
        if (out.title.isEmpty() && title.isNotEmpty()) out.title = title
        if (out.artist.isEmpty() && artist.isNotEmpty()) out.artist = artist
        if (out.album.isEmpty() && album.isNotEmpty()) out.album = album
        if (out.year.isEmpty() && year.isNotEmpty()) out.year = year
        if (out.comment.isEmpty() && comment.isNotEmpty()) out.comment = comment
        if (title.isNotEmpty()) out.addRaw("ID3v1:Title", title)
        if (artist.isNotEmpty()) out.addRaw("ID3v1:Artist", artist)
        if (album.isNotEmpty()) out.addRaw("ID3v1:Album", album)
    }
    // endregion

    // region FLAC
    private fun parseFlac(input: InputStream, out: ParsedContainerTags) {
        val magic = ByteArray(4)
        if (!readFully(input, magic)) return
        var isLast = false
        while (!isLast) {
            val header = ByteArray(4)
            if (!readFully(input, header)) break
            isLast = (header[0].toInt() and 0x80) != 0
            val type = header[0].toInt() and 0x7F
            val length = ((header[1].toInt() and 0xFF) shl 16) or
                ((header[2].toInt() and 0xFF) shl 8) or
                (header[3].toInt() and 0xFF)
            if (length < 0 || length > 24 * 1024 * 1024) {
                skipFully(input, length.toLong().coerceAtLeast(0L))
                continue
            }
            when (type) {
                0 -> { // STREAMINFO
                    val block = ByteArray(length)
                    if (!readFully(input, block)) break
                    if (block.size >= 18) {
                        val sr = ((block[10].toInt() and 0xFF) shl 12) or
                            ((block[11].toInt() and 0xFF) shl 4) or
                            ((block[12].toInt() and 0xF0) ushr 4)
                        val channels = ((block[12].toInt() and 0x0E) ushr 1) + 1
                        val bps = (((block[12].toInt() and 0x01) shl 4) or ((block[13].toInt() and 0xF0) ushr 4)) + 1
                        val totalSamples = ((block[13].toLong() and 0x0F) shl 32) or
                            ((block[14].toLong() and 0xFF) shl 24) or
                            ((block[15].toLong() and 0xFF) shl 16) or
                            ((block[16].toLong() and 0xFF) shl 8) or
                            (block[17].toLong() and 0xFF)
                        out.sampleRateHz = sr
                        out.channelCount = channels
                        out.bitDepth = bps
                        if (sr > 0 && totalSamples > 0) {
                            out.durationMs = (totalSamples * 1000L) / sr
                        }
                    }
                }
                4 -> { // VORBIS_COMMENT
                    val block = ByteArray(length)
                    if (!readFully(input, block)) break
                    parseVorbisComments(block, 0, out, "FLAC")
                }
                6 -> { // PICTURE
                    if (out.artworkBytes == null) {
                        val block = ByteArray(length)
                        if (!readFully(input, block)) break
                        out.artworkBytes = parseFlacPicture(block)
                    } else {
                        skipFully(input, length.toLong())
                    }
                }
                else -> skipFully(input, length.toLong())
            }
        }
    }

    private fun parseFlacPicture(block: ByteArray): ByteArray? {
        if (block.size < 32) return null
        val buf = ByteBuffer.wrap(block).order(ByteOrder.BIG_ENDIAN)
        buf.int // picture type
        val mimeLen = buf.int
        if (mimeLen < 0 || buf.remaining() < mimeLen + 4) return null
        buf.position(buf.position() + mimeLen)
        val descLen = buf.int
        if (descLen < 0 || buf.remaining() < descLen + 20) return null
        buf.position(buf.position() + descLen + 16) // desc + width/height/depth/colors
        val dataLen = buf.int
        if (dataLen <= 0 || buf.remaining() < dataLen) return null
        val data = ByteArray(dataLen)
        buf.get(data)
        return data
    }
    // endregion

    // region OGG (Vorbis / Opus)
    private fun parseOgg(input: InputStream, out: ParsedContainerTags) {
        val commentStream = ArrayList<ByteArray>()
        var pageCount = 0
        while (pageCount < 6) {
            val pageHdr = ByteArray(27)
            if (!readFully(input, pageHdr)) break
            if (pageHdr[0] != 'O'.code.toByte() || pageHdr[1] != 'g'.code.toByte() ||
                pageHdr[2] != 'g'.code.toByte() || pageHdr[3] != 'S'.code.toByte()
            ) break
            val segments = pageHdr[26].toInt() and 0xFF
            val segTable = ByteArray(segments)
            if (!readFully(input, segTable)) break
            var payloadSize = 0
            for (b in segTable) payloadSize += (b.toInt() and 0xFF)
            if (payloadSize < 0 || payloadSize > 4 * 1024 * 1024) break
            val payload = ByteArray(payloadSize)
            if (!readFully(input, payload)) break
            commentStream += payload
            pageCount++

            if (payloadSize >= 19 && String(payload, 0, 8, latin1) == "OpusHead") {
                out.codec = "Opus"
                out.channelCount = payload[9].toInt() and 0xFF
                out.sampleRateHz = readIntLE(payload, 12)
            } else if (payloadSize >= 16 && payload[0] == 0x01.toByte() && String(payload, 1, 6, latin1) == "vorbis") {
                out.codec = "Vorbis"
                out.channelCount = payload[11].toInt() and 0xFF
                out.sampleRateHz = readIntLE(payload, 12)
            } else if (payloadSize >= 8 && String(payload, 0, 8, latin1) == "OpusTags") {
                parseVorbisComments(payload, 8, out, "OGG")
                return
            } else if (payloadSize >= 7 && payload[0] == 0x03.toByte() && String(payload, 1, 6, latin1) == "vorbis") {
                parseVorbisComments(payload, 7, out, "OGG")
                return
            }
        }
        // Check concatenated pages in case comment header spanned two pages
        if (commentStream.isNotEmpty() && out.rawTags.isEmpty()) {
            val total = commentStream.sumOf { it.size }
            if (total <= 2 * 1024 * 1024) {
                val merged = ByteArray(total)
                var offset = 0
                for (chunk in commentStream) {
                    System.arraycopy(chunk, 0, merged, offset, chunk.size)
                    offset += chunk.size
                }
                val opusIdx = indexOfAscii(merged, "OpusTags")
                if (opusIdx >= 0) {
                    parseVorbisComments(merged, opusIdx + 8, out, "OGG")
                } else {
                    val vorbisIdx = indexOfAscii(merged, "\u0003vorbis")
                    if (vorbisIdx >= 0) parseVorbisComments(merged, vorbisIdx + 7, out, "OGG")
                }
            }
        }
    }

    private fun parseVorbisComments(data: ByteArray, startOffset: Int, out: ParsedContainerTags, source: String) {
        if (startOffset + 4 > data.size) return
        val buf = ByteBuffer.wrap(data, startOffset, data.size - startOffset).order(ByteOrder.LITTLE_ENDIAN)
        val vendorLen = buf.int
        if (vendorLen < 0 || buf.remaining() < vendorLen + 4) return
        buf.position(buf.position() + vendorLen)
        val count = buf.int
        if (count < 0 || count > 2048) return
        for (i in 0 until count) {
            if (buf.remaining() < 4) break
            val len = buf.int
            if (len < 0 || buf.remaining() < len) break
            val rawBytes = ByteArray(len)
            buf.get(rawBytes)
            val entry = String(rawBytes, utf8)
            val eq = entry.indexOf('=')
            if (eq <= 0) continue
            val key = entry.substring(0, eq).uppercase()
            val value = entry.substring(eq + 1)
            out.addRaw(key, if (key.contains("LYRIC") && value.length > 160) value.take(160) + "…" else value)
            when (key) {
                "TITLE" -> if (out.title.isEmpty()) out.title = value
                "ARTIST" -> if (out.artist.isEmpty()) out.artist = value
                "ALBUM" -> if (out.album.isEmpty()) out.album = value
                "ALBUMARTIST" -> if (out.albumArtist.isEmpty()) out.albumArtist = value
                "DATE", "YEAR" -> if (out.year.isEmpty()) out.year = value
                "GENRE" -> if (out.genre.isEmpty()) out.genre = value
                "TRACKNUMBER" -> if (out.trackNumber.isEmpty()) out.trackNumber = value
                "COMPOSER" -> if (out.composer.isEmpty()) out.composer = value
                "COMMENT", "DESCRIPTION" -> if (out.comment.isEmpty()) out.comment = value
                "LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS", "TTML" -> {
                    if (out.embeddedLyrics.isNullOrBlank()) {
                        out.embeddedLyrics = value
                        out.embeddedLyricsSource = "$source $key"
                    }
                }
            }
        }
    }
    // endregion

    // region MP4 / M4A
    private fun parseMp4(input: InputStream, out: ParsedContainerTags) {
        while (true) {
            val hdr = ByteArray(8)
            if (!readFully(input, hdr)) break
            var size = readIntBE(hdr, 0).toLong() and 0xFFFFFFFFL
            val type = String(hdr, 4, 4, latin1)
            var headerSize = 8L
            if (size == 1L) {
                val ext = ByteArray(8)
                if (!readFully(input, ext)) break
                size = readLongBE(ext, 0)
                headerSize = 16L
            } else if (size == 0L) {
                break
            }
            val payloadSize = size - headerSize
            if (payloadSize < 0) break
            if (type == "moov" && payloadSize <= 16L * 1024L * 1024L) {
                val moov = ByteArray(payloadSize.toInt())
                if (!readFully(input, moov)) break
                parseMp4Container(moov, 0, moov.size, out)
                return
            } else {
                // Skip mdat and other boxes to stay memory-safe
                if (!skipFully(input, payloadSize)) break
            }
        }
    }

    private fun parseMp4Container(data: ByteArray, start: Int, end: Int, out: ParsedContainerTags) {
        var pos = start
        while (pos + 8 <= end) {
            var size = readIntBE(data, pos).toLong() and 0xFFFFFFFFL
            val type = String(data, pos + 4, 4, latin1)
            var headerSize = 8
            if (size == 1L && pos + 16 <= end) {
                size = readLongBE(data, pos + 8)
                headerSize = 16
            } else if (size == 0L) {
                size = (end - pos).toLong()
            }
            if (size < headerSize || pos + size > end) break
            val childStart = pos + headerSize
            val childEnd = (pos + size).toInt()
            when (type) {
                "udta", "ilst" -> parseMp4Container(data, childStart, childEnd, out)
                "meta" -> if (childStart + 4 <= childEnd) parseMp4Container(data, childStart + 4, childEnd, out)
                "©nam", "©ART", "©alb", "aART", "©day", "©gen", "©wrt", "©cmt", "©lyr", "trkn", "covr" -> {
                    parseMp4Item(type, data, childStart, childEnd, out)
                }
                "----" -> parseMp4Freeform(data, childStart, childEnd, out)
            }
            pos = childEnd
        }
    }

    private fun parseMp4Item(atom: String, data: ByteArray, start: Int, end: Int, out: ParsedContainerTags) {
        var pos = start
        while (pos + 8 <= end) {
            val size = readIntBE(data, pos)
            val type = String(data, pos + 4, 4, latin1)
            if (size < 8 || pos + size > end) break
            if (type == "data" && size > 16) {
                val flags = readIntBE(data, pos + 8) and 0x00FFFFFF
                val valueStart = pos + 16
                val valueLen = size - 16
                when (atom) {
                    "covr" -> if (out.artworkBytes == null) out.artworkBytes = data.copyOfRange(valueStart, valueStart + valueLen)
                    "trkn" -> if (valueLen >= 4) {
                        val track = ((data[valueStart + 2].toInt() and 0xFF) shl 8) or (data[valueStart + 3].toInt() and 0xFF)
                        if (track > 0) {
                            val total = if (valueLen >= 6) {
                                ((data[valueStart + 4].toInt() and 0xFF) shl 8) or (data[valueStart + 5].toInt() and 0xFF)
                            } else 0
                            val str = if (total > 0) "$track/$total" else "$track"
                            out.trackNumber = str
                            out.addRaw("trkn", str)
                        }
                    }
                    else -> if (flags == 1 || flags == 0) {
                        val text = String(data, valueStart, valueLen, utf8).trim()
                        if (text.isNotEmpty()) {
                            out.addRaw(atom, if (atom == "©lyr" && text.length > 160) text.take(160) + "…" else text)
                            when (atom) {
                                "©nam" -> if (out.title.isEmpty()) out.title = text
                                "©ART" -> if (out.artist.isEmpty()) out.artist = text
                                "©alb" -> if (out.album.isEmpty()) out.album = text
                                "aART" -> if (out.albumArtist.isEmpty()) out.albumArtist = text
                                "©day" -> if (out.year.isEmpty()) out.year = text
                                "©gen" -> if (out.genre.isEmpty()) out.genre = text
                                "©wrt" -> if (out.composer.isEmpty()) out.composer = text
                                "©cmt" -> if (out.comment.isEmpty()) out.comment = text
                                "©lyr" -> if (out.embeddedLyrics.isNullOrBlank()) {
                                    out.embeddedLyrics = text
                                    out.embeddedLyricsSource = "MP4 ©lyr"
                                }
                            }
                        }
                    }
                }
            }
            pos += size
        }
    }

    private fun parseMp4Freeform(data: ByteArray, start: Int, end: Int, out: ParsedContainerTags) {
        var pos = start
        var name = ""
        var value = ""
        while (pos + 8 <= end) {
            val size = readIntBE(data, pos)
            val type = String(data, pos + 4, 4, latin1)
            if (size < 8 || pos + size > end) break
            if (type == "name" && size > 12) {
                name = String(data, pos + 12, size - 12, utf8).trim()
            } else if (type == "data" && size > 16) {
                value = String(data, pos + 16, size - 16, utf8).trim()
            }
            pos += size
        }
        if (name.isNotEmpty() && value.isNotEmpty()) {
            out.addRaw("----:$name", if (value.length > 160) value.take(160) + "…" else value)
            if (out.embeddedLyrics.isNullOrBlank() && name.uppercase().contains("LYRIC")) {
                out.embeddedLyrics = value
                out.embeddedLyricsSource = "MP4 $name"
            }
        }
    }
    // endregion

    // region WAV / RIFF
    private fun parseWav(input: InputStream, out: ParsedContainerTags) {
        val hdr = ByteArray(12)
        if (!readFully(input, hdr)) return
        if (String(hdr, 8, 4, latin1) != "WAVE") return
        var dataBytes = 0L
        var byteRate = 0L
        var chunks = 0
        while (chunks < 16) {
            val ch = ByteArray(8)
            if (!readFully(input, ch)) break
            val id = String(ch, 0, 4, latin1)
            val size = readIntLE(ch, 4).toLong() and 0xFFFFFFFFL
            chunks++
            when (id) {
                "fmt " -> {
                    val fmt = ByteArray(size.coerceAtMost(64).toInt())
                    if (!readFully(input, fmt)) break
                    if (fmt.size >= 16) {
                        out.channelCount = ((fmt[3].toInt() and 0xFF) shl 8) or (fmt[2].toInt() and 0xFF)
                        out.sampleRateHz = readIntLE(fmt, 4)
                        byteRate = readIntLE(fmt, 8).toLong() and 0xFFFFFFFFL
                        out.bitDepth = ((fmt[15].toInt() and 0xFF) shl 8) or (fmt[14].toInt() and 0xFF)
                        out.bitrateBps = byteRate * 8L
                    }
                    val remaining = size - fmt.size
                    if (remaining > 0) skipFully(input, remaining)
                }
                "data" -> {
                    dataBytes = size
                    if (byteRate > 0) out.durationMs = (dataBytes * 1000L) / byteRate
                    break
                }
                else -> {
                    val padded = size + (size and 1L)
                    if (!skipFully(input, padded)) break
                }
            }
        }
    }
    // endregion

    // region Helpers
    private fun readSyncsafeInt(buf: ByteArray, off: Int): Int =
        ((buf[off].toInt() and 0x7F) shl 21) or
            ((buf[off + 1].toInt() and 0x7F) shl 14) or
            ((buf[off + 2].toInt() and 0x7F) shl 7) or
            (buf[off + 3].toInt() and 0x7F)

    private fun readIntBE(buf: ByteArray, off: Int): Int =
        ((buf[off].toInt() and 0xFF) shl 24) or
            ((buf[off + 1].toInt() and 0xFF) shl 16) or
            ((buf[off + 2].toInt() and 0xFF) shl 8) or
            (buf[off + 3].toInt() and 0xFF)

    private fun readLongBE(buf: ByteArray, off: Int): Long =
        ((readIntBE(buf, off).toLong() and 0xFFFFFFFFL) shl 32) or
            (readIntBE(buf, off + 4).toLong() and 0xFFFFFFFFL)

    private fun readIntLE(buf: ByteArray, off: Int): Int =
        (buf[off].toInt() and 0xFF) or
            ((buf[off + 1].toInt() and 0xFF) shl 8) or
            ((buf[off + 2].toInt() and 0xFF) shl 16) or
            ((buf[off + 3].toInt() and 0xFF) shl 24)

    private fun removeUnsync(data: ByteArray): ByteArray {
        val out = ByteArray(data.size)
        var j = 0
        var i = 0
        while (i < data.size) {
            out[j++] = data[i]
            if (data[i] == 0xFF.toByte() && i + 1 < data.size && data[i + 1] == 0x00.toByte()) {
                i++
            }
            i++
        }
        return out.copyOf(j)
    }

    private fun terminatorLength(encoding: Int): Int = if (encoding == 1 || encoding == 2) 2 else 1

    private fun findTerminator(buf: ByteArray, start: Int, encoding: Int): Int {
        if (encoding == 1 || encoding == 2) {
            var i = start
            while (i + 1 < buf.size) {
                if (buf[i] == 0.toByte() && buf[i + 1] == 0.toByte()) return i
                i += 2
            }
            return -1
        }
        for (i in start until buf.size) {
            if (buf[i] == 0.toByte()) return i
        }
        return -1
    }

    private fun splitEncodedPair(payload: ByteArray, start: Int, encoding: Int): Pair<String, String> {
        val termEnd = findTerminator(payload, start, encoding)
        if (termEnd < 0) return "" to decodeId3String(payload, start, payload.size - start, encoding)
        val first = decodeId3String(payload, start, termEnd - start, encoding)
        val secondStart = termEnd + terminatorLength(encoding)
        val second = if (secondStart < payload.size) {
            decodeId3String(payload, secondStart, payload.size - secondStart, encoding)
        } else ""
        return first to second
    }

    private fun decodeId3String(buf: ByteArray, offset: Int, length: Int, encoding: Int): String {
        if (length <= 0 || offset >= buf.size) return ""
        val safeLen = length.coerceAtMost(buf.size - offset)
        return when (encoding) {
            0 -> LegacyTagTextRepair.repairLatin1DecodedGbkText(String(buf, offset, safeLen, latin1))
            1 -> {
                if (safeLen >= 2 && buf[offset] == 0xFF.toByte() && buf[offset + 1] == 0xFE.toByte()) {
                    String(buf, offset + 2, safeLen - 2, utf16Le)
                } else if (safeLen >= 2 && buf[offset] == 0xFE.toByte() && buf[offset + 1] == 0xFF.toByte()) {
                    String(buf, offset + 2, safeLen - 2, utf16Be)
                } else {
                    String(buf, offset, safeLen, utf16Le)
                }
            }
            2 -> String(buf, offset, safeLen, utf16Be)
            3 -> String(buf, offset, safeLen, utf8)
            else -> String(buf, offset, safeLen, utf8)
        }.trimEnd('\u0000')
    }

    private fun indexOfAscii(data: ByteArray, needle: String): Int {
        val pat = needle.toByteArray(latin1)
        outer@ for (i in 0..(data.size - pat.size)) {
            for (j in pat.indices) {
                if (data[i + j] != pat[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun readUpTo(input: InputStream, buf: ByteArray, maxLen: Int): Int {
        var total = 0
        while (total < maxLen) {
            val n = input.read(buf, total, maxLen - total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun readFully(input: InputStream, buf: ByteArray): Boolean = readUpTo(input, buf, buf.size) == buf.size

    private fun skipFully(input: InputStream, count: Long): Boolean {
        var remaining = count
        val scratch = ByteArray(4096)
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val read = input.read(scratch, 0, remaining.coerceAtMost(scratch.size.toLong()).toInt())
                if (read < 0) return false
                remaining -= read
            }
        }
        return true
    }
    // endregion
}
