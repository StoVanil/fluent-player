package io.github.zennmn.fluentplayer.service

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import io.github.zennmn.fluentplayer.core.CrashLogStore
import io.github.zennmn.fluentplayer.core.dsp.ViperDspConfig
import io.github.zennmn.fluentplayer.core.dsp.ViperPcmProcessor
import io.github.zennmn.fluentplayer.core.dsp.floatToPcm16Dithered
import io.github.zennmn.fluentplayer.core.dsp.softClipSample
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger

/**
 * Media3 AudioProcessor bridging ExoPlayer's real-time PCM output directly into
 * [ViperPcmProcessor]. One instance MUST be created per ExoPlayer/AudioSink to
 * prevent concurrent state corruption during pipeline switches.
 *
 * Unsupported formats (>2 channels or non-PCM16/FLOAT) pass through untouched
 * with a single diagnostic warning instead of returning `NOT_SET`.
 */
@OptIn(UnstableApi::class)
class ViperAudioProcessor(
    initialConfig: ViperDspConfig = ViperDspConfig(),
) : BaseAudioProcessor() {
    private val dsp = ViperPcmProcessor()
    private val configVersion = AtomicInteger(0)
    private var appliedVersion = -1
    private val ditherState = longArrayOf(0x9E3779B97F4A7C15uL.toLong())

    @Volatile
    private var pendingConfig = initialConfig.normalized()

    @Volatile
    private var passthroughUnsupported = false
    private var warnedUnsupportedKey: String? = null

    private var scratchLeft = FloatArray(1024)
    private var scratchRight = FloatArray(1024)

    fun updateConfig(config: ViperDspConfig) {
        pendingConfig = config.normalized()
        configVersion.incrementAndGet()
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supportedEncoding = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val supportedChannels = inputAudioFormat.channelCount in 1..2
        if (!supportedEncoding || !supportedChannels || inputAudioFormat.sampleRate <= 0) {
            passthroughUnsupported = true
            val key = "${inputAudioFormat.channelCount}ch_enc${inputAudioFormat.encoding}_${inputAudioFormat.sampleRate}"
            if (warnedUnsupportedKey != key) {
                warnedUnsupportedKey = key
                CrashLogStore.recordError(
                    "ViperAudio",
                    "不支持的音频格式（ch=${inputAudioFormat.channelCount}, enc=${inputAudioFormat.encoding}, sr=${inputAudioFormat.sampleRate}），已自动直通",
                )
            }
            return inputAudioFormat
        }
        passthroughUnsupported = false
        dsp.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        dsp.updateConfig(pendingConfig)
        appliedVersion = configVersion.get()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val ver = configVersion.get()
        if (ver != appliedVersion) {
            appliedVersion = ver
            dsp.updateConfig(pendingConfig)
        }

        val out = replaceOutputBuffer(remaining)
        if (passthroughUnsupported || !pendingConfig.masterEnabled) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val channels = inputAudioFormat.channelCount
        val bytesPerSample = if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameSize = channels * bytesPerSample
        val frames = remaining / frameSize
        if (frames <= 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        if (scratchLeft.size < frames) {
            scratchLeft = FloatArray(frames)
            scratchRight = FloatArray(frames)
        }

        val useLimiter = pendingConfig.limiterEnabled
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            if (channels == 1) {
                for (i in 0 until frames) {
                    val v = inputBuffer.float
                    scratchLeft[i] = v
                    scratchRight[i] = v
                }
                dsp.processStereoBlock(scratchLeft, scratchRight, frames)
                for (i in 0 until frames) {
                    out.putFloat(if (useLimiter) scratchLeft[i] else softClipSample(scratchLeft[i]))
                }
            } else {
                for (i in 0 until frames) {
                    scratchLeft[i] = inputBuffer.float
                    scratchRight[i] = inputBuffer.float
                }
                dsp.processStereoBlock(scratchLeft, scratchRight, frames)
                for (i in 0 until frames) {
                    out.putFloat(if (useLimiter) scratchLeft[i] else softClipSample(scratchLeft[i]))
                    out.putFloat(if (useLimiter) scratchRight[i] else softClipSample(scratchRight[i]))
                }
            }
        } else {
            val inv = 1f / 32768f
            if (channels == 1) {
                for (i in 0 until frames) {
                    val v = inputBuffer.short * inv
                    scratchLeft[i] = v
                    scratchRight[i] = v
                }
                dsp.processStereoBlock(scratchLeft, scratchRight, frames)
                for (i in 0 until frames) {
                    val s = if (useLimiter) scratchLeft[i] else softClipSample(scratchLeft[i])
                    out.putShort(floatToPcm16Dithered(s, ditherState))
                }
            } else {
                for (i in 0 until frames) {
                    scratchLeft[i] = inputBuffer.short * inv
                    scratchRight[i] = inputBuffer.short * inv
                }
                dsp.processStereoBlock(scratchLeft, scratchRight, frames)
                for (i in 0 until frames) {
                    val sL = if (useLimiter) scratchLeft[i] else softClipSample(scratchLeft[i])
                    val sR = if (useLimiter) scratchRight[i] else softClipSample(scratchRight[i])
                    out.putShort(floatToPcm16Dithered(sL, ditherState))
                    out.putShort(floatToPcm16Dithered(sR, ditherState))
                }
            }
        }

        // Preserve any trailing unaligned bytes
        if (inputBuffer.hasRemaining()) {
            out.put(inputBuffer)
        }
        out.flip()
    }

    override fun onFlush() {
        dsp.resetState()
    }

    override fun onReset() {
        dsp.resetState()
        passthroughUnsupported = false
    }
}
