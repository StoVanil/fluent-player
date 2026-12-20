package io.github.zennmn.fluentplayer.core

import io.github.zennmn.lyrickt.LyricLine
import io.github.zennmn.lyrickt.LyricSong
import io.github.zennmn.lyrickt.LyricToken
import io.github.zennmn.lyrickt.LyricVoice
import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.math.max

/**
 * Pure-Kotlin port of Folia's `src/services/onlineMusic/qq/qrcDecrypt.ts`,
 * plus XML QRC and Kugou KRC word-by-word lyric parsers producing [LyricSong].
 */
object QrcDecryptor {
    private val SBOX: Array<IntArray> = arrayOf(
        intArrayOf(
            14, 4, 13, 1, 2, 15, 11, 8, 3, 10, 6, 12, 5, 9, 0, 7,
            0, 15, 7, 4, 14, 2, 13, 1, 10, 6, 12, 11, 9, 5, 3, 8,
            4, 1, 14, 8, 13, 6, 2, 11, 15, 12, 9, 7, 3, 10, 5, 0,
            15, 12, 8, 2, 4, 9, 1, 7, 5, 11, 3, 14, 10, 0, 6, 13,
        ),
        intArrayOf(
            15, 1, 8, 14, 6, 11, 3, 4, 9, 7, 2, 13, 12, 0, 5, 10,
            3, 13, 4, 7, 15, 2, 8, 15, 12, 0, 1, 10, 6, 9, 11, 5,
            0, 14, 7, 11, 10, 4, 13, 1, 5, 8, 12, 6, 9, 3, 2, 15,
            13, 8, 10, 1, 3, 15, 4, 2, 11, 6, 7, 12, 0, 5, 14, 9,
        ),
        intArrayOf(
            10, 0, 9, 14, 6, 3, 15, 5, 1, 13, 12, 7, 11, 4, 2, 8,
            13, 7, 0, 9, 3, 4, 6, 10, 2, 8, 5, 14, 12, 11, 15, 1,
            13, 6, 4, 9, 8, 15, 3, 0, 11, 1, 2, 12, 5, 10, 14, 7,
            1, 10, 13, 0, 6, 9, 8, 7, 4, 15, 14, 3, 11, 5, 2, 12,
        ),
        intArrayOf(
            7, 13, 14, 3, 0, 6, 9, 10, 1, 2, 8, 5, 11, 12, 4, 15,
            13, 8, 11, 5, 6, 15, 0, 3, 4, 7, 2, 12, 1, 10, 14, 9,
            10, 6, 9, 0, 12, 11, 7, 13, 15, 1, 3, 14, 5, 2, 8, 4,
            3, 15, 0, 6, 10, 10, 13, 8, 9, 4, 5, 11, 12, 7, 2, 14,
        ),
        intArrayOf(
            2, 12, 4, 1, 7, 10, 11, 6, 8, 5, 3, 15, 13, 0, 14, 9,
            14, 11, 2, 12, 4, 7, 13, 1, 5, 0, 15, 10, 3, 9, 8, 6,
            4, 2, 1, 11, 10, 13, 7, 8, 15, 9, 12, 5, 6, 3, 0, 14,
            11, 8, 12, 7, 1, 14, 2, 13, 6, 15, 0, 9, 10, 4, 5, 3,
        ),
        intArrayOf(
            12, 1, 10, 15, 9, 2, 6, 8, 0, 13, 3, 4, 14, 7, 5, 11,
            10, 15, 4, 2, 7, 12, 9, 5, 6, 1, 13, 14, 0, 11, 3, 8,
            9, 14, 15, 5, 2, 8, 12, 3, 7, 0, 4, 10, 1, 13, 11, 6,
            4, 3, 2, 12, 9, 5, 15, 10, 11, 14, 1, 7, 6, 0, 8, 13,
        ),
        intArrayOf(
            4, 11, 2, 14, 15, 0, 8, 13, 3, 12, 9, 7, 5, 10, 6, 1,
            13, 0, 11, 7, 4, 9, 1, 10, 14, 3, 5, 12, 2, 15, 8, 6,
            1, 4, 11, 13, 12, 3, 7, 14, 10, 15, 6, 8, 0, 5, 9, 2,
            6, 11, 13, 8, 1, 4, 10, 7, 9, 5, 0, 15, 14, 2, 3, 12,
        ),
        intArrayOf(
            13, 2, 8, 4, 6, 15, 11, 1, 10, 9, 3, 14, 5, 0, 12, 7,
            1, 15, 13, 8, 10, 3, 7, 4, 12, 5, 6, 11, 0, 14, 9, 2,
            7, 11, 4, 1, 9, 12, 14, 2, 0, 6, 10, 13, 15, 3, 5, 8,
            2, 1, 14, 7, 4, 10, 8, 13, 15, 12, 9, 0, 3, 5, 6, 11,
        ),
    )

    private val KEY_RND_SHIFT = intArrayOf(1, 1, 2, 2, 2, 2, 2, 2, 1, 2, 2, 2, 2, 2, 2, 1)
    private val KEY_PERM_C = intArrayOf(
        56, 48, 40, 32, 24, 16, 8, 0, 57, 49, 41, 33, 25, 17, 9, 1, 58, 50, 42, 34, 26, 18, 10, 2, 59, 51, 43, 35,
    )
    private val KEY_PERM_D = intArrayOf(
        62, 54, 46, 38, 30, 22, 14, 6, 61, 53, 45, 37, 29, 21, 13, 5, 60, 52, 44, 36, 28, 20, 12, 4, 27, 19, 11, 3,
    )
    private val KEY_COMPRESSION = intArrayOf(
        13, 16, 10, 23, 0, 4, 2, 27, 14, 5, 20, 9, 22, 18, 11, 3, 25, 7, 15, 6, 26, 19, 12, 1,
        40, 51, 30, 36, 46, 54, 29, 39, 50, 44, 32, 47, 43, 48, 38, 55, 33, 52, 45, 41, 49, 35, 28, 31,
    )
    private val QRC_KEY = "!@#)(*$%123ZXC!@!@#)(NHL".toByteArray(StandardCharsets.US_ASCII)

    private fun bitnum(a: ByteArray, b: Int, c: Int): Int {
        val index = (b / 32) * 4 + 3 - ((b % 32) / 8)
        val shift = 7 - (b % 8)
        return (((a[index].toInt() and 0xFF) ushr shift) and 1) shl c
    }

    private fun bitnumIntr(a: Int, b: Int, c: Int): Int = ((a ushr (31 - b)) and 1) shl c

    private fun bitnumIntl(a: Int, b: Int, c: Int): Int = ((a shl b) and Int.MIN_VALUE) ushr c

    private fun sboxBit(a: Int): Int = (a and 32) or ((a and 31) ushr 1) or ((a and 1) shl 4)

    private fun initialPermutation(input: ByteArray): Pair<Int, Int> {
        val s0 = bitnum(input, 57, 31) or bitnum(input, 49, 30) or bitnum(input, 41, 29) or bitnum(input, 33, 28) or
            bitnum(input, 25, 27) or bitnum(input, 17, 26) or bitnum(input, 9, 25) or bitnum(input, 1, 24) or
            bitnum(input, 59, 23) or bitnum(input, 51, 22) or bitnum(input, 43, 21) or bitnum(input, 35, 20) or
            bitnum(input, 27, 19) or bitnum(input, 19, 18) or bitnum(input, 11, 17) or bitnum(input, 3, 16) or
            bitnum(input, 61, 15) or bitnum(input, 53, 14) or bitnum(input, 45, 13) or bitnum(input, 37, 12) or
            bitnum(input, 29, 11) or bitnum(input, 21, 10) or bitnum(input, 13, 9) or bitnum(input, 5, 8) or
            bitnum(input, 63, 7) or bitnum(input, 55, 6) or bitnum(input, 47, 5) or bitnum(input, 39, 4) or
            bitnum(input, 31, 3) or bitnum(input, 23, 2) or bitnum(input, 15, 1) or bitnum(input, 7, 0)

        val s1 = bitnum(input, 56, 31) or bitnum(input, 48, 30) or bitnum(input, 40, 29) or bitnum(input, 32, 28) or
            bitnum(input, 24, 27) or bitnum(input, 16, 26) or bitnum(input, 8, 25) or bitnum(input, 0, 24) or
            bitnum(input, 58, 23) or bitnum(input, 50, 22) or bitnum(input, 42, 21) or bitnum(input, 34, 20) or
            bitnum(input, 26, 19) or bitnum(input, 18, 18) or bitnum(input, 10, 17) or bitnum(input, 2, 16) or
            bitnum(input, 60, 15) or bitnum(input, 52, 14) or bitnum(input, 44, 13) or bitnum(input, 36, 12) or
            bitnum(input, 28, 11) or bitnum(input, 20, 10) or bitnum(input, 12, 9) or bitnum(input, 4, 8) or
            bitnum(input, 62, 7) or bitnum(input, 54, 6) or bitnum(input, 46, 5) or bitnum(input, 38, 4) or
            bitnum(input, 30, 3) or bitnum(input, 22, 2) or bitnum(input, 14, 1) or bitnum(input, 6, 0)

        return s0 to s1
    }

    private fun inversePermutation(s0: Int, s1: Int): ByteArray {
        val data = ByteArray(8)
        data[3] = (bitnumIntr(s1, 7, 7) or bitnumIntr(s0, 7, 6) or bitnumIntr(s1, 15, 5) or
            bitnumIntr(s0, 15, 4) or bitnumIntr(s1, 23, 3) or bitnumIntr(s0, 23, 2) or
            bitnumIntr(s1, 31, 1) or bitnumIntr(s0, 31, 0)).toByte()
        data[2] = (bitnumIntr(s1, 6, 7) or bitnumIntr(s0, 6, 6) or bitnumIntr(s1, 14, 5) or
            bitnumIntr(s0, 14, 4) or bitnumIntr(s1, 22, 3) or bitnumIntr(s0, 22, 2) or
            bitnumIntr(s1, 30, 1) or bitnumIntr(s0, 30, 0)).toByte()
        data[1] = (bitnumIntr(s1, 5, 7) or bitnumIntr(s0, 5, 6) or bitnumIntr(s1, 13, 5) or
            bitnumIntr(s0, 13, 4) or bitnumIntr(s1, 21, 3) or bitnumIntr(s0, 21, 2) or
            bitnumIntr(s1, 29, 1) or bitnumIntr(s0, 29, 0)).toByte()
        data[0] = (bitnumIntr(s1, 4, 7) or bitnumIntr(s0, 4, 6) or bitnumIntr(s1, 12, 5) or
            bitnumIntr(s0, 12, 4) or bitnumIntr(s1, 20, 3) or bitnumIntr(s0, 20, 2) or
            bitnumIntr(s1, 28, 1) or bitnumIntr(s0, 28, 0)).toByte()
        data[7] = (bitnumIntr(s1, 3, 7) or bitnumIntr(s0, 3, 6) or bitnumIntr(s1, 11, 5) or
            bitnumIntr(s0, 11, 4) or bitnumIntr(s1, 19, 3) or bitnumIntr(s0, 19, 2) or
            bitnumIntr(s1, 27, 1) or bitnumIntr(s0, 27, 0)).toByte()
        data[6] = (bitnumIntr(s1, 2, 7) or bitnumIntr(s0, 2, 6) or bitnumIntr(s1, 10, 5) or
            bitnumIntr(s0, 10, 4) or bitnumIntr(s1, 18, 3) or bitnumIntr(s0, 18, 2) or
            bitnumIntr(s1, 26, 1) or bitnumIntr(s0, 26, 0)).toByte()
        data[5] = (bitnumIntr(s1, 1, 7) or bitnumIntr(s0, 1, 6) or bitnumIntr(s1, 9, 5) or
            bitnumIntr(s0, 9, 4) or bitnumIntr(s1, 17, 3) or bitnumIntr(s0, 17, 2) or
            bitnumIntr(s1, 25, 1) or bitnumIntr(s0, 25, 0)).toByte()
        data[4] = (bitnumIntr(s1, 0, 7) or bitnumIntr(s0, 0, 6) or bitnumIntr(s1, 8, 5) or
            bitnumIntr(s0, 8, 4) or bitnumIntr(s1, 16, 3) or bitnumIntr(s0, 16, 2) or
            bitnumIntr(s1, 24, 1) or bitnumIntr(s0, 24, 0)).toByte()
        return data
    }

    private fun f(state: Int, key: IntArray): Int {
        val t1 = bitnumIntl(state, 31, 0) or
            ((state and 0xF0000000.toInt()) ushr 1) or
            bitnumIntl(state, 4, 5) or
            bitnumIntl(state, 3, 6) or
            ((state and 0x0F000000) ushr 3) or
            bitnumIntl(state, 8, 11) or
            bitnumIntl(state, 7, 12) or
            ((state and 0x00F00000) ushr 5) or
            bitnumIntl(state, 12, 17) or
            bitnumIntl(state, 11, 18) or
            ((state and 0x000F0000) ushr 7) or
            bitnumIntl(state, 16, 23)

        val t2 = bitnumIntl(state, 15, 0) or
            ((state and 0x0000F000) shl 15) or
            bitnumIntl(state, 20, 5) or
            bitnumIntl(state, 19, 6) or
            ((state and 0x00000F00) shl 13) or
            bitnumIntl(state, 24, 11) or
            bitnumIntl(state, 23, 12) or
            ((state and 0x000000F0) shl 11) or
            bitnumIntl(state, 28, 17) or
            bitnumIntl(state, 27, 18) or
            ((state and 0x0000000F) shl 9) or
            bitnumIntl(state, 0, 23)

        val x0 = ((t1 ushr 24) and 0xFF) xor key[0]
        val x1 = ((t1 ushr 16) and 0xFF) xor key[1]
        val x2 = ((t1 ushr 8) and 0xFF) xor key[2]
        val x3 = ((t2 ushr 24) and 0xFF) xor key[3]
        val x4 = ((t2 ushr 16) and 0xFF) xor key[4]
        val x5 = ((t2 ushr 8) and 0xFF) xor key[5]

        val outState = (SBOX[0][sboxBit(x0 ushr 2)] shl 28) or
            (SBOX[1][sboxBit(((x0 and 0x03) shl 4) or (x1 ushr 4))] shl 24) or
            (SBOX[2][sboxBit(((x1 and 0x0F) shl 2) or (x2 ushr 6))] shl 20) or
            (SBOX[3][sboxBit(x2 and 0x3F)] shl 16) or
            (SBOX[4][sboxBit(x3 ushr 2)] shl 12) or
            (SBOX[5][sboxBit(((x3 and 0x03) shl 4) or (x4 ushr 4))] shl 8) or
            (SBOX[6][sboxBit(((x4 and 0x0F) shl 2) or (x5 ushr 6))] shl 4) or
            SBOX[7][sboxBit(x5 and 0x3F)]

        return bitnumIntl(outState, 15, 0) or bitnumIntl(outState, 6, 1) or bitnumIntl(outState, 19, 2) or
            bitnumIntl(outState, 20, 3) or bitnumIntl(outState, 28, 4) or bitnumIntl(outState, 11, 5) or
            bitnumIntl(outState, 27, 6) or bitnumIntl(outState, 16, 7) or bitnumIntl(outState, 0, 8) or
            bitnumIntl(outState, 14, 9) or bitnumIntl(outState, 22, 10) or bitnumIntl(outState, 25, 11) or
            bitnumIntl(outState, 4, 12) or bitnumIntl(outState, 17, 13) or bitnumIntl(outState, 30, 14) or
            bitnumIntl(outState, 9, 15) or bitnumIntl(outState, 1, 16) or bitnumIntl(outState, 7, 17) or
            bitnumIntl(outState, 23, 18) or bitnumIntl(outState, 13, 19) or bitnumIntl(outState, 31, 20) or
            bitnumIntl(outState, 26, 21) or bitnumIntl(outState, 2, 22) or bitnumIntl(outState, 8, 23) or
            bitnumIntl(outState, 18, 24) or bitnumIntl(outState, 12, 25) or bitnumIntl(outState, 29, 26) or
            bitnumIntl(outState, 5, 27) or bitnumIntl(outState, 21, 28) or bitnumIntl(outState, 10, 29) or
            bitnumIntl(outState, 3, 30) or bitnumIntl(outState, 24, 31)
    }

    private fun cryptBlock(input: ByteArray, schedule: Array<IntArray>): ByteArray {
        var (s0, s1) = initialPermutation(input)
        for (idx in 0 until 15) {
            val prevS1 = s1
            s1 = f(s1, schedule[idx]) xor s0
            s0 = prevS1
        }
        s0 = f(s1, schedule[15]) xor s0
        return inversePermutation(s0, s1)
    }

    private fun keySchedule(key: ByteArray, mode: Int): Array<IntArray> {
        val schedule = Array(16) { IntArray(6) }
        var c = 0
        for (i in 0 until 28) c = c or bitnum(key, KEY_PERM_C[i], 31 - i)
        var d = 0
        for (i in 0 until 28) d = d or bitnum(key, KEY_PERM_D[i], 31 - i)

        for (i in 0 until 16) {
            val sh = KEY_RND_SHIFT[i]
            c = ((c shl sh) or (c ushr (28 - sh))) and 0xFFFFFFF0.toInt()
            d = ((d shl sh) or (d ushr (28 - sh))) and 0xFFFFFFF0.toInt()
            val toGen = if (mode == 0) 15 - i else i
            for (j in 0 until 24) {
                schedule[toGen][j / 8] = schedule[toGen][j / 8] or bitnumIntr(c, KEY_COMPRESSION[j], 7 - (j % 8))
            }
            for (j in 24 until 48) {
                schedule[toGen][j / 8] = schedule[toGen][j / 8] or bitnumIntr(d, KEY_COMPRESSION[j] - 27, 7 - (j % 8))
            }
        }
        return schedule
    }

    private fun tripleDesKeySetup(key: ByteArray, mode: Int): Array<Array<IntArray>> {
        val k0 = key.copyOfRange(0, 8)
        val k8 = key.copyOfRange(8, 16)
        val k16 = key.copyOfRange(16, 24)
        return if (mode == 1) {
            arrayOf(keySchedule(k0, 1), keySchedule(k8, 0), keySchedule(k16, 1))
        } else {
            arrayOf(keySchedule(k16, 0), keySchedule(k8, 1), keySchedule(k0, 0))
        }
    }

    internal fun tripleDesTransform(bytes: ByteArray, encrypt: Boolean): ByteArray {
        val schedule = tripleDesKeySetup(QRC_KEY, if (encrypt) 1 else 0)
        val out = ByteArray(bytes.size)
        var i = 0
        while (i < bytes.size) {
            val len = minOf(8, bytes.size - i)
            val block = ByteArray(8)
            System.arraycopy(bytes, i, block, 0, len)
            var temp = block
            for (s in schedule) temp = cryptBlock(temp, s)
            System.arraycopy(temp, 0, out, i, len)
            i += 8
        }
        return out
    }

    fun decryptHex(encryptedHex: String): String {
        val clean = encryptedHex.trim()
        if (clean.isEmpty() || clean.length % 2 != 0) {
            throw IllegalArgumentException("Invalid QRC hex payload")
        }
        val raw = ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return decryptBytes(raw)
    }

    fun decryptBytes(encryptedBytes: ByteArray): String {
        if (encryptedBytes.isEmpty()) throw IllegalArgumentException("No QRC data to decrypt")
        val decrypted = tripleDesTransform(encryptedBytes, encrypt = false)
        return LyricFileDecoder.inflateZlibToUtf8(decrypted)
    }

    private val lyricContentAttrRegex = Regex("LyricContent\\s*=\\s*([\"'])", RegexOption.IGNORE_CASE)
    private val entityRegex = Regex("&(?:amp|lt|gt|quot|apos|#[0-9]+|#x[0-9a-f]+);", RegexOption.IGNORE_CASE)
    private val qrcRowRegex = Regex("^\\[(\\d+),(\\d+)](.*)$")
    private val qrcWordRegex = Regex("([^()]*?)\\((\\d+),(\\d+)\\)")
    private val krcWordRegex = Regex("<(\\d+),(\\d+),\\d+>([^<]*)")
    private val lrcLineSplitRegex = Regex("\\r?\\n")

    internal fun extractLyricContent(raw: String): String {
        val m = lyricContentAttrRegex.find(raw) ?: return raw
        val quote = m.groupValues[1][0]
        val start = m.range.last + 1
        val end = raw.lastIndexOf(quote)
        val extracted = if (end > start) raw.substring(start, end) else raw.substring(start)
        return decodeXmlEntities(extracted)
    }

    private fun decodeXmlEntities(text: String): String = entityRegex.replace(text) { m ->
        val name = m.value.substring(1, m.value.lastIndex).lowercase()
        when (name) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            else -> {
                val hex = name.startsWith("#x")
                val cp = name.substring(if (hex) 2 else 1).toIntOrNull(if (hex) 16 else 10)
                if (cp != null && cp in 0..0x10FFFF && cp !in 0xD800..0xDFFF) String(Character.toChars(cp)) else m.value
            }
        }
    }

    fun looksLikeQrc(text: String): Boolean {
        val body = extractLyricContent(text)
        return body.contains('(') && body.contains(')') &&
            Regex("\\[\\d+,\\d+].*\\(\\d+,\\d+\\)").containsMatchIn(body)
    }

    fun looksLikeKrc(text: String): Boolean =
        Regex("\\[\\d+,\\d+].*<\\d+,\\d+,\\d+>").containsMatchIn(text)

    fun parseQrc(
        qrcRaw: String,
        translationLrc: String = "",
        romanizationQrc: String = "",
        fallbackDurationMs: Long = 0L,
    ): LyricSong {
        val content = extractLyricContent(qrcRaw)
        val transMap = parseOptionalTranslationLines(translationLrc)
        val romaMap = parseOptionalRomanizationLines(romanizationQrc)

        val lines = ArrayList<LyricLine>()
        for (rawLine in content.split(lrcLineSplitRegex)) {
            val trimmed = rawLine.trim()
            val rowMatch = qrcRowRegex.matchEntire(trimmed) ?: continue
            val lineStart = rowMatch.groupValues[1].toLongOrNull() ?: continue
            val lineDur = rowMatch.groupValues[2].toLongOrNull() ?: 0L
            val body = rowMatch.groupValues[3]

            val tokens = ArrayList<LyricToken>()
            for (wm in qrcWordRegex.findAll(body)) {
                val rawText = wm.groupValues[1]
                val wStart = wm.groupValues[2].toLongOrNull() ?: lineStart
                val wDur = wm.groupValues[3].toLongOrNull() ?: 0L
                val clean = rawText.trimEnd()
                if (clean.isEmpty() || clean == "//") continue
                val hasTrailingSpace = rawText.length > clean.length
                val cleanNoLead = clean.trimStart()
                if (clean.length > cleanNoLead.length && tokens.isNotEmpty()) {
                    val prev = tokens.last()
                    tokens[tokens.lastIndex] = prev.copy(spaceAfter = true)
                }
                tokens += LyricToken(
                    begin = wStart,
                    end = wStart + max(wDur, 0L),
                    text = cleanNoLead,
                    spaceAfter = hasTrailingSpace,
                )
            }
            if (tokens.isEmpty()) continue
            val plain = tokens.joinToString("") { if (it.spaceAfter) "${it.text} " else it.text }.trim()
            val lineEnd = max(lineStart + lineDur, tokens.maxOf { it.end })
            val translation = findClosestText(transMap, lineStart)
            val pronunciation = findClosestText(romaMap, lineStart)

            lines += LyricLine(
                begin = lineStart,
                end = max(lineEnd, lineStart + 100L),
                main = LyricVoice(
                    text = plain,
                    tokens = tokens,
                    translation = translation,
                    pronunciation = pronunciation,
                ),
            )
        }

        val sorted = lines.sortedBy { it.begin }
        val duration = max(fallbackDurationMs, sorted.maxOfOrNull { it.end } ?: 0L)
        return LyricSong(timing = "Word", duration = duration, lines = sorted)
    }

    fun parseKrc(krcRaw: String, fallbackDurationMs: Long = 0L): LyricSong {
        val lines = ArrayList<LyricLine>()
        for (rawLine in krcRaw.split(lrcLineSplitRegex)) {
            val trimmed = rawLine.trim()
            val rowMatch = qrcRowRegex.matchEntire(trimmed) ?: continue
            val lineStart = rowMatch.groupValues[1].toLongOrNull() ?: continue
            val lineDur = rowMatch.groupValues[2].toLongOrNull() ?: 0L
            val body = rowMatch.groupValues[3]

            val tokens = ArrayList<LyricToken>()
            for (wm in krcWordRegex.findAll(body)) {
                val offsetMs = wm.groupValues[1].toLongOrNull() ?: 0L
                val durMs = wm.groupValues[2].toLongOrNull() ?: 0L
                val rawText = wm.groupValues[3]
                val clean = rawText.trimEnd()
                if (clean.isEmpty()) continue
                val hasTrailingSpace = rawText.length > clean.length
                val wStart = lineStart + offsetMs
                tokens += LyricToken(
                    begin = wStart,
                    end = wStart + max(durMs, 0L),
                    text = clean,
                    spaceAfter = hasTrailingSpace,
                )
            }
            if (tokens.isEmpty()) continue
            val plain = tokens.joinToString("") { if (it.spaceAfter) "${it.text} " else it.text }.trim()
            val lineEnd = max(lineStart + lineDur, tokens.maxOf { it.end })
            lines += LyricLine(
                begin = lineStart,
                end = max(lineEnd, lineStart + 100L),
                main = LyricVoice(text = plain, tokens = tokens),
            )
        }
        val sorted = lines.sortedBy { it.begin }
        val duration = max(fallbackDurationMs, sorted.maxOfOrNull { it.end } ?: 0L)
        return LyricSong(timing = "Word", duration = duration, lines = sorted)
    }

    private fun parseOptionalTranslationLines(text: String): List<Pair<Long, String>> {
        if (text.isBlank()) return emptyList()
        val (song, _) = LrcParser.parse(text)
        return song.lines
            .filter { it.main.text.isNotBlank() && it.main.text.trim() != "//" }
            .map { it.begin to it.main.text.trim() }
    }

    private fun parseOptionalRomanizationLines(text: String): List<Pair<Long, String>> {
        if (text.isBlank()) return emptyList()
        if (looksLikeQrc(text)) {
            val content = extractLyricContent(text)
            val list = ArrayList<Pair<Long, String>>()
            for (rawLine in content.split(lrcLineSplitRegex)) {
                val m = qrcRowRegex.matchEntire(rawLine.trim()) ?: continue
                val start = m.groupValues[1].toLongOrNull() ?: continue
                val plain = qrcWordRegex.findAll(m.groupValues[3]).joinToString("") { it.groupValues[1] }.trim()
                if (plain.isNotEmpty() && plain != "//") list += start to plain
            }
            return list
        }
        return parseOptionalTranslationLines(text)
    }

    private fun findClosestText(candidates: List<Pair<Long, String>>, targetMs: Long): String {
        if (candidates.isEmpty()) return ""
        var best: Pair<Long, String>? = null
        var bestDiff = 600L
        for (pair in candidates) {
            val diff = abs(pair.first - targetMs)
            if (diff <= bestDiff) {
                bestDiff = diff
                best = pair
            }
        }
        return best?.second.orEmpty()
    }
}
