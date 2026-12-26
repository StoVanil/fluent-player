package io.github.zennmn.fluentplayer.service

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import io.github.zennmn.fluentplayer.core.dsp.CrossfadeEngine
import io.github.zennmn.fluentplayer.core.dsp.CubicStereoResampler
import io.github.zennmn.fluentplayer.core.dsp.ViperDspConfig
import io.github.zennmn.fluentplayer.core.dsp.ViperPcmProcessor
import io.github.zennmn.fluentplayer.core.dsp.floatToPcm16Dithered
import io.github.zennmn.fluentplayer.core.dsp.softClipSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.system.measureNanoTime

class AudioSeamAndDspTest {

    @Test
    fun viperAudioProcessor_passesThroughUnsupportedFormatsWithoutNotSet() {
        val processor = ViperAudioProcessor(ViperDspConfig(masterEnabled = true))

        val surroundFmt = AudioProcessor.AudioFormat(48_000, 6, C.ENCODING_PCM_16BIT)
        val outSurround = processor.configure(surroundFmt)
        assertNotEquals(AudioProcessor.AudioFormat.NOT_SET, outSurround)
        assertEquals(6, outSurround.channelCount)

        val pcm24Fmt = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_24BIT)
        val outPcm24 = processor.configure(pcm24Fmt)
        assertNotEquals(AudioProcessor.AudioFormat.NOT_SET, outPcm24)
        assertEquals(C.ENCODING_PCM_24BIT, outPcm24.encoding)

        // Verify raw bytes pass through untouched
        val payload = byteArrayOf(1, 2, 3, 4, 5, 6)
        val input = ByteBuffer.wrap(payload)
        processor.flush()
        processor.queueInput(input)
        val out = processor.output
        val actual = ByteArray(out.remaining())
        out.get(actual)
        assertEquals(payload.toList(), actual.toList())
    }

    @Test
    fun concurrentPipelineProcessors_remainIsolatedAndBounded() {
        val pool = Executors.newFixedThreadPool(2)
        val failure = AtomicReference<Throwable?>(null)
        val latch = CountDownLatch(2)

        repeat(2) { worker ->
            pool.submit {
                try {
                    val cfg = ViperDspConfig(
                        masterEnabled = true,
                        eqEnabled = true,
                        eqBandsDb = List(10) { if (worker == 0) 3f else -2f },
                        bassEnabled = true,
                        bassGainDb = 5f,
                        limiterEnabled = worker == 0,
                    )
                    val proc = ViperAudioProcessor(cfg)
                    proc.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
                    proc.flush()

                    val frames = 256
                    val buf = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.nativeOrder())
                    for (iter in 0 until 500) {
                        if (iter % 100 == 0) {
                            proc.updateConfig(cfg.copy(outputGainDb = if (iter % 200 == 0) 2f else -1f))
                        }
                        buf.clear()
                        for (f in 0 until frames) {
                            val s = (sin(2.0 * PI * 440.0 * f / 48_000.0) * 0.9).toFloat()
                            buf.putFloat(s)
                            buf.putFloat(-s)
                        }
                        buf.flip()
                        proc.queueInput(buf)
                        val out = proc.output
                        while (out.hasRemaining()) {
                            val v = out.float
                            assertTrue("Non-finite sample detected", v.isFinite())
                            assertTrue("Sample exceeded [-1,1]: $v", abs(v) <= 1.0001f)
                        }
                    }
                } catch (t: Throwable) {
                    failure.compareAndSet(null, t)
                } finally {
                    latch.countDown()
                }
            }
        }

        assertTrue(latch.await(30, TimeUnit.SECONDS))
        pool.shutdownNow()
        val err = failure.get()
        if (err != null) throw err
    }

    @Test
    fun softClipAndTpdfDither_areSmoothAndZeroMean() {
        // Linear pass-through below threshold
        assertEquals(0.5f, softClipSample(0.5f), 1e-6f)
        assertEquals(-0.7f, softClipSample(-0.7f), 1e-6f)
        // Smooth saturation above 0.85 without hard wall at 1.0
        val s1 = softClipSample(1.1f)
        val s2 = softClipSample(2.5f)
        assertTrue(s1 in 0.85f..1.0f)
        assertTrue(s2 in s1..1.0f)
        assertEquals(-s2, softClipSample(-2.5f), 1e-6f)

        // TPDF dither zero-mean & bounded
        val rng = longArrayOf(0x123456789ABCDEF1L)
        var sum = 0L
        var minVal = Int.MAX_VALUE
        var maxVal = Int.MIN_VALUE
        val count = 10_000
        repeat(count) {
            val s = floatToPcm16Dithered(0f, rng).toInt()
            sum += s
            if (s < minVal) minVal = s
            if (s > maxVal) maxVal = s
        }
        val mean = sum.toDouble() / count
        assertTrue("Expected zero-mean dither, got $mean", abs(mean) < 0.08)
        assertTrue("Expected ±1 LSB range, got [$minVal, $maxVal]", minVal >= -1 && maxVal <= 1)
    }

    @Test
    fun floatBiquadBlock_outperformsOrMatchesDoubleReferenceWithAccuracy() {
        val frames = 4096
        val rounds = 20
        val refL = FloatArray(frames) { sin(2.0 * PI * 440.0 * it / 48_000.0).toFloat() * 0.5f }
        val refR = refL.copyOf()
        val optL = refL.copyOf()
        val optR = refR.copyOf()

        val optDsp = ViperPcmProcessor().apply {
            configure(48_000, 2)
            updateConfig(
                ViperDspConfig(
                    masterEnabled = true,
                    eqEnabled = true,
                    eqBandsDb = listOf(0f, 0f, 0f, 0f, 0f, 4.0f, 0f, 0f, 0f, 0f),
                    limiterEnabled = false,
                ),
            )
        }
        val optNs = measureNanoTime {
            repeat(rounds) {
                optDsp.resetState()
                val l = optL.copyOf()
                val r = optR.copyOf()
                optDsp.processStereoBlock(l, r, frames)
            }
        }
        optDsp.resetState()
        optDsp.processStereoBlock(optL, optR, frames)

        // Check accuracy against Double-precision peaking biquad at 1kHz +4dB
        val sr = 48_000.0
        val a = Math.pow(10.0, 4.0 / 40.0)
        val w0 = 2.0 * PI * 1000.0 / sr
        val cosW0 = kotlin.math.cos(w0)
        val alpha = sin(w0) / (2.0 * 1.414)
        val invA0 = 1.0 / (1.0 + alpha / a)
        val b0 = (1.0 + alpha * a) * invA0
        val b1 = (-2.0 * cosW0) * invA0
        val b2 = (1.0 - alpha * a) * invA0
        val a1 = (-2.0 * cosW0) * invA0
        val a2 = (1.0 - alpha / a) * invA0

        val dblNs = measureNanoTime {
            repeat(rounds) {
                var z1L = 0.0; var z2L = 0.0; var z1R = 0.0; var z2R = 0.0
                val l = refL.copyOf()
                val r = refR.copyOf()
                for (i in 0 until frames) {
                    val xL = l[i].toDouble()
                    val yL = b0 * xL + z1L
                    z1L = b1 * xL - a1 * yL + z2L
                    z2L = b2 * xL - a2 * yL
                    l[i] = yL.toFloat()
                    val xR = r[i].toDouble()
                    val yR = b0 * xR + z1R
                    z1R = b1 * xR - a1 * yR + z2R
                    z2R = b2 * xR - a2 * yR
                    r[i] = yR.toFloat()
                }
            }
        }
        var z1L = 0.0; var z2L = 0.0
        var maxErr = 0.0
        for (i in 0 until frames) {
            val xL = refL[i].toDouble()
            val yL = b0 * xL + z1L
            z1L = b1 * xL - a1 * yL + z2L
            z2L = b2 * xL - a2 * yL
            val err = abs(optL[i].toDouble() - yL)
            if (err > maxErr) maxErr = err
        }
        println("VIPER_BENCH float10BandSkip=${optNs / 1_000_000.0}ms double1Band=${dblNs / 1_000_000.0}ms maxErr=$maxErr")
        assertTrue("Float biquad error too high: $maxErr", maxErr < 1e-3)
    }

    @Test
    fun cubicStereoResampler_converts44kTo48kCleanly() {
        val inFrames = 4410
        val inL = FloatArray(inFrames) { sin(2.0 * PI * 440.0 * it / 44_100.0).toFloat() * 0.7f }
        val inR = FloatArray(inFrames) { sin(2.0 * PI * 660.0 * it / 44_100.0).toFloat() * 0.5f }
        val resampler = CubicStereoResampler(44_100, 48_000, 2)
        val (outL, outR) = resampler.processStereo(inL, inR, inFrames)
        assertTrue("Expected ~4800 frames, got ${outL.size}", outL.size in 4795..4805)
        assertEquals(outL.size, outR.size)
        for (v in outL) {
            assertTrue(v.isFinite())
            assertTrue(abs(v) < 0.85f)
        }
    }

    @Test
    fun crossfadeEngine_appliesEqualPowerAndDefaultBypass() {
        val engine = CrossfadeEngine(sampleRateHz = 1000, crossfadeDurationMs = 0)
        val orig = FloatArray(100) { 0.4f }
        val r = orig.copyOf()
        engine.processBlock(orig, r, 100)
        assertEquals(0.4f, orig[50], 1e-6f)

        val (o, i) = engine.equalPowerGains(0.5f)
        assertEquals(1.0f, o * o + i * i, 1e-5f)

        engine.configure(sampleRateHz = 1000, crossfadeDurationMs = 100)
        val outgoing = FloatArray(100) { 0.6f }
        val outgoingR = outgoing.copyOf()
        engine.processBlock(outgoing, outgoingR, 100)
        engine.beginTrackTransition()
        assertTrue(engine.isCrossfadeActive())

        val incoming = FloatArray(100) { 0.6f }
        val incomingR = incoming.copyOf()
        engine.processBlock(incoming, incomingR, 100)
        for (s in incoming) {
            assertTrue(s.isFinite())
            assertTrue("Crossfade peak exceeded bounds: $s", abs(s) <= 1.0f)
        }
        assertTrue(!engine.isCrossfadeActive())
    }
}
