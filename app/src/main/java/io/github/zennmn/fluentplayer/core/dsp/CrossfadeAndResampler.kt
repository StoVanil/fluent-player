package io.github.zennmn.fluentplayer.core.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Pure Kotlin 4-point Catmull-Rom cubic stereo resampler for matching decoded PCM
 * sample rates (e.g. 44.1 kHz) to native AAudio hardware sample rates (e.g. 48 kHz)
 * without harsh linear aliasing or fallback failures.
 */
class CubicStereoResampler(
    private val inputRate: Int,
    private val outputRate: Int,
    private val channels: Int,
) {
    private var prevL = FloatArray(3)
    private var prevR = FloatArray(3)
    private var phase = 0.0
    private val step = inputRate.toDouble() / outputRate.coerceAtLeast(1).toDouble()

    fun isIdentity(): Boolean = inputRate == outputRate || inputRate <= 0 || outputRate <= 0

    fun reset() {
        prevL.fill(0f)
        prevR.fill(0f)
        phase = 0.0
    }

    fun processStereo(inL: FloatArray, inR: FloatArray, inFrames: Int): Pair<FloatArray, FloatArray> {
        if (inFrames <= 0) return FloatArray(0) to FloatArray(0)
        if (isIdentity()) {
            return inL.copyOf(inFrames) to inR.copyOf(inFrames)
        }

        val estimated = ((inFrames - phase) / step).toInt().coerceAtLeast(0) + 4
        var outL = FloatArray(estimated)
        var outR = FloatArray(estimated)
        var outCount = 0

        fun sampleAt(arr: FloatArray, prev: FloatArray, idx: Int): Float = when {
            idx < -3 -> prev[0]
            idx == -3 -> prev[0]
            idx == -2 -> prev[1]
            idx == -1 -> prev[2]
            idx >= inFrames -> arr[inFrames - 1]
            else -> arr[idx]
        }

        while (phase < inFrames.toDouble()) {
            val idx = floor(phase).toInt()
            val t = (phase - idx).toFloat()
            val l = catmullRom(
                sampleAt(inL, prevL, idx - 1),
                sampleAt(inL, prevL, idx),
                sampleAt(inL, prevL, idx + 1),
                sampleAt(inL, prevL, idx + 2),
                t,
            )
            val r = if (channels <= 1) l else catmullRom(
                sampleAt(inR, prevR, idx - 1),
                sampleAt(inR, prevR, idx),
                sampleAt(inR, prevR, idx + 1),
                sampleAt(inR, prevR, idx + 2),
                t,
            )
            if (outCount >= outL.size) {
                outL = outL.copyOf(outL.size * 2)
                outR = outR.copyOf(outR.size * 2)
            }
            outL[outCount] = l
            outR[outCount] = r
            outCount++
            phase += step
        }

        phase -= inFrames.toDouble()
        for (k in 0 until 3) {
            val srcIdx = inFrames - 3 + k
            prevL[k] = if (srcIdx >= 0) inL[srcIdx] else prevL[(k + inFrames).coerceIn(0, 2)]
            prevR[k] = if (srcIdx >= 0) inR[srcIdx] else prevR[(k + inFrames).coerceIn(0, 2)]
        }

        return outL.copyOf(outCount) to outR.copyOf(outCount)
    }

    private fun catmullRom(y0: Float, y1: Float, y2: Float, y3: Float, t: Float): Float {
        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * (
            (2f * y1) +
                (-y0 + y2) * t +
                (2f * y0 - 5f * y1 + 4f * y2 - y3) * t2 +
                (-y0 + 3f * y1 - 3f * y2 + y3) * t3
            )
    }
}

/**
 * Equal-power crossfade mixer and gapless ring-tail buffer.
 * - `crossfadeDurationMs == 0`: zero-overhead passthrough.
 * - `crossfadeDurationMs > 0`: captures outgoing track tail and blends it seamlessly
 *   with the incoming track head using `cos/sin` equal-power gains.
 */
class CrossfadeEngine(
    private var sampleRateHz: Int = 48_000,
    private var crossfadeDurationMs: Int = 0,
) {
    private var tailL = FloatArray(0)
    private var tailR = FloatArray(0)
    private var tailWritePos = 0
    private var tailFilledFrames = 0

    private var activeFadeL = FloatArray(0)
    private var activeFadeR = FloatArray(0)
    private var activeFadeTotal = 0
    private var activeFadePos = 0

    fun configure(sampleRateHz: Int, crossfadeDurationMs: Int) {
        val safeRate = sampleRateHz.coerceIn(8_000, 192_000)
        val safeDur = crossfadeDurationMs.coerceIn(0, 12_000)
        if (this.sampleRateHz == safeRate && this.crossfadeDurationMs == safeDur) return
        this.sampleRateHz = safeRate
        this.crossfadeDurationMs = safeDur
        val capacity = ((safeRate.toLong() * safeDur) / 1000L).toInt().coerceAtLeast(0)
        tailL = FloatArray(capacity)
        tailR = FloatArray(capacity)
        tailWritePos = 0
        tailFilledFrames = 0
        activeFadeL = FloatArray(0)
        activeFadeR = FloatArray(0)
        activeFadeTotal = 0
        activeFadePos = 0
    }

    fun isCrossfadeActive(): Boolean = activeFadePos < activeFadeTotal

    fun currentDurationMs(): Int = crossfadeDurationMs

    /**
     * Equal-power gain pair `(fadeOutGain, fadeInGain)` satisfying `out^2 + in^2 == 1.0`.
     */
    fun equalPowerGains(progress: Float): Pair<Float, Float> {
        val p = progress.coerceIn(0f, 1f) * (PI / 2.0)
        return cos(p).toFloat() to sin(p).toFloat()
    }

    /**
     * Snapshots the captured tail from the outgoing track so the next block of the
     * incoming track blends smoothly across the boundary.
     */
    fun beginTrackTransition() {
        if (crossfadeDurationMs <= 0 || tailFilledFrames <= 0) {
            activeFadeTotal = 0
            activeFadePos = 0
            return
        }
        val n = tailFilledFrames
        val snapL = FloatArray(n)
        val snapR = FloatArray(n)
        val cap = tailL.size
        val start = if (tailFilledFrames == cap) tailWritePos else 0
        for (i in 0 until n) {
            val idx = (start + i) % cap
            snapL[i] = tailL[idx]
            snapR[i] = tailR[idx]
        }
        activeFadeL = snapL
        activeFadeR = snapR
        activeFadeTotal = n
        activeFadePos = 0
        tailWritePos = 0
        tailFilledFrames = 0
    }

    fun clearAll() {
        tailWritePos = 0
        tailFilledFrames = 0
        activeFadeTotal = 0
        activeFadePos = 0
    }

    fun processBlock(left: FloatArray, right: FloatArray, frames: Int) {
        if (crossfadeDurationMs <= 0 || frames <= 0 || tailL.isEmpty()) return

        // Capture tail before mixing in-place so future transitions get clean outgoing audio
        val cap = tailL.size
        for (i in 0 until frames) {
            tailL[tailWritePos] = left[i]
            tailR[tailWritePos] = right[i]
            tailWritePos++
            if (tailWritePos >= cap) tailWritePos = 0
            if (tailFilledFrames < cap) tailFilledFrames++
        }

        // Blend incoming head with snapshotted outgoing tail using equal-power curve
        if (activeFadePos < activeFadeTotal) {
            val total = activeFadeTotal.toFloat().coerceAtLeast(1f)
            for (i in 0 until frames) {
                if (activeFadePos >= activeFadeTotal) break
                val (outGain, inGain) = equalPowerGains(activeFadePos / total)
                val mixedL = activeFadeL[activeFadePos] * outGain + left[i] * inGain
                val mixedR = activeFadeR[activeFadePos] * outGain + right[i] * inGain
                left[i] = softClipSample(mixedL)
                right[i] = softClipSample(mixedR)
                activeFadePos++
            }
        }
    }
}
