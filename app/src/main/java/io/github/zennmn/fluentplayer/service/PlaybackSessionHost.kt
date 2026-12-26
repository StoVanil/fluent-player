package io.github.zennmn.fluentplayer.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import io.github.zennmn.fluentplayer.MainActivity
import io.github.zennmn.fluentplayer.core.CrashLogStore
import io.github.zennmn.fluentplayer.core.PlaybackQueueState
import io.github.zennmn.fluentplayer.core.RepeatMode
import io.github.zennmn.fluentplayer.core.TrackItem
import io.github.zennmn.fluentplayer.core.dsp.ViperDspConfig
import io.github.zennmn.fluentplayer.widget.FluentMusicWidgetProvider
import io.github.zennmn.fluentplayer.core.runCatchingCancellable
import io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality
import io.github.zennmn.fluentplayer.core.ncm.NcmClient
import io.github.zennmn.fluentplayer.core.ncm.NcmSongUrl
import io.github.zennmn.fluentplayer.core.ncm.NcmUrlPrefetchCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.UnknownHostException

/**
 * Pure helper computing remaining sleep timer milliseconds from monotonic elapsed realtime.
 */
fun computeRemainingSleepTimerMs(deadlineElapsedMs: Long, nowElapsedMs: Long): Long {
    if (deadlineElapsedMs <= 0L) return 0L
    return (deadlineElapsedMs - nowElapsedMs).coerceAtLeast(0L)
}

/**
 * Application-scoped Media3 playback & MediaSession host so playback, audio focus,
 * becoming-noisy handling (headset unplug), and system media controls survive
 * Activity recreation and backgrounding cleanly.
 */
@OptIn(UnstableApi::class)
object PlaybackSessionHost {
    private const val ACTION_SLEEP_TIMER_FIRED = "io.github.zennmn.fluentplayer.ACTION_SLEEP_TIMER_FIRED"
    private const val SLEEP_TIMER_REQUEST_CODE = 0x51EE
    private val mainHandler = Handler(Looper.getMainLooper())
    val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val urlPrefetchCache = NcmUrlPrefetchCache()
    private val pipelineSwitchLock = Any()

    @Volatile
    var latestViperConfig: ViperDspConfig = ViperDspConfig()
        private set

    @Volatile
    private var activeViperProcessor: ViperAudioProcessor? = null

    @Volatile
    private var activeNativeSink: NativePcmAudioSink? = null

    @Volatile
    var gaplessEnabled: Boolean = false
        private set

    @Volatile
    var crossfadeDurationMs: Int = 0
        private set

    fun updateViperConfig(config: ViperDspConfig) {
        val normalized = config.normalized()
        latestViperConfig = normalized
        activeViperProcessor?.updateConfig(normalized)
    }

    fun updateSeamlessConfig(gapless: Boolean, crossfadeMs: Int) {
        gaplessEnabled = gapless
        crossfadeDurationMs = crossfadeMs.coerceIn(0, 12_000)
        activeNativeSink?.updateSeamlessConfig(gaplessEnabled, crossfadeDurationMs)
    }

    fun prepareTrackTransition() {
        activeNativeSink?.prepareTrackTransition()
    }

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var exoPlayer: ExoPlayer? = null

    @Volatile
    private var forwardingPlayer: QueueForwardingPlayer? = null

    @Volatile
    private var mediaSession: MediaLibraryService.MediaLibrarySession? = null

    @Volatile
    private var libraryServiceRef: MediaLibraryService? = null

    @Volatile
    var syncedLocalLibrary: List<TrackItem> = emptyList()

    @Volatile
    var syncedFavoriteTracks: List<TrackItem> = emptyList()

    fun attachLibraryService(service: MediaLibraryService) {
        libraryServiceRef = service
    }

    fun detachLibraryService(service: MediaLibraryService) {
        if (libraryServiceRef === service) {
            libraryServiceRef = null
        }
    }

    @Volatile
    private var pendingArtworkMediaId: String? = null

    @Volatile
    private var pendingArtworkBytes: ByteArray? = null

    @Volatile
    private var transitionWakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var transitionWifiLock: WifiManager.WifiLock? = null

    @Volatile
    private var backgroundAdvanceJob: Job? = null

    @Volatile
    private var upcomingPrefetchJob: Job? = null

    @Volatile
    private var sleepTimerMonitorJob: Job? = null

    @Volatile
    private var sleepTimerReceiverRegistered: Boolean = false

    @Volatile
    private var backgroundConsecutiveFailures: Int = 0

    @Volatile
    private var lastBackgroundErrorTrackId: String? = null

    @Volatile
    var sleepTimerDeadlineElapsedMs: Long = 0L
        private set

    @Volatile
    var sleepTimerStopAfterCurrent: Boolean = false
        private set

    @Volatile
    var isTransitioning: Boolean = false

    @Volatile
    var syncedQueue: PlaybackQueueState = PlaybackQueueState()
        private set

    @Volatile
    var syncedPlaybackSpeed: Float = 1.0f
        private set

    @Volatile
    var syncedNcmQuality: NcmAudioQuality = NcmAudioQuality.EXHIGH
        private set

    @Volatile
    var syncedLoadedTrackId: String? = null
        private set

    @Volatile
    var syncedAccountScopeTag: String = "anon"
        private set

    @Volatile
    var onTrackEnded: (() -> Unit)? = null

    @Volatile
    var onSkipNext: (() -> Unit)? = null

    @Volatile
    var onSkipPrevious: (() -> Unit)? = null

    @Volatile
    var onExternalQueueChanged: ((PlaybackQueueState, String) -> Unit)? = null

    @Volatile
    var onSleepTimerChanged: ((remainingMs: Long, stopAfterCurrent: Boolean) -> Unit)? = null

    @Volatile
    var onSleepTimerTriggered: ((String) -> Unit)? = null

    @Volatile
    var hasQueueNavigation: (() -> Boolean) = { syncedQueue.items.size > 1 }

    @Volatile
    var audioOutputPipeline: AudioOutputPipeline = AudioOutputPipeline.AUDIO_TRACK
        private set

    @Volatile
    var aaudioExclusiveMode: Boolean = false
        private set

    @Volatile
    var activeAudioPipelineStatus: String = "AudioTrack · 标准输出"
        private set

    @Volatile
    var onAudioPipelineStatusChanged: ((String) -> Unit)? = null

    fun setInitialAudioPipeline(pipeline: AudioOutputPipeline, exclusiveMode: Boolean) {
        audioOutputPipeline = pipeline
        aaudioExclusiveMode = exclusiveMode
        activeAudioPipelineStatus = when (pipeline) {
            AudioOutputPipeline.AUDIO_TRACK -> "AudioTrack · 标准输出"
            AudioOutputPipeline.OPENSL_ES -> "OpenSL ES · 等待播放"
            AudioOutputPipeline.AAUDIO -> if (exclusiveMode) "AAudio · 独占模式（等待播放）" else "AAudio · 共享模式（等待播放）"
        }
    }

    private fun updatePipelineStatus(status: String) {
        activeAudioPipelineStatus = status
        mainHandler.post { onAudioPipelineStatusChanged?.invoke(status) }
    }

    fun reconfigureAudioPipeline(
        context: Context,
        pipeline: AudioOutputPipeline,
        exclusiveMode: Boolean,
    ): ExoPlayer = synchronized(pipelineSwitchLock) {
        val changed = audioOutputPipeline != pipeline || aaudioExclusiveMode != exclusiveMode
        audioOutputPipeline = pipeline
        aaudioExclusiveMode = exclusiveMode
        val existing = exoPlayer
        if (!changed && existing != null) return existing

        val oldItem = existing?.currentMediaItem
        val oldPos = existing?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val oldPlay = existing?.playWhenReady ?: false
        val oldSpeed = existing?.playbackParameters?.speed ?: syncedPlaybackSpeed

        // Strictly release the old player & sink BEFORE constructing the new player/sink
        // so two AudioSink / ViperAudioProcessor instances can never overlap concurrently.
        synchronized(this) {
            val prevSession = mediaSession
            mediaSession = null
            prevSession?.release()
            activeViperProcessor = null
            activeNativeSink = null
            exoPlayer = null
        }
        existing?.release()

        val appCtx = context.applicationContext
        val created = buildExoPlayer(appCtx, pipeline, exclusiveMode)
        synchronized(this) {
            exoPlayer = created
            forwardingPlayer = QueueForwardingPlayer(created)
            libraryServiceRef?.let { getOrCreateSession(it) }
        }
        if (oldItem != null) {
            created.setMediaItem(oldItem)
            created.prepare()
            if (oldPos > 0L) created.seekTo(oldPos)
            created.setPlaybackSpeed(oldSpeed)
            created.playWhenReady = oldPlay
            if (oldPlay) created.play()
        } else {
            updatePipelineStatus(
                when (pipeline) {
                    AudioOutputPipeline.AUDIO_TRACK -> "AudioTrack · 标准输出"
                    AudioOutputPipeline.OPENSL_ES -> if (FluentNativeAudioBridge.isNativeAvailable) {
                        "OpenSL ES · 就绪"
                    } else "OpenSL ES 不可用 · 已回退 AudioTrack"
                    AudioOutputPipeline.AAUDIO -> if (FluentNativeAudioBridge.isNativeAvailable) {
                        if (exclusiveMode) "AAudio · 独占模式就绪" else "AAudio · 共享模式就绪"
                    } else "AAudio 不可用 · 已回退 AudioTrack"
                },
            )
        }
        return created
    }

    private fun buildExoPlayer(
        appCtx: Context,
        pipeline: AudioOutputPipeline,
        exclusiveMode: Boolean,
    ): ExoPlayer {
        val playerViperProcessor = ViperAudioProcessor(latestViperConfig)
        activeViperProcessor = playerViperProcessor
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(NcmClient.UA_PC)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
        val renderersFactory = object : DefaultRenderersFactory(appCtx) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                val baseSink = DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(playerViperProcessor))
                    .build()
                return if (pipeline == AudioOutputPipeline.AUDIO_TRACK) {
                    activeNativeSink = null
                    updatePipelineStatus("AudioTrack · 标准输出")
                    baseSink
                } else {
                    NativePcmAudioSink(
                        pipeline = pipeline,
                        exclusiveMode = exclusiveMode,
                        fallbackSink = baseSink,
                        viperProcessor = playerViperProcessor,
                        onStatusChanged = ::updatePipelineStatus,
                    ).also { sink ->
                        sink.updateSeamlessConfig(gaplessEnabled, crossfadeDurationMs)
                        activeNativeSink = sink
                    }
                }
            }
        }
        val created = ExoPlayer.Builder(appCtx, renderersFactory)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(DefaultDataSource.Factory(appCtx, httpFactory)),
            )
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .build()
        created.addListener(
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        backgroundConsecutiveFailures = 0
                    } else if (playbackState == Player.STATE_ENDED) {
                        val handler = onTrackEnded
                        if (handler != null) {
                            handler.invoke()
                        } else {
                            handleBackgroundAutoAdvance(appCtx)
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (onTrackEnded != null) return
                    val activeTrack = syncedQueue.currentTrack
                    CrashLogStore.recordError(
                        "PlaybackHost",
                        "Background ExoPlayer error: ${error.errorCodeName} track=${activeTrack?.displayTitle.orEmpty()}",
                        error,
                    )
                    val songId = activeTrack?.ncmSongId
                    if (activeTrack != null && songId != null) {
                        urlPrefetchCache.invalidate(songId)
                        if (lastBackgroundErrorTrackId != activeTrack.id) {
                            lastBackgroundErrorTrackId = activeTrack.id
                            playBackgroundIndex(appCtx, syncedQueue.currentIndex.coerceAtLeast(0))
                            return
                        }
                    }
                    if (backgroundConsecutiveFailures < 3 && syncedQueue.items.size > 1) {
                        backgroundConsecutiveFailures++
                        val nextIdx = syncedQueue.nextIndex(autoAdvance = true)
                        if (nextIdx >= 0) {
                            playBackgroundIndex(appCtx, nextIdx)
                        }
                    }
                }
            },
        )
        return created
    }

    fun syncPlaybackSnapshot(
        queue: PlaybackQueueState,
        playbackSpeed: Float,
        ncmQuality: NcmAudioQuality,
        loadedTrackId: String?,
        accountScopeTag: String,
    ) {
        syncedQueue = queue
        syncedPlaybackSpeed = playbackSpeed
        syncedNcmQuality = ncmQuality
        syncedLoadedTrackId = loadedTrackId
        syncedAccountScopeTag = accountScopeTag
    }

    fun hasActiveQueueSnapshot(): Boolean = syncedQueue.items.isNotEmpty() && syncedLoadedTrackId != null

    fun acquireTransitionWakeLock(context: Context, timeoutMs: Long = 30_000L) {
        synchronized(this) {
            runCatching {
                val appCtx = context.applicationContext
                val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
                if (pm != null) {
                    val wl = transitionWakeLock ?: pm.newWakeLock(
                        PowerManager.PARTIAL_WAKE_LOCK,
                        "fluentplayer:TrackTransition",
                    ).apply {
                        setReferenceCounted(false)
                        transitionWakeLock = this
                    }
                    wl.acquire(timeoutMs)
                }
                val wm = appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                if (wm != null) {
                    @Suppress("DEPRECATION")
                    val wifiMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                    } else {
                        WifiManager.WIFI_MODE_FULL_HIGH_PERF
                    }
                    val wifiLock = transitionWifiLock ?: wm.createWifiLock(
                        wifiMode,
                        "fluentplayer:TrackTransitionWifi",
                    ).apply {
                        setReferenceCounted(false)
                        transitionWifiLock = this
                    }
                    if (!wifiLock.isHeld) {
                        wifiLock.acquire()
                    }
                }
            }
        }
    }

    fun releaseTransitionWakeLock() {
        synchronized(this) {
            runCatching {
                val wl = transitionWakeLock
                if (wl != null && wl.isHeld) {
                    wl.release()
                }
            }
            runCatching {
                val wifiLock = transitionWifiLock
                if (wifiLock != null && wifiLock.isHeld) {
                    wifiLock.release()
                }
            }
        }
    }

    private val sleepTimerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_SLEEP_TIMER_FIRED) {
                triggerSleepTimerNow("定时关闭时间到，已停止播放")
            }
        }
    }

    private fun sleepTimerPendingIntent(context: Context): PendingIntent {
        val intent = Intent(ACTION_SLEEP_TIMER_FIRED).setPackage(context.packageName)
        return PendingIntent.getBroadcast(
            context.applicationContext,
            SLEEP_TIMER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun registerSleepTimerReceiver(service: Context) {
        if (sleepTimerReceiverRegistered) return
        val filter = IntentFilter(ACTION_SLEEP_TIMER_FIRED)
        runCatching {
            ContextCompat.registerReceiver(
                service,
                sleepTimerReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            sleepTimerReceiverRegistered = true
        }.onFailure { err ->
            CrashLogStore.recordError("SleepTimer", "Failed to register sleep timer receiver", err)
        }
    }

    fun unregisterSleepTimerReceiver(service: Context) {
        if (!sleepTimerReceiverRegistered) return
        runCatching {
            service.unregisterReceiver(sleepTimerReceiver)
        }
        sleepTimerReceiverRegistered = false
    }

    fun currentSleepTimerRemainingMs(): Long =
        computeRemainingSleepTimerMs(sleepTimerDeadlineElapsedMs, SystemClock.elapsedRealtime())

    fun startSleepTimer(context: Context, minutes: Int) {
        val appCtx = context.applicationContext
        val safeMin = minutes.coerceIn(1, 240)
        val deadline = SystemClock.elapsedRealtime() + safeMin * 60_000L
        sleepTimerStopAfterCurrent = false
        sleepTimerDeadlineElapsedMs = deadline
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val pi = sleepTimerPendingIntent(appCtx)
        runCatching {
            am?.cancel(pi)
            am?.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, pi)
        }.onFailure { err ->
            CrashLogStore.recordError("SleepTimer", "Failed to schedule AlarmManager sleep timer", err)
        }
        startSleepTimerMonitor()
        notifySleepTimerChanged()
    }

    fun setSleepTimerStopAfterCurrent(context: Context, enabled: Boolean) {
        val appCtx = context.applicationContext
        sleepTimerStopAfterCurrent = enabled
        if (enabled) {
            sleepTimerDeadlineElapsedMs = 0L
            sleepTimerMonitorJob?.cancel()
            sleepTimerMonitorJob = null
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            runCatching { am?.cancel(sleepTimerPendingIntent(appCtx)) }
        }
        notifySleepTimerChanged()
    }

    fun cancelSleepTimer(context: Context) {
        val appCtx = context.applicationContext
        sleepTimerDeadlineElapsedMs = 0L
        sleepTimerStopAfterCurrent = false
        sleepTimerMonitorJob?.cancel()
        sleepTimerMonitorJob = null
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        runCatching { am?.cancel(sleepTimerPendingIntent(appCtx)) }
        notifySleepTimerChanged()
    }

    private fun startSleepTimerMonitor() {
        sleepTimerMonitorJob?.cancel()
        sleepTimerMonitorJob = serviceScope.launch {
            while (isActive && sleepTimerDeadlineElapsedMs > 0L) {
                val rem = currentSleepTimerRemainingMs()
                if (rem <= 0L) {
                    triggerSleepTimerNow("定时关闭时间到，已停止播放")
                    break
                }
                notifySleepTimerChanged()
                delay(1_000L)
            }
        }
    }

    private fun triggerSleepTimerNow(message: String) {
        mainHandler.post {
            val hadTimer = sleepTimerDeadlineElapsedMs > 0L || sleepTimerStopAfterCurrent
            if (!hadTimer) return@post
            sleepTimerDeadlineElapsedMs = 0L
            sleepTimerStopAfterCurrent = false
            sleepTimerMonitorJob?.cancel()
            sleepTimerMonitorJob = null
            appContextRef?.let { ctx ->
                val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                runCatching { am?.cancel(sleepTimerPendingIntent(ctx)) }
            }
            exoPlayer?.let { p ->
                p.playWhenReady = false
                p.pause()
            }
            notifySleepTimerChanged()
            onSleepTimerTriggered?.invoke(message)
        }
    }

    private fun notifySleepTimerChanged() {
        val rem = currentSleepTimerRemainingMs()
        val stopAfter = sleepTimerStopAfterCurrent
        mainHandler.post { onSleepTimerChanged?.invoke(rem, stopAfter) }
    }

    fun prefetchUpcomingNcmUrls(context: Context, maxAhead: Int = 2) {
        val appCtx = context.applicationContext
        val q = syncedQueue
        if (q.items.size <= 1 || q.repeatMode == RepeatMode.ONE) return
        val targets = ArrayList<io.github.zennmn.fluentplayer.core.TrackItem>()
        var cursor = q.currentIndex
        repeat(maxAhead.coerceIn(1, 3)) {
            val nextIdx = if (q.repeatMode == RepeatMode.SHUFFLE) {
                q.nextIndex(autoAdvance = true)
            } else {
                if (cursor < 0) -1 else (cursor + 1).mod(q.items.size)
            }
            if (nextIdx in q.items.indices && nextIdx != q.currentIndex) {
                val tr = q.items[nextIdx]
                if (tr.ncmSongId != null && targets.none { it.ncmSongId == tr.ncmSongId }) {
                    targets.add(tr)
                }
                cursor = nextIdx
            }
        }
        if (targets.isEmpty()) return
        val quality = syncedNcmQuality
        val scopeTag = syncedAccountScopeTag
        upcomingPrefetchJob?.cancel()
        upcomingPrefetchJob = serviceScope.launch {
            val client = NcmClient(appCtx)
            for (tr in targets) {
                if (!isActive) break
                val sid = tr.ncmSongId ?: continue
                if (urlPrefetchCache.getValid(sid, quality, scopeTag) != null) continue
                runCatchingCancellable { client.getSongUrl(sid, quality) }
                    .onSuccess { res ->
                        if (res != null && res.url.isNotBlank()) {
                            urlPrefetchCache.put(sid, quality, scopeTag, res)
                        }
                    }
                    .onFailure { err ->
                        CrashLogStore.recordError("Prefetch", "Prefetch failed songId=$sid (${tr.displayTitle})", err)
                    }
            }
        }
    }

    fun getOrCreatePlayer(context: Context): ExoPlayer {
        exoPlayer?.let { return it }
        synchronized(this) {
            exoPlayer?.let { return it }
            val appCtx = context.applicationContext
            appContextRef = appCtx
            val created = buildExoPlayer(appCtx, audioOutputPipeline, aaudioExclusiveMode)
            exoPlayer = created
            forwardingPlayer = QueueForwardingPlayer(created)
            return created
        }
    }

    private fun handleBackgroundAutoAdvance(appCtx: Context) {
        val player = exoPlayer ?: return
        if (sleepTimerStopAfterCurrent) {
            triggerSleepTimerNow("定时关闭：本曲已播完，已停止播放")
            return
        }
        val q = syncedQueue
        val nextIdx = q.nextIndex(autoAdvance = true)
        if (nextIdx >= 0 && q.items.size > 1) {
            playBackgroundIndex(appCtx, nextIdx)
        } else if (nextIdx == 0 && q.repeatMode == RepeatMode.ONE) {
            player.seekTo(0L)
            player.playWhenReady = true
            player.play()
        }
    }

    private fun handleBackgroundSkip(appCtx: Context, forward: Boolean) {
        val player = exoPlayer ?: return
        val q = syncedQueue
        if (q.items.isEmpty()) return
        if (!forward && player.currentPosition > 3_000L) {
            player.seekTo(0L)
            return
        }
        val targetIdx = if (forward) q.nextIndex(autoAdvance = false) else q.previousIndex()
        if (targetIdx >= 0) {
            playBackgroundIndex(appCtx, targetIdx)
        }
    }

    private fun playBackgroundIndex(appCtx: Context, index: Int) {
        val player = exoPlayer ?: return
        val nextQueue = syncedQueue.copy(currentIndex = index)
        val track = nextQueue.currentTrack ?: return
        syncedQueue = nextQueue
        syncedLoadedTrackId = track.id
        backgroundAdvanceJob?.cancel()

        val artBytes = getCachedArtworkForMedia(track.id) ?: track.metadata.artworkBytes?.takeIf { it.isNotEmpty() }
        if (artBytes != null) {
            cacheArtworkForMedia(track.id, artBytes)
        }
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(track.displayTitle)
            .setArtist(track.displayArtist)
            .setAlbumTitle(track.metadata.album.ifBlank { null })
            .setDisplayTitle(track.displayTitle)
            .setSubtitle(track.displayArtist)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        if (artBytes != null && artBytes.isNotEmpty()) {
            metaBuilder.setArtworkData(artBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        track.artworkUrl?.takeIf { it.isNotBlank() }?.let { url ->
            runCatching { Uri.parse(url) }.getOrNull()?.let { metaBuilder.setArtworkUri(it) }
        }

        if (track.ncmSongId == null) {
            val localItem = MediaItem.Builder()
                .setUri(track.uriString)
                .setMediaId(track.id)
                .setMediaMetadata(metaBuilder.build())
                .build()
            player.setMediaItem(localItem)
            player.prepare()
            player.setPlaybackSpeed(syncedPlaybackSpeed)
            player.playWhenReady = true
            player.play()
            mainHandler.post { onExternalQueueChanged?.invoke(nextQueue, track.id) }
            prefetchUpcomingNcmUrls(appCtx, maxAhead = 2)
            return
        }

        val songId = track.ncmSongId
        val quality = syncedNcmQuality
        val scopeTag = syncedAccountScopeTag
        val cachedUrl = urlPrefetchCache.getValid(songId, quality, scopeTag)
        if (cachedUrl != null && cachedUrl.url.isNotBlank()) {
            val item = MediaItem.Builder()
                .setUri(cachedUrl.url)
                .setMediaId(track.id)
                .setMediaMetadata(metaBuilder.build())
                .build()
            player.setMediaItem(item)
            player.prepare()
            player.setPlaybackSpeed(syncedPlaybackSpeed)
            player.playWhenReady = true
            player.play()
            mainHandler.post { onExternalQueueChanged?.invoke(nextQueue, track.id) }
            prefetchUpcomingNcmUrls(appCtx, maxAhead = 2)
            return
        }

        updatePendingTrackMetadata(
            mediaId = track.id,
            title = track.displayTitle,
            artist = track.displayArtist,
            album = track.metadata.album,
            artworkBytes = artBytes,
            artworkUri = track.artworkUrl,
        )
        mainHandler.post { onExternalQueueChanged?.invoke(nextQueue, track.id) }
        isTransitioning = true
        acquireTransitionWakeLock(appCtx)
        backgroundAdvanceJob = serviceScope.launch {
            try {
                val client = NcmClient(appCtx)
                var resolved: NcmSongUrl? = null
                var lastError: Throwable? = null
                val delays = longArrayOf(0L, 800L, 2_000L, 4_000L)
                for (waitMs in delays) {
                    if (!isActive || syncedLoadedTrackId != track.id) return@launch
                    if (waitMs > 0L) delay(waitMs)
                    val attempt = runCatchingCancellable { client.getSongUrl(songId, quality) }
                    if (attempt.isSuccess) {
                        val candidate = attempt.getOrNull()
                        if (candidate != null && candidate.url.isNotBlank()) {
                            resolved = candidate
                            break
                        }
                    } else {
                        lastError = attempt.exceptionOrNull()
                        CrashLogStore.recordError(
                            "BackgroundNcm",
                            "getSongUrl attempt failed for ${track.displayTitle} (id=$songId, wait=${waitMs}ms)",
                            lastError,
                        )
                    }
                }
                if (!isActive || syncedLoadedTrackId != track.id) return@launch
                if (resolved == null) {
                    val isNetworkErr = lastError is UnknownHostException || lastError is IOException
                    CrashLogStore.recordError(
                        "BackgroundNcm",
                        "All attempts failed for ${track.displayTitle} (id=$songId, network=$isNetworkErr)",
                        lastError,
                    )
                    if (!isNetworkErr && backgroundConsecutiveFailures < 3 && syncedQueue.items.size > 1) {
                        backgroundConsecutiveFailures++
                        val fallbackNext = syncedQueue.nextIndex(autoAdvance = true)
                        if (fallbackNext >= 0) {
                            playBackgroundIndex(appCtx, fallbackNext)
                        }
                    }
                    return@launch
                }
                backgroundConsecutiveFailures = 0
                urlPrefetchCache.put(songId, quality, scopeTag, resolved)
                val item = MediaItem.Builder()
                    .setUri(resolved.url)
                    .setMediaId(track.id)
                    .setMediaMetadata(metaBuilder.build())
                    .build()
                player.setMediaItem(item)
                player.prepare()
                player.setPlaybackSpeed(syncedPlaybackSpeed)
                player.playWhenReady = true
                player.play()
                mainHandler.post { onExternalQueueChanged?.invoke(syncedQueue, track.id) }
                prefetchUpcomingNcmUrls(appCtx, maxAhead = 2)
            } finally {
                if (syncedLoadedTrackId == track.id) {
                    isTransitioning = false
                }
                releaseTransitionWakeLock()
            }
        }
    }

    fun getOrCreateSession(context: Context): MediaLibraryService.MediaLibrarySession {
        mediaSession?.let { return it }
        synchronized(this) {
            mediaSession?.let { return it }
            val appCtx = context.applicationContext
            val rawPlayer = getOrCreatePlayer(appCtx)
            val wrapper = forwardingPlayer ?: QueueForwardingPlayer(rawPlayer).also {
                forwardingPlayer = it
            }
            val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appCtx,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val callback = object : MediaLibraryService.MediaLibrarySession.Callback {
                override fun onGetLibraryRoot(
                    session: MediaLibraryService.MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    params: MediaLibraryService.LibraryParams?,
                ): ListenableFuture<LibraryResult<MediaItem>> {
                    val root = AutomotiveBrowseTree.rootNode().toMediaItem()
                    return Futures.immediateFuture(LibraryResult.ofItem(root, params))
                }

                override fun onGetChildren(
                    session: MediaLibraryService.MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    parentId: String,
                    page: Int,
                    pageSize: Int,
                    params: MediaLibraryService.LibraryParams?,
                ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                    val items = AutomotiveBrowseTree.childrenOf(
                        parentId = parentId,
                        queueTracks = syncedQueue.items,
                        localTracks = syncedLocalLibrary,
                        favoriteTracks = syncedFavoriteTracks,
                    ).map { it.toMediaItem() }
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                }

                override fun onGetItem(
                    session: MediaLibraryService.MediaLibrarySession,
                    browser: MediaSession.ControllerInfo,
                    mediaId: String,
                ): ListenableFuture<LibraryResult<MediaItem>> {
                    val node = AutomotiveBrowseTree.findItem(
                        mediaId = mediaId,
                        queueTracks = syncedQueue.items,
                        localTracks = syncedLocalLibrary,
                        favoriteTracks = syncedFavoriteTracks,
                    ) ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
                    return Futures.immediateFuture(LibraryResult.ofItem(node.toMediaItem(), null))
                }

                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> {
                    val resolved = mediaItems.mapNotNull { requested ->
                        val node = AutomotiveBrowseTree.findItem(
                            requested.mediaId,
                            syncedQueue.items,
                            syncedLocalLibrary,
                            syncedFavoriteTracks,
                        )
                        val uri = node?.uriString?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        requested.buildUpon().setUri(uri).build()
                    }.toMutableList()
                    return Futures.immediateFuture(resolved)
                }
            }
            val serviceHost = (context as? MediaLibraryService) ?: libraryServiceRef
                ?: throw IllegalStateException("MediaLibraryService not attached")
            val created = MediaLibraryService.MediaLibrarySession.Builder(
                serviceHost,
                wrapper,
                callback,
            )
                .setSessionActivity(pendingIntent)
                .build()
            mediaSession = created
            return created
        }
    }

    private fun BrowseNode.toMediaItem(): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(subtitle.ifBlank { null })
            .setIsBrowsable(isBrowsable)
            .setIsPlayable(isPlayable)
            .setMediaType(if (isBrowsable) MediaMetadata.MEDIA_TYPE_FOLDER_MIXED else MediaMetadata.MEDIA_TYPE_MUSIC)
            .apply {
                artworkUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    runCatching { Uri.parse(url) }.getOrNull()?.let { setArtworkUri(it) }
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(meta)
            .apply {
                uriString?.takeIf { it.isNotBlank() }?.let { setUri(it) }
            }
            .build()
    }

    fun isCurrentlyPlaying(): Boolean = exoPlayer?.isPlaying == true

    fun togglePlayPauseFromWidget() {
        mainHandler.post {
            val p = exoPlayer ?: return@post
            if (p.isPlaying) {
                p.pause()
            } else {
                p.playWhenReady = true
                p.play()
            }
        }
    }

    fun skipNextFromWidget(context: Context) {
        val cb = onSkipNext
        if (cb != null) mainHandler.post(cb)
        else mainHandler.post { handleBackgroundSkip(context.applicationContext, forward = true) }
    }

    fun skipPreviousFromWidget(context: Context) {
        val cb = onSkipPrevious
        if (cb != null) mainHandler.post(cb)
        else mainHandler.post { handleBackgroundSkip(context.applicationContext, forward = false) }
    }

    fun refreshWidgetsIfAttached(title: String, artist: String, isPlaying: Boolean, artworkBytes: ByteArray?) {
        val ctx = appContextRef ?: return
        runCatching {
            FluentMusicWidgetProvider.updateAllWidgets(ctx, title, artist, isPlaying, artworkBytes)
        }
    }

    fun cacheArtworkForMedia(mediaId: String, artworkBytes: ByteArray?) {
        pendingArtworkMediaId = mediaId
        pendingArtworkBytes = artworkBytes
    }

    fun getCachedArtworkForMedia(mediaId: String): ByteArray? =
        if (pendingArtworkMediaId == mediaId) pendingArtworkBytes else null

    fun updatePendingTrackMetadata(
        mediaId: String,
        title: String,
        artist: String,
        album: String,
        artworkBytes: ByteArray?,
        artworkUri: String? = null,
    ) {
        pendingArtworkMediaId = mediaId
        pendingArtworkBytes = artworkBytes?.takeIf { it.isNotEmpty() }
        updateCurrentMediaMetadata(
            mediaId = mediaId,
            title = title,
            artist = artist,
            album = album,
            artworkBytes = artworkBytes,
            artworkUri = artworkUri,
        )
    }

    fun updateCurrentMediaMetadata(
        mediaId: String,
        title: String,
        artist: String,
        album: String,
        artworkBytes: ByteArray?,
        artworkUri: String? = null,
    ) {
        if (artworkBytes != null && artworkBytes.isNotEmpty()) {
            cacheArtworkForMedia(mediaId, artworkBytes)
        }
        mainHandler.post {
            val player = exoPlayer ?: return@post
            if (player.mediaItemCount == 0) return@post
            val current = player.getMediaItemAt(0)
            if (current.mediaId != mediaId && pendingArtworkMediaId != mediaId) return@post
            val builder = MediaMetadata.Builder()
                .setTitle(title.ifBlank { null })
                .setArtist(artist.ifBlank { null })
                .setAlbumTitle(album.ifBlank { null })
                .setDisplayTitle(title.ifBlank { null })
                .setSubtitle(artist.ifBlank { null })
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            val resolvedBytes = artworkBytes?.takeIf { it.isNotEmpty() } ?: getCachedArtworkForMedia(mediaId)
            if (resolvedBytes != null && resolvedBytes.isNotEmpty()) {
                builder.setArtworkData(resolvedBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
            if (!artworkUri.isNullOrBlank()) {
                runCatching { Uri.parse(artworkUri) }.getOrNull()?.let { builder.setArtworkUri(it) }
            }
            val updated = current.buildUpon()
                .setMediaMetadata(builder.build())
                .build()
            player.replaceMediaItem(0, updated)
        }
    }

    fun compressArtworkForNotification(bitmap: Bitmap?, maxEdgePx: Int = 384): ByteArray? {
        if (bitmap == null || bitmap.isRecycled) return null
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            if (w <= 0 || h <= 0) return null
            val scale = minOf(1f, maxEdgePx.toFloat() / maxOf(w, h).toFloat())
            val scaled = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            if (scaled !== bitmap) scaled.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    fun releaseSessionOnly() {
        synchronized(this) {
            mediaSession?.release()
            mediaSession = null
        }
    }

    private class QueueForwardingPlayer(player: Player) : ForwardingPlayer(player) {
        override fun getAvailableCommands(): Player.Commands {
            val base = super.getAvailableCommands()
            return base.buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                )
                .build()
        }

        override fun getMediaMetadata(): MediaMetadata {
            val base = super.getMediaMetadata()
            val cached = pendingArtworkBytes
            val activeId = currentMediaItem?.mediaId
            if (base.artworkData == null && cached != null && cached.isNotEmpty() && activeId == pendingArtworkMediaId) {
                return base.buildUpon()
                    .setArtworkData(cached, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    .build()
            }
            return base
        }

        override fun hasNextMediaItem(): Boolean = hasQueueNavigation() || syncedQueue.items.size > 1 || super.hasNextMediaItem()

        override fun hasPreviousMediaItem(): Boolean = hasQueueNavigation() || syncedQueue.items.size > 1 || super.hasPreviousMediaItem()

        override fun seekToNext() {
            val cb = onSkipNext
            if (cb != null) {
                mainHandler.post(cb)
            } else {
                val ctx = appContextRef
                if (ctx != null && syncedQueue.items.size > 1) {
                    mainHandler.post { handleBackgroundSkip(ctx, forward = true) }
                } else {
                    super.seekToNext()
                }
            }
        }

        override fun seekToNextMediaItem() {
            seekToNext()
        }

        override fun seekToPrevious() {
            val cb = onSkipPrevious
            if (cb != null) {
                mainHandler.post(cb)
            } else {
                val ctx = appContextRef
                if (ctx != null && syncedQueue.items.size > 1) {
                    mainHandler.post { handleBackgroundSkip(ctx, forward = false) }
                } else {
                    super.seekToPrevious()
                }
            }
        }

        override fun seekToPreviousMediaItem() {
            seekToPrevious()
        }
    }
}
