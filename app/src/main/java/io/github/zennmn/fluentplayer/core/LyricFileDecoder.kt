package io.github.zennmn.fluentplayer.core

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater

/**
 * Port of Folia's `lyricFileDecoding.ts` and `krcDecrypt.ts`.
 *
 * - Decrypts Kugou `.krc` ("krc1" header + 16-byte XOR key + zlib deflate).
 * - Decodes text with BOM -> strict UTF-8 -> GB18030 -> UTF-8 fallback.
 * - Normalizes CRLF / CR line endings to LF.
 */
object LyricFileDecoder {
    private val KRC_MAGIC = byteArrayOf(0x6B, 0x72, 0x63, 0x31) // "krc1"
    private val KRC_KEY = intArrayOf(
        64, 71, 97, 119, 94, 50, 116, 71, 81, 54, 49, 45, 206, 210, 110, 105,
    )
    private val gb18030Charset: Charset? = runCatching { Charset.forName("GB18030") }.getOrNull()
    private val crlfRegex = Regex("\\r\\n?")

    fun isEncryptedKrc(bytes: ByteArray): Boolean =
        bytes.size >= KRC_MAGIC.size &&
            bytes[0] == KRC_MAGIC[0] &&
            bytes[1] == KRC_MAGIC[1] &&
            bytes[2] == KRC_MAGIC[2] &&
            bytes[3] == KRC_MAGIC[3]

    fun decryptKrc(bytes: ByteArray): String {
        if (bytes.size <= 4) throw IllegalArgumentException("Invalid KRC data: too short")
        val payloadLen = bytes.size - 4
        val xored = ByteArray(payloadLen) { i ->
            ((bytes[i + 4].toInt() and 0xFF) xor KRC_KEY[i % KRC_KEY.size]).toByte()
        }
        return inflateZlibToUtf8(xored)
    }

    fun decodeLyricBytes(bytes: ByteArray): String {
        val raw = if (isEncryptedKrc(bytes)) decryptKrc(bytes) else decodeLyricText(bytes)
        return crlfRegex.replace(raw, "\n")
    }

    fun decodeLyricText(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }

        // Strict UTF-8 first
        try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            return decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            // Fall through to GB18030 for legacy Chinese LRC files
        }

        gb18030Charset?.let { charset ->
            runCatching { return String(bytes, charset) }
        }
        return String(bytes, StandardCharsets.UTF_8)
    }

    internal fun inflateZlibToUtf8(compressed: ByteArray): String {
        val inflater = Inflater()
        inflater.setInput(compressed)
        val out = ByteArrayOutputStream(compressed.size * 3)
        val buf = ByteArray(4096)
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count > 0) {
                    out.write(buf, 0, count)
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    break
                }
            }
        } catch (e: Exception) {
            if (out.size() == 0) throw e
        } finally {
            inflater.end()
        }
        return String(out.toByteArray(), StandardCharsets.UTF_8)
    }
}
