package io.github.zennmn.fluentplayer.core.dsp

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

val VIPER_EQ_FREQUENCIES_HZ = floatArrayOf(
    31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f,
)

val VIPER_EQ_LABELS = listOf(
    "31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k",
)

enum class ViperBassMode(val id: String, val label: String) {
    NATURAL("natural", "自然低音"),
    PURE_PLUS("pure_plus", "纯低音+"),
    SUBWOOFER("subwoofer", "超重低音"),
}

enum class ViperClarityMode(val id: String, val label: String) {
    NATURAL("natural", "自然"),
    OZONE_PLUS("ozone_plus", "臭氧+"),
    XHIFI("xhifi", "XHiFi"),
}

enum class ViperCureLevel(val level: Int, val label: String) {
    SLIGHT(0, "轻微"),
    MODERATE(1, "适中"),
    EXTREME(2, "极强"),
}

data class ViperDspConfig(
    val masterEnabled: Boolean = false,
    val presetName: String = "平坦",
    val eqEnabled: Boolean = true,
    val eqBandsDb: List<Float> = List(10) { 0f },
    val bassEnabled: Boolean = false,
    val bassMode: ViperBassMode = ViperBassMode.NATURAL,
    val bassFreqHz: Int = 60,
    val bassGainDb: Float = 4.0f,
    val clarityEnabled: Boolean = false,
    val clarityMode: ViperClarityMode = ViperClarityMode.NATURAL,
    val clarityGainDb: Float = 3.5f,
    val surroundEnabled: Boolean = false,
    val fieldStrength: Float = 0.35f,
    val midImage: Float = 0.50f,
    val diffSurroundEnabled: Boolean = false,
    val diffDelayMs: Float = 6.0f,
    val tubeEnabled: Boolean = false,
    val tubeWarmth: Float = 0.40f,
    val reverbEnabled: Boolean = false,
    val reverbRoomSize: Float = 0.45f,
    val reverbDamping: Float = 0.50f,
    val reverbWet: Float = 0.22f,
    val agcEnabled: Boolean = false,
    val agcTargetDb: Float = -2.0f,
    val cureEnabled: Boolean = false,
    val cureLevel: ViperCureLevel = ViperCureLevel.SLIGHT,
    val limiterEnabled: Boolean = true,
    val outputGainDb: Float = 0.0f,
    val channelPan: Float = 0.0f,
) {
    fun normalized(): ViperDspConfig {
        val safeBands = List(10) { idx ->
            eqBandsDb.getOrElse(idx) { 0f }.takeIf { it.isFinite() }?.coerceIn(-12f, 12f) ?: 0f
        }
        return copy(
            eqBandsDb = safeBands,
            bassFreqHz = bassFreqHz.coerceIn(40, 100),
            bassGainDb = bassGainDb.coerceIn(0f, 18f),
            clarityGainDb = clarityGainDb.coerceIn(0f, 14f),
            fieldStrength = fieldStrength.coerceIn(0f, 1f),
            midImage = midImage.coerceIn(0f, 1f),
            diffDelayMs = diffDelayMs.coerceIn(1f, 20f),
            tubeWarmth = tubeWarmth.coerceIn(0f, 1f),
            reverbRoomSize = reverbRoomSize.coerceIn(0f, 1f),
            reverbDamping = reverbDamping.coerceIn(0f, 1f),
            reverbWet = reverbWet.coerceIn(0f, 0.8f),
            agcTargetDb = agcTargetDb.coerceIn(-6f, 0f),
            outputGainDb = outputGainDb.coerceIn(-12f, 6f),
            channelPan = channelPan.coerceIn(-1f, 1f),
        )
    }

    fun activeModuleCount(): Int {
        if (!masterEnabled) return 0
        var count = 0
        if (eqEnabled && eqBandsDb.any { abs(it) > 0.05f }) count++
        if (bassEnabled) count++
        if (clarityEnabled) count++
        if (surroundEnabled) count++
        if (diffSurroundEnabled) count++
        if (tubeEnabled) count++
        if (reverbEnabled) count++
        if (agcEnabled) count++
        if (cureEnabled) count++
        return count
    }
}

data class ViperDspPreset(
    val name: String,
    val config: ViperDspConfig,
)

val ViperPresets: List<ViperDspPreset> = listOf(
    ViperDspPreset(
        name = "平坦",
        config = ViperDspConfig(presetName = "平坦"),
    ),
    ViperDspPreset(
        name = "流行人声",
        config = ViperDspConfig(
            masterEnabled = true,
            presetName = "流行人声",
            eqEnabled = true,
            eqBandsDb = listOf(1.0f, 1.5f, 0.5f, 0f, 1.5f, 2.5f, 2.0f, 1.0f, 1.5f, 2.0f),
            bassEnabled = true,
            bassMode = ViperBassMode.NATURAL,
            bassFreqHz = 60,
            bassGainDb = 3.5f,
            clarityEnabled = true,
            clarityMode = ViperClarityMode.NATURAL,
            clarityGainDb = 3.0f,
            surroundEnabled = true,
            fieldStrength = 0.25f,
            midImage = 0.65f,
        ),
    ),
    ViperDspPreset(
        name = "重低音",
        config = ViperDspConfig(
            masterEnabled = true,
            presetName = "重低音",
            eqEnabled = true,
            eqBandsDb = listOf(5.0f, 4.5f, 3.0f, 1.0f, -0.5f, 0f, 1.0f, 1.5f, 2.0f, 1.5f),
            bassEnabled = true,
            bassMode = ViperBassMode.SUBWOOFER,
            bassFreqHz = 55,
            bassGainDb = 9.0f,
            clarityEnabled = true,
            clarityMode = ViperClarityMode.OZONE_PLUS,
            clarityGainDb = 2.5f,
            outputGainDb = -2.0f,
        ),
    ),
    ViperDspPreset(
        name = "ACG 燃曲",
        config = ViperDspConfig(
            masterEnabled = true,
            presetName = "ACG 燃曲",
            eqEnabled = true,
            eqBandsDb = listOf(3.0f, 2.5f, 1.0f, -1.0f, 0.5f, 2.0f, 2.5f, 3.0f, 4.0f, 3.5f),
            bassEnabled = true,
            bassMode = ViperBassMode.PURE_PLUS,
            bassFreqHz = 65,
            bassGainDb = 5.5f,
            clarityEnabled = true,
            clarityMode = ViperClarityMode.XHIFI,
            clarityGainDb = 4.5f,
            surroundEnabled = true,
            fieldStrength = 0.42f,
            midImage = 0.58f,
            outputGainDb = -1.5f,
        ),
    ),
    ViperDspPreset(
        name = "摇滚现场",
        config = ViperDspConfig(
            masterEnabled = true,
            presetName = "摇滚现场",
            eqEnabled = true,
            eqBandsDb = listOf(4.0f, 3.5f, 1.5f, -1.5f, -1.0f, 1.0f, 2.5f, 3.5f, 3.0f, 2.5f),
            bassEnabled = true,
            bassMode = ViperBassMode.PURE_PLUS,
            bassFreqHz = 70,
            bassGainDb = 6.0f,
            clarityEnabled = true,
            clarityMode = ViperClarityMode.OZONE_PLUS,
            clarityGainDb = 4.0f,
            diffSurroundEnabled = true,
            diffDelayMs = 7.5f,
            reverbEnabled = true,
            reverbRoomSize = 0.48f,
            reverbDamping = 0.42f,
            reverbWet = 0.16f,
            outputGainDb = -2.0f,
        ),
    ),
    ViperDspPreset(
        name = "古典厅堂",
        config = ViperDspConfig(
            masterEnabled = true,
            presetName = "古典厅堂",
            eqEnabled = true,
            eqBandsDb = listOf(1.5f, 1.0f, 0.5f, 0f, 0f, 0.5f, 1.0f, 1.5f, 2.0f, 2.5f),
            clarityEnabled = true,
            clarityMode = ViperClarityMode.NATURAL,
            clarityGainDb = 2.0f,
            surroundEnabled = true,
            fieldStrength = 0.55f,
            midImage = 0.45f,
            reverbEnabled = true,
            reverbRoomSize = 0.72f,
            reverbDamping = 0.52f,
            reverbWet = 0.28f,
            outputGainDb = -1.0f,
        ),
    ),
    ViperDspPreset(
        name = "电子舞曲",
        config = ViperDspConfig(
            masterEnabled = true,
            presetName = "电子舞曲",
            eqEnabled = true,
            eqBandsDb = listOf(5.5f, 4.5f, 2.5f, 0f, -1.5f, 0.5f, 2.0f, 3.5f, 4.5f, 4.0f),
            bassEnabled = true,
            bassMode = ViperBassMode.SUBWOOFER,
            bassFreqHz = 52,
            bassGainDb = 8.5f,
            clarityEnabled = true,
            clarityMode = ViperClarityMode.XHIFI,
            clarityGainDb = 4.5f,
            surroundEnabled = true,
            fieldStrength = 0.50f,
            midImage = 0.40f,
            outputGainDb = -2.5f,
        ),
    ),
    ViperDspPreset(
        name = "柔和夜听",
        config = ViperDspConfig(
            masterEnabled = true,
            presetName = "柔和夜听",
            eqEnabled = true,
            eqBandsDb = listOf(2.0f, 1.5f, 0.5f, 0.5f, 0f, -0.5f, -1.0f, -1.5f, -2.0f, -2.5f),
            tubeEnabled = true,
            tubeWarmth = 0.55f,
            cureEnabled = true,
            cureLevel = ViperCureLevel.MODERATE,
            agcEnabled = true,
            agcTargetDb = -4.0f,
        ),
    ),
)

class ViperDspStore(context: Context) {
    private val prefs = context.getSharedPreferences("fluent_viper_dsp", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun load(): ViperDspConfig {
        val raw = prefs.getString("config_json", null) ?: return ViperDspConfig()
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val bands = obj["eqBandsDb"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.floatOrNull }
                ?.takeIf { it.size == 10 }
                ?: List(10) { 0f }
            val bassId = obj["bassMode"]?.jsonPrimitive?.contentOrNull
            val clarityId = obj["clarityMode"]?.jsonPrimitive?.contentOrNull
            val cureLvl = obj["cureLevel"]?.jsonPrimitive?.intOrNull ?: 0
            ViperDspConfig(
                masterEnabled = obj["masterEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                presetName = obj["presetName"]?.jsonPrimitive?.contentOrNull ?: "平坦",
                eqEnabled = obj["eqEnabled"]?.jsonPrimitive?.booleanOrNull ?: true,
                eqBandsDb = bands,
                bassEnabled = obj["bassEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                bassMode = ViperBassMode.entries.firstOrNull { it.id == bassId } ?: ViperBassMode.NATURAL,
                bassFreqHz = obj["bassFreqHz"]?.jsonPrimitive?.intOrNull ?: 60,
                bassGainDb = obj["bassGainDb"]?.jsonPrimitive?.floatOrNull ?: 4.0f,
                clarityEnabled = obj["clarityEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                clarityMode = ViperClarityMode.entries.firstOrNull { it.id == clarityId } ?: ViperClarityMode.NATURAL,
                clarityGainDb = obj["clarityGainDb"]?.jsonPrimitive?.floatOrNull ?: 3.5f,
                surroundEnabled = obj["surroundEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                fieldStrength = obj["fieldStrength"]?.jsonPrimitive?.floatOrNull ?: 0.35f,
                midImage = obj["midImage"]?.jsonPrimitive?.floatOrNull ?: 0.50f,
                diffSurroundEnabled = obj["diffSurroundEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                diffDelayMs = obj["diffDelayMs"]?.jsonPrimitive?.floatOrNull ?: 6.0f,
                tubeEnabled = obj["tubeEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                tubeWarmth = obj["tubeWarmth"]?.jsonPrimitive?.floatOrNull ?: 0.40f,
                reverbEnabled = obj["reverbEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                reverbRoomSize = obj["reverbRoomSize"]?.jsonPrimitive?.floatOrNull ?: 0.45f,
                reverbDamping = obj["reverbDamping"]?.jsonPrimitive?.floatOrNull ?: 0.50f,
                reverbWet = obj["reverbWet"]?.jsonPrimitive?.floatOrNull ?: 0.22f,
                agcEnabled = obj["agcEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                agcTargetDb = obj["agcTargetDb"]?.jsonPrimitive?.floatOrNull ?: -2.0f,
                cureEnabled = obj["cureEnabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                cureLevel = ViperCureLevel.entries.firstOrNull { it.level == cureLvl } ?: ViperCureLevel.SLIGHT,
                limiterEnabled = obj["limiterEnabled"]?.jsonPrimitive?.booleanOrNull ?: true,
                outputGainDb = obj["outputGainDb"]?.jsonPrimitive?.floatOrNull ?: 0.0f,
                channelPan = obj["channelPan"]?.jsonPrimitive?.floatOrNull ?: 0.0f,
            ).normalized()
        }.getOrDefault(ViperDspConfig())
    }

    fun save(config: ViperDspConfig) {
        val c = config.normalized()
        runCatching {
            val encoded = buildJsonObject {
                put("masterEnabled", c.masterEnabled)
                put("presetName", c.presetName)
                put("eqEnabled", c.eqEnabled)
                put("eqBandsDb", buildJsonArray { c.eqBandsDb.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                put("bassEnabled", c.bassEnabled)
                put("bassMode", c.bassMode.id)
                put("bassFreqHz", c.bassFreqHz)
                put("bassGainDb", c.bassGainDb)
                put("clarityEnabled", c.clarityEnabled)
                put("clarityMode", c.clarityMode.id)
                put("clarityGainDb", c.clarityGainDb)
                put("surroundEnabled", c.surroundEnabled)
                put("fieldStrength", c.fieldStrength)
                put("midImage", c.midImage)
                put("diffSurroundEnabled", c.diffSurroundEnabled)
                put("diffDelayMs", c.diffDelayMs)
                put("tubeEnabled", c.tubeEnabled)
                put("tubeWarmth", c.tubeWarmth)
                put("reverbEnabled", c.reverbEnabled)
                put("reverbRoomSize", c.reverbRoomSize)
                put("reverbDamping", c.reverbDamping)
                put("reverbWet", c.reverbWet)
                put("agcEnabled", c.agcEnabled)
                put("agcTargetDb", c.agcTargetDb)
                put("cureEnabled", c.cureEnabled)
                put("cureLevel", c.cureLevel.level)
                put("limiterEnabled", c.limiterEnabled)
                put("outputGainDb", c.outputGainDb)
                put("channelPan", c.channelPan)
            }.toString()
            prefs.edit().putString("config_json", encoded).apply()
        }
    }
}

/**
 * Smooth knee soft-clipper for non-limiter output so peaks above 0 dBFS
 * saturate gracefully instead of hard-clipping with harsh digital distortion.
 */
fun softClipSample(x: Float): Float {
    if (!x.isFinite()) return 0f
    val absX = abs(x)
    if (absX <= 0.85f) return x
    val excess = (absX - 0.85f) / 0.15f
    val clipped = 0.85f + 0.15f * tanh(excess.toDouble()).toFloat()
    return if (x < 0f) -clipped else clipped
}

/**
 * Converts a normalized float sample `[-1, 1]` to signed 16-bit PCM using
 * ±1 LSB Triangular Probability Density Function (TPDF) dither to eliminate
 * quantization harmonic distortion on quiet passages.
 */
fun floatToPcm16Dithered(sample: Float, rngState: LongArray): Short {
    val safe = if (sample.isFinite()) sample.coerceIn(-1f, 1f) else 0f
    val u1 = nextUnitFloat(rngState)
    val u2 = nextUnitFloat(rngState)
    val tpdf = u1 - u2 // [-1.0, +1.0] triangular LSB dither
    val scaled = safe * 32767f + tpdf
    return scaled.toInt().coerceIn(-32768, 32767).toShort()
}

private fun nextUnitFloat(state: LongArray): Float {
    var x = state[0]
    x = x xor (x ushr 12)
    x = x xor (x shl 25)
    x = x xor (x ushr 27)
    state[0] = x
    val rnd = (x * 2685821657736338717L) ushr 40
    return rnd.toFloat() * (1f / 16777216f)
}

/**
 * Pure Kotlin/JVM real-time stereo PCM DSP engine modeled on ViPER4Android / ViPERFX_RE:
 * - 10-band RBJ peaking IIR EQ (Double-precision coefficients, Float block processing + bypass skip)
 * - ViPER Bass (Natural / Pure Bass+ / Subwoofer low-shelf + sub-harmonic warmth)
 * - ViPER Clarity (Natural / OZone+ / XHiFi high-shelf presence & air)
 * - Cure Tech+ auditory fatigue protection (crossfeed + gentle upper-mid smoothing)
 * - Field Surround (M/S stereo imaging) & Differential Surround (Haas delay)
 * - Tube Simulator (6N1J asymmetric warm saturation)
 * - Schroeder stereo Reverberation (4 parallel combs + 2 series allpasses per channel)
 * - AGC (RMS loudness envelope), Output Gain, Channel Pan, soft-clip & FET soft Limiter
 */
class ViperPcmProcessor {
    private class BiquadFilter {
        var b0 = 1f
        var b1 = 0f
        var b2 = 0f
        var a1 = 0f
        var a2 = 0f
        var isBypass = true
        private var z1L = 0f
        private var z2L = 0f
        private var z1R = 0f
        private var z2R = 0f

        fun setBypass() {
            b0 = 1f; b1 = 0f; b2 = 0f; a1 = 0f; a2 = 0f
            isBypass = true
        }

        fun setPeakingEq(sampleRate: Double, freqHz: Double, q: Double, gainDb: Double) {
            if (abs(gainDb) < 0.02 || freqHz >= sampleRate * 0.48) {
                setBypass()
                return
            }
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freqHz / sampleRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val invA0 = 1.0 / (1.0 + alpha / a)
            b0 = ((1.0 + alpha * a) * invA0).toFloat()
            b1 = ((-2.0 * cosW0) * invA0).toFloat()
            b2 = ((1.0 - alpha * a) * invA0).toFloat()
            a1 = ((-2.0 * cosW0) * invA0).toFloat()
            a2 = ((1.0 - alpha / a) * invA0).toFloat()
            isBypass = false
        }

        fun setLowShelf(sampleRate: Double, freqHz: Double, slope: Double, gainDb: Double) {
            if (abs(gainDb) < 0.02) {
                setBypass()
                return
            }
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freqHz.coerceAtMost(sampleRate * 0.45) / sampleRate
            val cosW0 = cos(w0)
            val sqrtA = sqrt(a)
            val alpha = (sin(w0) / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
            val a0 = (a + 1.0) + (a - 1.0) * cosW0 + 2.0 * sqrtA * alpha
            val invA0 = 1.0 / a0
            b0 = ((a * ((a + 1.0) - (a - 1.0) * cosW0 + 2.0 * sqrtA * alpha)) * invA0).toFloat()
            b1 = ((2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) * invA0).toFloat()
            b2 = ((a * ((a + 1.0) - (a - 1.0) * cosW0 - 2.0 * sqrtA * alpha)) * invA0).toFloat()
            a1 = ((-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) * invA0).toFloat()
            a2 = (((a + 1.0) + (a - 1.0) * cosW0 - 2.0 * sqrtA * alpha) * invA0).toFloat()
            isBypass = false
        }

        fun setHighShelf(sampleRate: Double, freqHz: Double, slope: Double, gainDb: Double) {
            if (abs(gainDb) < 0.02) {
                setBypass()
                return
            }
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freqHz.coerceAtMost(sampleRate * 0.46) / sampleRate
            val cosW0 = cos(w0)
            val sqrtA = sqrt(a)
            val alpha = (sin(w0) / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
            val a0 = (a + 1.0) - (a - 1.0) * cosW0 + 2.0 * sqrtA * alpha
            val invA0 = 1.0 / a0
            b0 = ((a * ((a + 1.0) + (a - 1.0) * cosW0 + 2.0 * sqrtA * alpha)) * invA0).toFloat()
            b1 = ((-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) * invA0).toFloat()
            b2 = ((a * ((a + 1.0) + (a - 1.0) * cosW0 - 2.0 * sqrtA * alpha)) * invA0).toFloat()
            a1 = ((2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) * invA0).toFloat()
            a2 = (((a + 1.0) - (a - 1.0) * cosW0 - 2.0 * sqrtA * alpha) * invA0).toFloat()
            isBypass = false
        }

        fun processStereo(left: FloatArray, right: FloatArray, frames: Int) {
            if (isBypass) return
            val cb0 = b0
            val cb1 = b1
            val cb2 = b2
            val ca1 = a1
            val ca2 = a2
            var s1L = z1L
            var s2L = z2L
            var s1R = z1R
            var s2R = z2R
            for (i in 0 until frames) {
                val xL = left[i]
                val yL = cb0 * xL + s1L
                s1L = cb1 * xL - ca1 * yL + s2L
                s2L = cb2 * xL - ca2 * yL
                left[i] = yL

                val xR = right[i]
                val yR = cb0 * xR + s1R
                s1R = cb1 * xR - ca1 * yR + s2R
                s2R = cb2 * xR - ca2 * yR
                right[i] = yR
            }
            z1L = s1L
            z2L = s2L
            z1R = s1R
            z2R = s2R
        }

        fun reset() {
            z1L = 0f; z2L = 0f; z1R = 0f; z2R = 0f
        }
    }

    private class CombFilter(size: Int) {
        private val buf = FloatArray(size.coerceAtLeast(8))
        private var idx = 0
        private var filterStore = 0f

        fun process(input: Float, feedback: Float, damp: Float): Float {
            val out = buf[idx]
            filterStore = out * (1f - damp) + filterStore * damp
            buf[idx] = input + filterStore * feedback
            idx++
            if (idx >= buf.size) idx = 0
            return out
        }

        fun clear() {
            buf.fill(0f)
            idx = 0
            filterStore = 0f
        }
    }

    private class AllpassFilter(size: Int) {
        private val buf = FloatArray(size.coerceAtLeast(8))
        private var idx = 0

        fun process(input: Float, gain: Float = 0.5f): Float {
            val bufOut = buf[idx]
            val out = -input + bufOut
            buf[idx] = input + bufOut * gain
            idx++
            if (idx >= buf.size) idx = 0
            return out
        }

        fun clear() {
            buf.fill(0f)
            idx = 0
        }
    }

    private var sampleRateHz = 44_100
    private var channelCount = 2
    private var config = ViperDspConfig()

    private val eqFilters = Array(10) { BiquadFilter() }
    private val bassShelf = BiquadFilter()
    private val bassSubFilter = BiquadFilter()
    private val clarityShelf = BiquadFilter()
    private val clarityPresence = BiquadFilter()
    private val cureFilter = BiquadFilter()

    private var diffDelayBuf = FloatArray(2048)
    private var diffWriteIdx = 0
    private var diffDelaySamples = 264

    private var combsL = emptyArray<CombFilter>()
    private var combsR = emptyArray<CombFilter>()
    private var allpassesL = emptyArray<AllpassFilter>()
    private var allpassesR = emptyArray<AllpassFilter>()

    private var agcEnvelope = 0.1f
    private var limiterGain = 1.0f

    init {
        rebuildReverbBuffers()
        recomputeCoefficients()
    }

    fun configure(sampleRateHz: Int, channelCount: Int) {
        val safeRate = sampleRateHz.coerceIn(8_000, 192_000)
        val safeCh = channelCount.coerceIn(1, 2)
        if (this.sampleRateHz == safeRate && this.channelCount == safeCh) return
        this.sampleRateHz = safeRate
        this.channelCount = safeCh
        val maxDelay = (safeRate * 0.025).toInt().coerceAtLeast(256)
        diffDelayBuf = FloatArray(maxDelay)
        diffWriteIdx = 0
        rebuildReverbBuffers()
        recomputeCoefficients()
        resetState()
    }

    fun updateConfig(newConfig: ViperDspConfig) {
        config = newConfig.normalized()
        recomputeCoefficients()
    }

    fun resetState() {
        eqFilters.forEach { it.reset() }
        bassShelf.reset()
        bassSubFilter.reset()
        clarityShelf.reset()
        clarityPresence.reset()
        cureFilter.reset()
        diffDelayBuf.fill(0f)
        diffWriteIdx = 0
        combsL.forEach { it.clear() }
        combsR.forEach { it.clear() }
        allpassesL.forEach { it.clear() }
        allpassesR.forEach { it.clear() }
        agcEnvelope = 0.1f
        limiterGain = 1.0f
    }

    private fun rebuildReverbBuffers() {
        val scale = sampleRateHz / 44_100.0
        val combTuningsL = intArrayOf(1116, 1277, 1422, 1617)
        val combTuningsR = intArrayOf(1139, 1300, 1445, 1640)
        val apTuningsL = intArrayOf(556, 441)
        val apTuningsR = intArrayOf(579, 464)
        combsL = Array(combTuningsL.size) { CombFilter((combTuningsL[it] * scale).toInt()) }
        combsR = Array(combTuningsR.size) { CombFilter((combTuningsR[it] * scale).toInt()) }
        allpassesL = Array(apTuningsL.size) { AllpassFilter((apTuningsL[it] * scale).toInt()) }
        allpassesR = Array(apTuningsR.size) { AllpassFilter((apTuningsR[it] * scale).toInt()) }
    }

    private fun recomputeCoefficients() {
        val sr = sampleRateHz.toDouble()
        val cfg = config
        for (i in 0 until 10) {
            val gain = if (cfg.eqEnabled) cfg.eqBandsDb.getOrElse(i) { 0f }.toDouble() else 0.0
            eqFilters[i].setPeakingEq(sr, VIPER_EQ_FREQUENCIES_HZ[i].toDouble(), q = 1.414, gainDb = gain)
        }
        if (cfg.bassEnabled && cfg.bassGainDb > 0.01f) {
            when (cfg.bassMode) {
                ViperBassMode.NATURAL -> {
                    bassShelf.setLowShelf(sr, cfg.bassFreqHz.toDouble(), slope = 0.9, gainDb = cfg.bassGainDb.toDouble() * 0.78)
                    bassSubFilter.setBypass()
                }
                ViperBassMode.PURE_PLUS -> {
                    bassShelf.setLowShelf(sr, (cfg.bassFreqHz * 1.1).coerceAtMost(120.0), slope = 1.0, gainDb = cfg.bassGainDb.toDouble() * 0.92)
                    bassSubFilter.setPeakingEq(sr, (cfg.bassFreqHz * 0.75).coerceAtLeast(32.0), q = 1.2, gainDb = cfg.bassGainDb.toDouble() * 0.35)
                }
                ViperBassMode.SUBWOOFER -> {
                    bassShelf.setLowShelf(sr, (cfg.bassFreqHz * 0.95).coerceAtLeast(38.0), slope = 1.0, gainDb = cfg.bassGainDb.toDouble() * 1.05)
                    bassSubFilter.setPeakingEq(sr, 48.0, q = 1.35, gainDb = cfg.bassGainDb.toDouble() * 0.50)
                }
            }
        } else {
            bassShelf.setBypass()
            bassSubFilter.setBypass()
        }

        if (cfg.clarityEnabled && cfg.clarityGainDb > 0.01f) {
            when (cfg.clarityMode) {
                ViperClarityMode.NATURAL -> {
                    clarityShelf.setHighShelf(sr, 5200.0, slope = 0.85, gainDb = cfg.clarityGainDb.toDouble() * 0.70)
                    clarityPresence.setPeakingEq(sr, 3200.0, q = 1.1, gainDb = cfg.clarityGainDb.toDouble() * 0.30)
                }
                ViperClarityMode.OZONE_PLUS -> {
                    clarityShelf.setHighShelf(sr, 6800.0, slope = 0.95, gainDb = cfg.clarityGainDb.toDouble() * 0.90)
                    clarityPresence.setPeakingEq(sr, 4200.0, q = 1.3, gainDb = cfg.clarityGainDb.toDouble() * 0.45)
                }
                ViperClarityMode.XHIFI -> {
                    clarityShelf.setHighShelf(sr, 8200.0, slope = 1.0, gainDb = cfg.clarityGainDb.toDouble() * 1.05)
                    clarityPresence.setPeakingEq(sr, 3600.0, q = 1.2, gainDb = cfg.clarityGainDb.toDouble() * 0.50)
                }
            }
        } else {
            clarityShelf.setBypass()
            clarityPresence.setBypass()
        }

        if (cfg.cureEnabled) {
            val cutDb = when (cfg.cureLevel) {
                ViperCureLevel.SLIGHT -> -1.6
                ViperCureLevel.MODERATE -> -3.0
                ViperCureLevel.EXTREME -> -4.8
            }
            cureFilter.setPeakingEq(sr, 3400.0, q = 1.0, gainDb = cutDb)
        } else {
            cureFilter.setBypass()
        }

        diffDelaySamples = ((cfg.diffDelayMs / 1000.0) * sr).toInt().coerceIn(1, max(1, diffDelayBuf.size - 1))
    }

    fun processStereoBlock(left: FloatArray, right: FloatArray, frames: Int) {
        val cfg = config
        if (!cfg.masterEnabled || frames <= 0) return

        val eqOn = cfg.eqEnabled
        val bassOn = cfg.bassEnabled
        val clarityOn = cfg.clarityEnabled
        val cureOn = cfg.cureEnabled
        val surroundOn = cfg.surroundEnabled
        val diffOn = cfg.diffSurroundEnabled
        val tubeOn = cfg.tubeEnabled
        val reverbOn = cfg.reverbEnabled
        val agcOn = cfg.agcEnabled
        val limiterOn = cfg.limiterEnabled

        val width = 1.0f + cfg.fieldStrength * 0.85f
        val midBoost = 0.72f + cfg.midImage * 0.56f
        val crossfeed = when (cfg.cureLevel) {
            ViperCureLevel.SLIGHT -> 0.08f
            ViperCureLevel.MODERATE -> 0.16f
            ViperCureLevel.EXTREME -> 0.25f
        }
        val tubeDrive = 1.0f + cfg.tubeWarmth * 1.45f
        val tubeBias = cfg.tubeWarmth * 0.06f
        val tubeInvNorm = 1.0f / max(0.3f, tanh(tubeDrive))
        val revFeedback = (0.68f + cfg.reverbRoomSize * 0.26f).coerceIn(0.65f, 0.94f)
        val revDamp = (cfg.reverbDamping * 0.55f).coerceIn(0.05f, 0.60f)
        val revWet = cfg.reverbWet.coerceIn(0f, 0.8f)
        val revDry = 1.0f - revWet * 0.35f

        val outGain = 10.0.pow(cfg.outputGainDb / 20.0).toFloat()
        val pan = cfg.channelPan
        val gainL = outGain * min(1.0f, 1.0f - pan)
        val gainR = outGain * min(1.0f, 1.0f + pan)
        val agcTarget = 10.0.pow(cfg.agcTargetDb / 20.0).toFloat() * 0.65f
        val delaySize = diffDelayBuf.size
        val delayLen = diffDelaySamples

        // Stage 1: Float block-processed IIR banks (bypassed bands skip in O(1))
        if (eqOn) {
            for (b in 0 until 10) {
                eqFilters[b].processStereo(left, right, frames)
            }
        }
        if (bassOn) {
            bassShelf.processStereo(left, right, frames)
            bassSubFilter.processStereo(left, right, frames)
        }
        if (clarityOn) {
            clarityShelf.processStereo(left, right, frames)
            clarityPresence.processStereo(left, right, frames)
        }
        if (cureOn) {
            cureFilter.processStereo(left, right, frames)
        }

        // Stage 2: Crossfeed, spatial, saturation, reverb, AGC, gain & limiter/soft-clip
        val hasPerSampleStage = cureOn || surroundOn || diffOn || tubeOn ||
            (reverbOn && revWet > 0.005f) || agcOn || limiterOn ||
            abs(gainL - 1f) > 1e-4f || abs(gainR - 1f) > 1e-4f

        if (!hasPerSampleStage) {
            for (i in 0 until frames) {
                left[i] = softClipSample(left[i])
                right[i] = softClipSample(right[i])
            }
            return
        }

        for (i in 0 until frames) {
            var fl = left[i]
            var fr = right[i]

            if (cureOn) {
                val ml = fl * (1.0f - crossfeed) + fr * crossfeed
                val mr = fr * (1.0f - crossfeed) + fl * crossfeed
                fl = ml
                fr = mr
            }

            if (surroundOn) {
                val mid = (fl + fr) * 0.5f * midBoost
                val side = (fl - fr) * 0.5f * width
                fl = mid + side
                fr = mid - side
            }

            if (diffOn && delaySize > 1) {
                var readIdx = diffWriteIdx - delayLen
                if (readIdx < 0) readIdx += delaySize
                val delayed = diffDelayBuf[readIdx]
                diffDelayBuf[diffWriteIdx] = fr
                diffWriteIdx++
                if (diffWriteIdx >= delaySize) diffWriteIdx = 0
                fr = fr * 0.55f + delayed * 0.45f
            }

            if (tubeOn) {
                fl = (tanh((fl + tubeBias) * tubeDrive) - tanh(tubeBias * tubeDrive)) * tubeInvNorm
                fr = (tanh((fr + tubeBias) * tubeDrive) - tanh(tubeBias * tubeDrive)) * tubeInvNorm
            }

            if (reverbOn && revWet > 0.005f) {
                val mono = (fl + fr) * 0.015f
                var outL = 0f
                var outR = 0f
                for (c in combsL.indices) {
                    outL += combsL[c].process(mono, revFeedback, revDamp)
                    outR += combsR[c].process(mono, revFeedback, revDamp)
                }
                for (a in allpassesL.indices) {
                    outL = allpassesL[a].process(outL)
                    outR = allpassesR[a].process(outR)
                }
                fl = fl * revDry + outL * revWet
                fr = fr * revDry + outR * revWet
            }

            if (agcOn) {
                val peak = max(abs(fl), abs(fr))
                val coeff = if (peak > agcEnvelope) 0.008f else 0.0004f
                agcEnvelope += (peak - agcEnvelope) * coeff
                val desiredGain = (agcTarget / max(0.05f, agcEnvelope)).coerceIn(0.45f, 2.2f)
                fl *= desiredGain
                fr *= desiredGain
            }

            fl *= gainL
            fr *= gainR

            if (limiterOn) {
                val maxSample = max(abs(fl), abs(fr))
                val targetLim = if (maxSample > 0.92f) 0.92f / maxSample else 1.0f
                limiterGain = if (targetLim < limiterGain) {
                    limiterGain * 0.65f + targetLim * 0.35f
                } else {
                    limiterGain * 0.996f + 0.004f
                }
                fl = tanh(fl * limiterGain * 1.05f)
                fr = tanh(fr * limiterGain * 1.05f)
                if (!fl.isFinite()) fl = 0f
                if (!fr.isFinite()) fr = 0f
                left[i] = fl.coerceIn(-1f, 1f)
                right[i] = fr.coerceIn(-1f, 1f)
            } else {
                left[i] = softClipSample(fl)
                right[i] = softClipSample(fr)
            }
        }
    }

    private val ditherRng = longArrayOf(0x9E3779B97F4A7C15uL.toLong())

    fun processPcm16Interleaved(src: ShortArray, dst: ShortArray, frames: Int, channels: Int) {
        if (frames <= 0) return
        val left = FloatArray(frames)
        val right = FloatArray(frames)
        val inv = 1f / 32768f
        if (channels == 1) {
            for (i in 0 until frames) {
                val v = src[i] * inv
                left[i] = v
                right[i] = v
            }
            processStereoBlock(left, right, frames)
            for (i in 0 until frames) {
                dst[i] = floatToPcm16Dithered(left[i], ditherRng)
            }
        } else {
            for (i in 0 until frames) {
                left[i] = src[i * 2] * inv
                right[i] = src[i * 2 + 1] * inv
            }
            processStereoBlock(left, right, frames)
            for (i in 0 until frames) {
                dst[i * 2] = floatToPcm16Dithered(left[i], ditherRng)
                dst[i * 2 + 1] = floatToPcm16Dithered(right[i], ditherRng)
            }
        }
    }
}
