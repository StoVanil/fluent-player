package io.github.zennmn.fluentplayer.core.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class ViperPcmProcessorTest {
    private fun generateSine(frames: Int, sampleRate: Int, freqHz: Double, amp: Double = 0.25): FloatArray {
        return FloatArray(frames) { i -> (sin(2.0 * PI * freqHz * i / sampleRate) * amp).toFloat() }
    }

    private fun rms(samples: FloatArray, start: Int = 256): Double {
        var sum = 0.0
        var count = 0
        for (i in start until samples.size) {
            sum += samples[i] * samples[i]
            count++
        }
        return if (count == 0) 0.0 else sqrt(sum / count)
    }

    @Test
    fun masterDisabled_passesAudioThroughUnchanged() {
        val dsp = ViperPcmProcessor()
        dsp.configure(44_100, 2)
        dsp.updateConfig(ViperDspConfig(masterEnabled = false, bassEnabled = true, bassGainDb = 12f))
        val l = generateSine(1024, 44_100, 100.0)
        val r = l.copyOf()
        val origL = l.copyOf()
        dsp.processStereoBlock(l, r, l.size)
        for (i in l.indices) {
            assertEquals(origL[i], l[i], 0f)
        }
    }

    @Test
    fun eqBoostAndCut_measurablyAlterTargetBandEnergy() {
        val sr = 44_100
        val frames = 2048
        val raw = generateSine(frames, sr, 1000.0, amp = 0.2)
        val baseRms = rms(raw)

        val dspBoost = ViperPcmProcessor()
        dspBoost.configure(sr, 2)
        val boostBands = List(10) { if (it == 5) 9f else 0f } // 1kHz band
        dspBoost.updateConfig(ViperDspConfig(masterEnabled = true, eqEnabled = true, eqBandsDb = boostBands, limiterEnabled = false))
        val bL = raw.copyOf()
        val bR = raw.copyOf()
        dspBoost.processStereoBlock(bL, bR, frames)
        assertTrue("Expected 1kHz boost RMS > base RMS", rms(bL) > baseRms * 1.8)

        val dspCut = ViperPcmProcessor()
        dspCut.configure(sr, 2)
        val cutBands = List(10) { if (it == 5) -9f else 0f }
        dspCut.updateConfig(ViperDspConfig(masterEnabled = true, eqEnabled = true, eqBandsDb = cutBands, limiterEnabled = false))
        val cL = raw.copyOf()
        val cR = raw.copyOf()
        dspCut.processStereoBlock(cL, cR, frames)
        assertTrue("Expected 1kHz cut RMS < base RMS", rms(cL) < baseRms * 0.55)
    }

    @Test
    fun fullChainWithAllModulesAndPresets_staysFiniteAndProtected() {
        val sr = 48_000
        val frames = 2048
        val dsp = ViperPcmProcessor()
        dsp.configure(sr, 2)

        for (preset in ViperPresets) {
            dsp.updateConfig(preset.config.copy(masterEnabled = true))
            val l = generateSine(frames, sr, 60.0, amp = 0.85)
            val r = generateSine(frames, sr, 4000.0, amp = 0.85)
            dsp.processStereoBlock(l, r, frames)
            for (i in 0 until frames) {
                assertTrue("Left non-finite in ${preset.name}", l[i].isFinite())
                assertTrue("Right non-finite in ${preset.name}", r[i].isFinite())
                assertTrue("Left clipping in ${preset.name}: ${l[i]}", abs(l[i]) <= 1.0001f)
                assertTrue("Right clipping in ${preset.name}: ${r[i]}", abs(r[i]) <= 1.0001f)
            }
        }
    }

    @Test
    fun pcm16Interleaved_processesStereoCleanly() {
        val dsp = ViperPcmProcessor()
        dsp.configure(44_100, 2)
        dsp.updateConfig(ViperPresets.first { it.name == "ACG 燃曲" }.config)
        val frames = 512
        val src = ShortArray(frames * 2) { i ->
            (sin(2.0 * PI * 220.0 * (i / 2) / 44_100.0) * 12_000.0).toInt().toShort()
        }
        val dst = ShortArray(src.size)
        dsp.processPcm16Interleaved(src, dst, frames, 2)
        assertTrue(dst.any { it != 0.toShort() })
    }
}
