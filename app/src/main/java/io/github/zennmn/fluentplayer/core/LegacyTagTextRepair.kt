package io.github.zennmn.fluentplayer.core

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Port of Folia's `src/utils/legacyTagTextRepair.ts`.
 *
 * Old Chinese rippers wrote GBK bytes into ID3v1 tags and ID3v2 frames declaring ISO-8859-1.
 * Decoders reading those bytes as Latin-1 turn "该死的温柔" into "¸ÃËÀµÄÎÂÈá".
 * Real Latin-1 text (e.g. "Björk", "Café") survives untouched thanks to strict GB2312 pair gating.
 */
object LegacyTagTextRepair {
    private const val GB2312_BYTE_MIN = 0xA1
    private const val GB2312_BYTE_MAX = 0xFE
    private val cjkTextRegex = Regex("[\\u3000-\\u303F\\u3040-\\u30FF\\u3400-\\u9FFF\\uF900-\\uFAFF\\uFF00-\\uFFEF]")
    private val gbkCharset: Charset? = runCatching { Charset.forName("GBK") }.getOrNull()

    private fun isGb2312Byte(code: Int): Boolean = code in GB2312_BYTE_MIN..GB2312_BYTE_MAX

    fun repairLatin1DecodedGbkText(text: String): String {
        if (text.isEmpty()) return text
        var hasHighByte = false
        var i = 0
        while (i < text.length) {
            val code = text[i].code
            if (code < 0x80) {
                i++
                continue
            }
            if (code > 0xFF) return text
            val nextCode = text.getOrNull(i + 1)?.code ?: return text
            if (!isGb2312Byte(code) || !isGb2312Byte(nextCode)) return text
            hasHighByte = true
            i += 2
        }
        if (!hasHighByte) return text

        val charset = gbkCharset ?: return text
        val bytes = ByteArray(text.length) { idx -> text[idx].code.toByte() }
        return try {
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val decoded = decoder.decode(ByteBuffer.wrap(bytes)).toString()
            if (cjkTextRegex.containsMatchIn(decoded)) decoded else text
        } catch (_: Exception) {
            text
        }
    }

    fun isLegacyId3Container(containerFormat: String, fileName: String, mimeType: String): Boolean {
        if (containerFormat.contains("ID3", ignoreCase = true) || containerFormat.contains("MP3", ignoreCase = true)) {
            return true
        }
        return fileName.endsWith(".mp3", ignoreCase = true) || mimeType.contains("mpeg", ignoreCase = true)
    }
}
