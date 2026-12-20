package io.github.zennmn.fluentplayer.service

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import io.github.zennmn.fluentplayer.core.dsp.ViperDspConfig
import io.github.zennmn.fluentplayer.core.dsp.ViperPcmProcessor
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger

/**
 * Media3 AudioProcessor bridging ExoPlayer's real-time PCM output directly into
 * [ViperPcmProcessor]. When [ViperDspConfig.masterEnabled] is false, audio passes
 * through with minimal overhead so toggling ViPER4Android is instantaneous.
 */
@OptIn(UnstableApi::class)
class ViperAudioProcessor : BaseAudioProcessor() {
    private val dsp = ViperPcmProcessor()
    private val configVersion = AtomicInteger(0)
    private var appliedVersion = -1

    @Volatile
    private var pendingConfig = ViperDspConfig()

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
        if (!supportedEncoding || !supportedChannels) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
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
        if (!pendingConfig.masterEnabled) {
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

        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            if (channels == 1) {
                for (i in 0 until frames) {
                    val v = inputBuffer.float
                    scratchLeft[i] = v
                    scratchRight[i] = v
                }
                dsp.processStereoBlock(scratchLeft, scratchRight, frames)
                for (i in 0 until frames) {
                    out.putFloat(scratchLeft[i])
                }
            } else {
                for (i in 0 until frames) {
                    scratchLeft[i] = inputBuffer.float
                    scratchRight[i] = inputBuffer.float
                }
                dsp.processStereoBlock(scratchLeft, scratchRight, frames)
                for (i in 0 until frames) {
                    out.putFloat(scratchLeft[i])
                    out.putFloat(scratchRight[i])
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
                    out.putShort((scratchLeft[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                }
            } else {
                for (i in 0 until frames) {
                    scratchLeft[i] = inputBuffer.short * inv
                    scratchRight[i] = inputBuffer.short * inv
                }
                dsp.processStereoBlock(scratchLeft, scratchRight, frames)
                for (i in 0 until frames) {
                    out.putShort((scratchLeft[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                    out.putShort((scratchRight[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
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
    }
}
