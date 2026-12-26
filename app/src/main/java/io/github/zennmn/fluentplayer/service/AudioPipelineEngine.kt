package io.github.zennmn.fluentplayer.service

import android.media.AudioDeviceInfo
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import io.github.zennmn.fluentplayer.core.CrashLogStore
import io.github.zennmn.fluentplayer.core.dsp.CrossfadeEngine
import io.github.zennmn.fluentplayer.core.dsp.CubicStereoResampler
import io.github.zennmn.fluentplayer.core.dsp.floatToPcm16Dithered
import io.github.zennmn.fluentplayer.core.dsp.softClipSample
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class AudioOutputPipeline(
    val id: String,
    val label: String,
    val desc: String,
) {
    AUDIO_TRACK("audiotrack", "AudioTrack", "Android 官方 Java 音频管线，兼容性最佳"),
    OPENSL_ES("opensles", "OpenSL ES", "NDK 底层 OpenSL ES 低延迟原生输出"),
    AAUDIO("aaudio", "AAudio", "Android 8+ 现代高性能原生音频管线");

    companion object {
        fun fromId(id: String?): AudioOutputPipeline =
            entries.firstOrNull { it.id == id } ?: AUDIO_TRACK
    }
}

object FluentNativeAudioBridge {
    val isNativeAvailable: Boolean = runCatching {
        System.loadLibrary("fluent_audio")
        true
    }.getOrDefault(false)

    external fun nativeCreate(
        sampleRate: Int,
        channelCount: Int,
        isFloat: Boolean,
        backend: Int,
        exclusive: Boolean,
        deviceId: Int,
    ): Long

    external fun nativeWrite(handle: Long, buffer: ByteBuffer, offset: Int, length: Int): Int
    external fun nativePlay(handle: Long)
    external fun nativePause(handle: Long)
    external fun nativeFlush(handle: Long)
    external fun nativeClearError(handle: Long)
    external fun nativeRelease(handle: Long)
    external fun nativeSetVolume(handle: Long, volume: Float)
    external fun nativeGetPositionFrames(handle: Long): Long
    external fun nativeGetBufferedFrames(handle: Long): Long
    external fun nativeGetOutputSampleRate(handle: Long): Int
    external fun nativeIsExclusiveActive(handle: Long): Boolean
    external fun nativeHasError(handle: Long): Boolean

    const val BACKEND_OPENSL_ES = 1
    const val BACKEND_AAUDIO = 2
}

/**
 * Custom Media3 [AudioSink] supporting AudioTrack (delegated), OpenSL ES, and AAudio
 * (with optional Exclusive Mode and seamless fallback to [DefaultAudioSink] when needed).
 */
@OptIn(UnstableApi::class)
class NativePcmAudioSink(
    private val pipeline: AudioOutputPipeline,
    private val exclusiveMode: Boolean,
    private val fallbackSink: DefaultAudioSink,
    private val viperProcessor: AudioProcessor,
    private val onStatusChanged: (String) -> Unit,
) : AudioSink {

    private var listener: AudioSink.Listener? = null
    private var usingFallback = pipeline == AudioOutputPipeline.AUDIO_TRACK || !FluentNativeAudioBridge.isNativeAvailable
    private var nativeHandle: Long = 0L
    private var sampleRate = 48_000
    private var outputSampleRate = 48_000
    private var channelCount = 2
    private var isFloat = false
    private var bytesPerFrame = 4
    private var preferredDeviceId = 0
    private var lastConfiguredFormat: Format? = null
    private var lastSpecifiedBufferSize = 0
    private var lastOutputChannels: IntArray? = null
    private var errorRecoveryAttempted = false
    private var resampler: CubicStereoResampler? = null
    private val crossfadeEngine = CrossfadeEngine()
    private val ditherRng = longArrayOf(0xD6E8FEB86659FD93uL.toLong())
    @Volatile
    private var gaplessEnabled = false
    @Volatile
    private var crossfadeDurationMs = 0
    private var playbackParameters = PlaybackParameters.DEFAULT
    private var volume = 1f
    private var playing = false
    private var startPositionUs = 0L
    private var baseMediaPositionUs = 0L
    private var submittedBytes = 0L
    private var streamEnded = false
    private var audioSessionId = C.AUDIO_SESSION_ID_UNSET
    private var audioAttributes = AudioAttributes.DEFAULT
    private var activeDirectBuffer: ByteBuffer? = null
    private var activeInputBuffer: ByteBuffer? = null
    private var lastPendingInputPtsUs = 0L

    private val sonicProcessor = SonicAudioProcessor()
    private var sonicActive = false
    private var viperActive = false

    fun updateSeamlessConfig(gapless: Boolean, crossfadeMs: Int) {
        gaplessEnabled = gapless
        crossfadeDurationMs = crossfadeMs.coerceIn(0, 12_000)
        crossfadeEngine.configure(outputSampleRate, crossfadeDurationMs)
    }

    fun prepareTrackTransition() {
        if (crossfadeDurationMs > 0) {
            crossfadeEngine.beginTrackTransition()
        }
    }

    override fun setListener(listener: AudioSink.Listener) {
        this.listener = listener
        fallbackSink.setListener(listener)
    }

    override fun setPlayerId(playerId: PlayerId?) {
        fallbackSink.setPlayerId(playerId)
    }

    override fun setClock(clock: Clock) {
        fallbackSink.setClock(clock)
    }

    override fun supportsFormat(format: Format): Boolean = fallbackSink.supportsFormat(format)

    override fun getFormatSupport(format: Format): Int = fallbackSink.getFormatSupport(format)

    override fun getFormatOffloadSupport(format: Format): AudioOffloadSupport =
        if (usingFallback) fallbackSink.getFormatOffloadSupport(format)
        else AudioOffloadSupport.DEFAULT_UNSUPPORTED

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        if (usingFallback || nativeHandle == 0L) {
            return fallbackSink.getCurrentPositionUs(sourceEnded)
        }
        val frames = FluentNativeAudioBridge.nativeGetPositionFrames(nativeHandle)
        val deltaUs = if (outputSampleRate > 0) (frames * 1_000_000L) / outputSampleRate else 0L
        return baseMediaPositionUs + deltaUs
    }

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        lastConfiguredFormat = inputFormat
        lastSpecifiedBufferSize = specifiedBufferSize
        lastOutputChannels = outputChannels
        errorRecoveryAttempted = false

        if (pipeline == AudioOutputPipeline.AUDIO_TRACK || !FluentNativeAudioBridge.isNativeAvailable) {
            switchToFallback("AudioTrack · 标准输出")
            fallbackSink.configure(inputFormat, specifiedBufferSize, outputChannels)
            return
        }

        val isRawPcm = inputFormat.sampleMimeType == MimeTypes.AUDIO_RAW &&
            inputFormat.channelCount in 1..2 &&
            Util.isEncodingLinearPcm(inputFormat.pcmEncoding) &&
            (inputFormat.pcmEncoding == C.ENCODING_PCM_16BIT ||
                (pipeline == AudioOutputPipeline.AAUDIO && inputFormat.pcmEncoding == C.ENCODING_PCM_FLOAT))

        if (!isRawPcm || inputFormat.sampleRate <= 0) {
            switchToFallback("${pipeline.label} 不支持该格式 · 已回退 AudioTrack")
            fallbackSink.configure(inputFormat, specifiedBufferSize, outputChannels)
            return
        }

        releaseNative()
        sampleRate = inputFormat.sampleRate
        outputSampleRate = sampleRate
        channelCount = inputFormat.channelCount
        isFloat = inputFormat.pcmEncoding == C.ENCODING_PCM_FLOAT
        bytesPerFrame = Util.getPcmFrameSize(inputFormat.pcmEncoding, channelCount)
        submittedBytes = 0L
        startPositionUs = 0L
        baseMediaPositionUs = 0L
        streamEnded = false

        val backend = if (pipeline == AudioOutputPipeline.AAUDIO) {
            FluentNativeAudioBridge.BACKEND_AAUDIO
        } else {
            FluentNativeAudioBridge.BACKEND_OPENSL_ES
        }
        val handle = runCatching {
            FluentNativeAudioBridge.nativeCreate(sampleRate, channelCount, isFloat, backend, exclusiveMode, preferredDeviceId)
        }.getOrDefault(0L)

        if (handle == 0L) {
            CrashLogStore.recordError("AudioPipeline", "${pipeline.label} nativeCreate failed (rate=$sampleRate, ch=$channelCount, float=$isFloat, exclusive=$exclusiveMode, dev=$preferredDeviceId)")
            switchToFallback("${pipeline.label} 初始化失败 · 已回退 AudioTrack")
            fallbackSink.configure(inputFormat, specifiedBufferSize, outputChannels)
            return
        }

        nativeHandle = handle
        usingFallback = false
        val actualRate = runCatching { FluentNativeAudioBridge.nativeGetOutputSampleRate(handle) }.getOrDefault(sampleRate)
        outputSampleRate = if (actualRate > 0) actualRate else sampleRate
        resampler = if (outputSampleRate != sampleRate) {
            CubicStereoResampler(sampleRate, outputSampleRate, channelCount)
        } else {
            null
        }
        crossfadeEngine.configure(outputSampleRate, crossfadeDurationMs)
        FluentNativeAudioBridge.nativeSetVolume(handle, volume)
        configureProcessors()
        val exclusiveActive = pipeline == AudioOutputPipeline.AAUDIO &&
            FluentNativeAudioBridge.nativeIsExclusiveActive(handle)
        val rateTag = if (outputSampleRate != sampleRate) {
            "${sampleRate / 1000.0}→${outputSampleRate / 1000.0} kHz 重采样"
        } else {
            "${outputSampleRate / 1000.0} kHz"
        }.replace(".0", "")
        val status = when {
            pipeline == AudioOutputPipeline.OPENSL_ES -> "OpenSL ES · 原生输出 ($rateTag)"
            exclusiveActive -> "AAudio · 独占模式已激活 ($rateTag)"
            exclusiveMode -> "AAudio · 共享模式（设备不支持独占 · $rateTag）"
            else -> "AAudio · 共享模式 ($rateTag)"
        }
        onStatusChanged(status)
    }

    private fun configureProcessors() {
        val pcmFmt = AudioProcessor.AudioFormat(
            sampleRate,
            channelCount,
            if (isFloat) C.ENCODING_PCM_FLOAT else C.ENCODING_PCM_16BIT,
        )
        viperActive = runCatching {
            viperProcessor.configure(pcmFmt)
            viperProcessor.flush()
            viperProcessor.isActive
        }.getOrDefault(false)
        sonicActive = runCatching {
            sonicProcessor.setSpeed(playbackParameters.speed)
            sonicProcessor.setPitch(playbackParameters.pitch)
            sonicProcessor.configure(pcmFmt)
            sonicProcessor.flush()
            sonicProcessor.isActive
        }.getOrDefault(false)
    }

    private fun switchToFallback(reason: String) {
        releaseNative()
        usingFallback = true
        onStatusChanged(reason)
    }

    override fun play() {
        playing = true
        if (usingFallback || nativeHandle == 0L) {
            fallbackSink.play()
            return
        }
        FluentNativeAudioBridge.nativePlay(nativeHandle)
        listener?.onPositionAdvancing(System.currentTimeMillis())
    }

    override fun handleDiscontinuity() {
        if (usingFallback || nativeHandle == 0L) {
            fallbackSink.handleDiscontinuity()
            return
        }
        startPositionUs = lastPendingInputPtsUs
    }

    override fun handleBuffer(
        buffer: ByteBuffer,
        presentationTimeUs: Long,
        encodedAccessUnitCount: Int,
    ): Boolean {
        if (usingFallback || nativeHandle == 0L) {
            return fallbackSink.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        }
        if (FluentNativeAudioBridge.nativeHasError(nativeHandle)) {
            if (!errorRecoveryAttempted && lastConfiguredFormat != null) {
                errorRecoveryAttempted = true
                runCatching { FluentNativeAudioBridge.nativeClearError(nativeHandle) }
                CrashLogStore.recordError("AudioPipeline", "${pipeline.label} stream error detected, attempting native reopen")
                configure(lastConfiguredFormat!!, lastSpecifiedBufferSize, lastOutputChannels)
                if (playing && nativeHandle != 0L) {
                    FluentNativeAudioBridge.nativePlay(nativeHandle)
                }
            } else {
                listener?.onAudioSinkError(IllegalStateException("${pipeline.label} stream error"))
                return false
            }
        }
        if (submittedBytes == 0L) {
            baseMediaPositionUs = presentationTimeUs
        }
        lastPendingInputPtsUs = presentationTimeUs

        // Pass through ViPER DSP, Sonic speed processor, optional CubicStereoResampler & CrossfadeEngine
        if (activeDirectBuffer == null || !activeDirectBuffer!!.hasRemaining()) {
            var working = buffer
            if (viperActive) {
                viperProcessor.queueInput(working)
                working = viperProcessor.output
            }
            if (sonicActive) {
                sonicProcessor.queueInput(working)
                working = sonicProcessor.output
            }
            if (!working.hasRemaining()) {
                return !buffer.hasRemaining()
            }
            val needsStage = resampler != null || crossfadeDurationMs > 0
            val direct = if (!needsStage && working.isDirect) {
                working
            } else if (!needsStage) {
                val needed = working.remaining()
                val reusable = activeInputBuffer?.takeIf { it.capacity() >= needed }
                    ?: ByteBuffer.allocateDirect(needed).order(ByteOrder.nativeOrder()).also { activeInputBuffer = it }
                reusable.clear()
                reusable.put(working)
                reusable.flip()
                reusable
            } else {
                applyResampleAndCrossfade(working)
            }
            activeDirectBuffer = direct
        }

        val toWrite = activeDirectBuffer ?: return true
        val written = FluentNativeAudioBridge.nativeWrite(
            nativeHandle,
            toWrite,
            toWrite.position(),
            toWrite.remaining(),
        )
        if (written < 0) {
            CrashLogStore.recordError("AudioPipeline", "${pipeline.label} nativeWrite error=$written")
            listener?.onAudioSinkError(IllegalStateException("${pipeline.label} write error=$written"))
            return false
        }
        if (written > 0) {
            toWrite.position(toWrite.position() + written)
            submittedBytes += written
        }
        return !toWrite.hasRemaining() && !buffer.hasRemaining()
    }

    override fun playToEndOfStream() {
        streamEnded = true
        if (usingFallback || nativeHandle == 0L) {
            fallbackSink.playToEndOfStream()
        } else {
            if (sonicActive) sonicProcessor.queueEndOfStream()
            if (viperActive) viperProcessor.queueEndOfStream()
        }
    }

    override fun isEnded(): Boolean {
        if (usingFallback || nativeHandle == 0L) return fallbackSink.isEnded
        if (!streamEnded) return false
        val framesSubmitted = if (bytesPerFrame > 0) submittedBytes / bytesPerFrame else 0L
        val framesRead = FluentNativeAudioBridge.nativeGetPositionFrames(nativeHandle)
        return framesRead >= framesSubmitted - (outputSampleRate / 40)
    }

    override fun hasPendingData(): Boolean {
        if (usingFallback || nativeHandle == 0L) return fallbackSink.hasPendingData()
        val buffered = FluentNativeAudioBridge.nativeGetBufferedFrames(nativeHandle)
        return buffered > 0L
    }

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        this.playbackParameters = playbackParameters
        if (usingFallback || nativeHandle == 0L) {
            fallbackSink.setPlaybackParameters(playbackParameters)
        } else {
            configureProcessors()
        }
    }

    override fun getPlaybackParameters(): PlaybackParameters =
        if (usingFallback || nativeHandle == 0L) fallbackSink.playbackParameters else playbackParameters

    override fun setSkipSilenceEnabled(skipSilenceEnabled: Boolean) {
        fallbackSink.setSkipSilenceEnabled(skipSilenceEnabled)
    }

    override fun getSkipSilenceEnabled(): Boolean = fallbackSink.skipSilenceEnabled

    override fun setAudioAttributes(audioAttributes: AudioAttributes) {
        this.audioAttributes = audioAttributes
        fallbackSink.setAudioAttributes(audioAttributes)
    }

    override fun getAudioAttributes(): AudioAttributes? =
        if (usingFallback) fallbackSink.audioAttributes else audioAttributes

    override fun setAudioSessionId(audioSessionId: Int) {
        this.audioSessionId = audioSessionId
        fallbackSink.setAudioSessionId(audioSessionId)
    }

    override fun setAuxEffectInfo(auxEffectInfo: AuxEffectInfo) {
        fallbackSink.setAuxEffectInfo(auxEffectInfo)
    }

    override fun setPreferredDevice(audioDeviceInfo: AudioDeviceInfo?) {
        fallbackSink.setPreferredDevice(audioDeviceInfo)
        val newDeviceId = audioDeviceInfo?.id ?: 0
        if (newDeviceId == preferredDeviceId) return
        preferredDeviceId = newDeviceId
        if (pipeline == AudioOutputPipeline.AAUDIO && !usingFallback && lastConfiguredFormat != null) {
            val wasPlaying = playing
            val fmt = lastConfiguredFormat!!
            configure(fmt, lastSpecifiedBufferSize, lastOutputChannels)
            if (wasPlaying && !usingFallback && nativeHandle != 0L) {
                FluentNativeAudioBridge.nativePlay(nativeHandle)
            }
        }
    }

    override fun enableTunnelingV21() {
        fallbackSink.enableTunnelingV21()
    }

    override fun disableTunneling() {
        fallbackSink.disableTunneling()
    }

    override fun setVolume(volume: Float) {
        this.volume = volume.coerceIn(0f, 1f)
        fallbackSink.setVolume(this.volume)
        if (nativeHandle != 0L) {
            FluentNativeAudioBridge.nativeSetVolume(nativeHandle, this.volume)
        }
    }

    override fun pause() {
        playing = false
        if (usingFallback || nativeHandle == 0L) {
            fallbackSink.pause()
        } else {
            FluentNativeAudioBridge.nativePause(nativeHandle)
        }
    }

    override fun flush() {
        activeDirectBuffer = null
        submittedBytes = 0L
        streamEnded = false
        resampler?.reset()
        if (usingFallback || nativeHandle == 0L) {
            fallbackSink.flush()
        } else {
            runCatching { viperProcessor.flush() }
            runCatching { sonicProcessor.flush() }
            if (crossfadeDurationMs > 0 && gaplessEnabled) {
                crossfadeEngine.beginTrackTransition()
            } else {
                FluentNativeAudioBridge.nativeFlush(nativeHandle)
            }
        }
    }

    override fun reset() {
        releaseNative()
        activeDirectBuffer = null
        submittedBytes = 0L
        streamEnded = false
        resampler?.reset()
        crossfadeEngine.clearAll()
        fallbackSink.reset()
    }

    private fun applyResampleAndCrossfade(working: ByteBuffer): ByteBuffer {
        val sampleBytes = if (isFloat) 4 else 2
        val frameBytes = channelCount * sampleBytes
        val inFrames = working.remaining() / frameBytes
        if (inFrames <= 0) {
            val empty = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
            return empty
        }
        val inL = FloatArray(inFrames)
        val inR = FloatArray(inFrames)
        val inv = 1f / 32768f
        if (isFloat) {
            for (i in 0 until inFrames) {
                inL[i] = working.float
                inR[i] = if (channelCount == 1) inL[i] else working.float
            }
        } else {
            for (i in 0 until inFrames) {
                inL[i] = working.short * inv
                inR[i] = if (channelCount == 1) inL[i] else working.short * inv
            }
        }
        val (resL, resR) = resampler?.processStereo(inL, inR, inFrames) ?: (inL to inR)
        val outFrames = resL.size
        if (crossfadeDurationMs > 0) {
            crossfadeEngine.processBlock(resL, resR, outFrames)
        }
        val outBytes = outFrames * frameBytes
        val reusable = activeInputBuffer?.takeIf { it.capacity() >= outBytes }
            ?: ByteBuffer.allocateDirect(outBytes).order(ByteOrder.nativeOrder()).also { activeInputBuffer = it }
        reusable.clear()
        if (isFloat) {
            for (i in 0 until outFrames) {
                reusable.putFloat(softClipSample(resL[i]))
                if (channelCount > 1) reusable.putFloat(softClipSample(resR[i]))
            }
        } else {
            for (i in 0 until outFrames) {
                reusable.putShort(floatToPcm16Dithered(softClipSample(resL[i]), ditherRng))
                if (channelCount > 1) reusable.putShort(floatToPcm16Dithered(softClipSample(resR[i]), ditherRng))
            }
        }
        reusable.flip()
        return reusable
    }

    private fun releaseNative() {
        val h = nativeHandle
        nativeHandle = 0L
        if (h != 0L) {
            runCatching { FluentNativeAudioBridge.nativeRelease(h) }
        }
    }
}
