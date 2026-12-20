package io.github.zennmn.fluentplayer.core.ncm

import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin QR Code matrix generator (Byte mode, ECC Level L, Versions 1..6).
 * Supports up to 134 bytes (sufficient for Netease QR login URLs ~68 bytes) with zero external deps.
 */
data class QrMatrix(
    val size: Int,
    val modules: BooleanArray,
) {
    fun get(x: Int, y: Int): Boolean = modules[y * size + x]
}

object QrCodeMatrix {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocks: Int,
        val alignmentCenters: IntArray,
    )

    // Standard QR Code ECC Level L specs for versions 1..6
    private val specs = listOf(
        VersionSpec(1, 21, 26, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 25, 44, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 70, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 100, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 37, 134, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 41, 172, 136, 18, 2, intArrayOf(6, 34)),
    )

    fun encode(text: String): QrMatrix {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        val spec = specs.firstOrNull { bytes.size + 2 <= it.dataCodewords }
            ?: throw IllegalArgumentException("QR payload too long: ${bytes.size} bytes (max 134)")

        val dataCw = buildDataCodewords(bytes, spec)
        val fullCw = appendEccAndInterleave(dataCw, spec)
        val size = spec.size
        val modules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        placeFunctionPatterns(modules, isFunction, spec)
        placeDataBits(modules, isFunction, size, fullCw)

        // Pick best mask among 0..7 using simplified penalty scoring
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules = modules
        for (mask in 0..7) {
            val candidate = modules.copyOf()
            applyMask(candidate, isFunction, size, mask)
            drawFormatBits(candidate, isFunction, size, mask)
            val p = penaltyScore(candidate, size)
            if (p < bestPenalty) {
                bestPenalty = p
                bestMask = mask
                bestModules = candidate
            }
        }
        return QrMatrix(size, bestModules)
    }

    private fun buildDataCodewords(payload: ByteArray, spec: VersionSpec): ByteArray {
        val bits = ArrayList<Int>(spec.dataCodewords * 8)
        fun push(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        // Byte mode indicator = 0100, char count = 8 bits for versions 1..9
        push(0b0100, 4)
        push(payload.size, 8)
        for (b in payload) push(b.toInt() and 0xFF, 8)
        val capacityBits = spec.dataCodewords * 8
        val terminator = minOf(4, capacityBits - bits.size)
        push(0, terminator)
        while (bits.size % 8 != 0) bits.add(0)

        val result = ByteArray(spec.dataCodewords)
        var idx = 0
        var bitPos = 0
        while (bitPos < bits.size && idx < result.size) {
            var v = 0
            for (j in 0 until 8) {
                v = (v shl 1) or bits[bitPos++]
            }
            result[idx++] = v.toByte()
        }
        var padToggle = true
        while (idx < result.size) {
            result[idx++] = (if (padToggle) 0xEC else 0x11).toByte()
            padToggle = !padToggle
        }
        return result
    }

    private fun appendEccAndInterleave(data: ByteArray, spec: VersionSpec): ByteArray {
        val blockSize = spec.dataCodewords / spec.numBlocks
        val dataBlocks = Array(spec.numBlocks) { b ->
            data.copyOfRange(b * blockSize, (b + 1) * blockSize)
        }
        val gen = rsGeneratorPoly(spec.ecCodewordsPerBlock)
        val ecBlocks = Array(spec.numBlocks) { b ->
            rsComputeRemainder(dataBlocks[b], gen)
        }
        val out = ByteArray(spec.totalCodewords)
        var pos = 0
        for (i in 0 until blockSize) {
            for (b in 0 until spec.numBlocks) out[pos++] = dataBlocks[b][i]
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (b in 0 until spec.numBlocks) out[pos++] = ecBlocks[b][i]
        }
        return out
    }

    private fun placeFunctionPatterns(modules: BooleanArray, isFunc: BooleanArray, spec: VersionSpec) {
        val n = spec.size
        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until n && y in 0 until n) {
                modules[y * n + x] = dark
                isFunc[y * n + x] = true
            }
        }
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setFunc(cx + dx, cy + dy, dist != 2 && dist != 4)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(n - 4, 3)
        drawFinder(3, n - 4)

        // Timing patterns
        for (i in 8 until n - 8) {
            val dark = i % 2 == 0
            setFunc(i, 6, dark)
            setFunc(6, i, dark)
        }

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (cy in centers) {
            for (cx in centers) {
                if ((cx == 6 && cy == 6) || (cx == 6 && cy == n - 7) || (cx == n - 7 && cy == 6)) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(cx + dx, cy + dy, dist != 1)
                    }
                }
            }
        }

        // Reserve format info strips + dark module
        for (i in 0..8) {
            if (i != 6) {
                setFunc(i, 8, false)
                setFunc(8, i, false)
            }
        }
        for (i in 0..7) {
            setFunc(n - 1 - i, 8, false)
            setFunc(8, n - 1 - i, false)
        }
        setFunc(8, n - 8, true)
    }

    private fun placeDataBits(modules: BooleanArray, isFunc: BooleanArray, n: Int, codewords: ByteArray) {
        var bitIdx = 0
        val totalBits = codewords.size * 8
        var upward = true
        var right = n - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until n) {
                val y = if (upward) n - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    val pos = y * n + x
                    if (!isFunc[pos]) {
                        val dark = if (bitIdx < totalBits) {
                            val byteVal = codewords[bitIdx ushr 3].toInt() and 0xFF
                            ((byteVal ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else false
                        modules[pos] = dark
                        bitIdx++
                    }
                }
            }
            upward = !upward
            right -= 2
        }
    }

    private fun applyMask(modules: BooleanArray, isFunc: BooleanArray, n: Int, mask: Int) {
        for (y in 0 until n) {
            for (x in 0 until n) {
                val pos = y * n + x
                if (isFunc[pos]) continue
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (y / 2 + x / 3) % 2 == 0
                    5 -> (x * y) % 2 + (x * y) % 3 == 0
                    6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
                    else -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
                }
                if (invert) modules[pos] = !modules[pos]
            }
        }
    }

    private fun drawFormatBits(modules: BooleanArray, isFunc: BooleanArray, n: Int, mask: Int) {
        // ECC Level L format indicator = 01
        val data = (0b01 shl 3) or mask
        var rem = data
        repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        val bits = ((data shl 10) or rem) xor 0x5412

        fun setBit(x: Int, y: Int, bitPos: Int) {
            modules[y * n + x] = ((bits ushr bitPos) and 1) != 0
            isFunc[y * n + x] = true
        }
        // First copy
        for (i in 0..5) setBit(8, i, i)
        setBit(8, 7, 6)
        setBit(8, 8, 7)
        setBit(7, 8, 8)
        for (i in 9 until 15) setBit(14 - i, 8, i)

        // Second copy
        for (i in 0..7) setBit(n - 1 - i, 8, i)
        for (i in 8 until 15) setBit(8, n - 15 + i, i)
        modules[(n - 8) * n + 8] = true
    }

    private fun penaltyScore(modules: BooleanArray, n: Int): Int {
        var score = 0
        for (y in 0 until n) {
            var run = 1
            var prev = modules[y * n]
            for (x in 1 until n) {
                val cur = modules[y * n + x]
                if (cur == prev) run++ else {
                    if (run >= 5) score += 3 + (run - 5)
                    prev = cur; run = 1
                }
            }
            if (run >= 5) score += 3 + (run - 5)
        }
        for (x in 0 until n) {
            var run = 1
            var prev = modules[x]
            for (y in 1 until n) {
                val cur = modules[y * n + x]
                if (cur == prev) run++ else {
                    if (run >= 5) score += 3 + (run - 5)
                    prev = cur; run = 1
                }
            }
            if (run >= 5) score += 3 + (run - 5)
        }
        return score
    }

    private fun rsGeneratorPoly(degree: Int): ByteArray {
        val result = ByteArray(degree)
        result[degree - 1] = 1
        var root = 1
        repeat(degree) {
            for (j in result.indices) {
                result[j] = gfMultiply(result[j].toInt() and 0xFF, root).toByte()
                if (j + 1 < result.size) {
                    result[j] = (result[j].toInt() xor (result[j + 1].toInt() and 0xFF)).toByte()
                }
            }
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun rsComputeRemainder(data: ByteArray, gen: ByteArray): ByteArray {
        val result = ByteArray(gen.size)
        for (b in data) {
            val factor = (b.toInt() xor result[0].toInt()) and 0xFF
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.size - 1] = 0
            for (i in gen.indices) {
                result[i] = (result[i].toInt() xor gfMultiply(gen[i].toInt() and 0xFF, factor)).toByte()
            }
        }
        return result
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z and 0xFF
    }
}
