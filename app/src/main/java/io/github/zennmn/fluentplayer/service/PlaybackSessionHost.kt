package io.github.zennmn.fluentplayer.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import io.github.zennmn.fluentplayer.MainActivity
import io.github.zennmn.fluentplayer.core.PlaybackQueueState
import io.github.zennmn.fluentplayer.core.RepeatMode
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

/**
 * Application-scoped Media3 playback & MediaSession host so playback, audio focus,
 * becoming-noisy handling (headset unplug), and system media controls survive
 * Activity recreation and backgrounding cleanly.
 */
@OptIn(UnstableApi::class)
object PlaybackSessionHost {
    private val mainHandler = Handler(Looper.getMainLooper())
    val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val urlPrefetchCache = NcmUrlPrefetchCache()
    val viperAudioProcessor = ViperAudioProcessor()

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var exoPlayer: ExoPlayer? = null

    @Volatile
    private var forwardingPlayer: QueueForwardingPlayer? = null

    @Volatile
    private var mediaSession: MediaSession? = null

    @Volatile
    private var pendingArtworkMediaId: String? = null

    @Volatile
    private var pendingArtworkBytes: ByteArray? = null

    @Volatile
    private var transitionWakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var backgroundAdvanceJob: Job? = null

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
    ): ExoPlayer {
        val changed = audioOutputPipeline != pipeline || aaudioExclusiveMode != exclusiveMode
        audioOutputPipeline = pipeline
        aaudioExclusiveMode = exclusiveMode
        val existing = exoPlayer
        if (!changed && existing != null) return existing

        val oldItem = existing?.currentMediaItem
        val oldPos = existing?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val oldPlay = existing?.playWhenReady ?: false
        val oldSpeed = existing?.playbackParameters?.speed ?: syncedPlaybackSpeed

        val appCtx = context.applicationContext
        val created = buildExoPlayer(appCtx, pipeline, exclusiveMode)
        synchronized(this) {
            exoPlayer = created
            // Release old session and rebuild pointing at new player so MediaSession stays in sync.
            val prevSession = mediaSession
            mediaSession = null
            prevSession?.release()
            forwardingPlayer = QueueForwardingPlayer(created)
            getOrCreateSession(appCtx)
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
        existing?.release()
        return created
    }

    private fun buildExoPlayer(
        appCtx: Context,
        pipeline: AudioOutputPipeline,
        exclusiveMode: Boolean,
    ): ExoPlayer {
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
                    .setAudioProcessors(arrayOf(viperAudioProcessor))
                    .build()
                return if (pipeline == AudioOutputPipeline.AUDIO_TRACK) {
                    updatePipelineStatus("AudioTrack · 标准输出")
                    baseSink
                } else {
                    NativePcmAudioSink(
                        pipeline = pipeline,
                        exclusiveMode = exclusiveMode,
                        fallbackSink = baseSink,
                        viperProcessor = viperAudioProcessor,
                        onStatusChanged = ::updatePipelineStatus,
                    )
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
                    if (playbackState == Player.STATE_ENDED) {
                        val handler = onTrackEnded
                        if (handler != null) {
                            handler.invoke()
                        } else {
                            handleBackgroundAutoAdvance(appCtx)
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

    fun acquireTransitionWakeLock(context: Context, timeoutMs: Long = 20_000L) {
        synchronized(this) {
            runCatching {
                val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    ?: return
                val wl = transitionWakeLock ?: pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "fluentplayer:TrackTransition",
                ).apply {
                    setReferenceCounted(false)
                    transitionWakeLock = this
                }
                wl.acquire(timeoutMs)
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
        isTransitioning = true
        acquireTransitionWakeLock(appCtx)
        backgroundAdvanceJob = serviceScope.launch {
            try {
                val client = NcmClient(appCtx)
                var resolved: NcmSongUrl? = null
                val delays = longArrayOf(0L, 600L, 1_500L)
                for (waitMs in delays) {
                    if (!isActive || syncedLoadedTrackId != track.id) return@launch
                    if (waitMs > 0L) delay(waitMs)
                    val attempt = runCatchingCancellable { client.getSongUrl(songId, quality) }.getOrNull()
                    if (attempt != null && attempt.url.isNotBlank()) {
                        resolved = attempt
                        break
                    }
                }
                if (!isActive || syncedLoadedTrackId != track.id || resolved == null) return@launch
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
            } finally {
                if (syncedLoadedTrackId == track.id) {
                    isTransitioning = false
                }
                releaseTransitionWakeLock()
            }
        }
    }

    fun getOrCreateSession(context: Context): MediaSession {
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
            val created = MediaSession.Builder(appCtx, wrapper)
                .setSessionActivity(pendingIntent)
                .build()
            mediaSession = created
            return created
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
