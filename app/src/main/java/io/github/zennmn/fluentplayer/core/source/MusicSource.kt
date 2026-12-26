package io.github.zennmn.fluentplayer.core.source

import kotlin.math.abs

enum class SourceCapability {
    SEARCH,
    ALBUM,
    ARTIST,
    PLAYLIST,
    FEED_HOME,
    LIBRARY_LIKED,
    PLAYBACK_RESOLVE,
    LYRICS,
    DOWNLOAD,
}

data class SourceTrack(
    val sourceId: String,
    val remoteId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String = "",
    val durationMs: Long = 0L,
    val rawSongId: Long? = null,
)

data class ResolvedAudioStream(
    val url: String,
    val sourceId: String,
    val qualityLabel: String = "",
    val mimeExt: String = "mp3",
    val durationMs: Long = 0L,
    val headers: Map<String, String> = emptyMap(),
)

data class SourceLyricsResult(
    val primaryLrc: String,
    val translationLrc: String = "",
    val sourceLabel: String = "",
)

/**
 * Unified music source contract modeled on capability-declared plugin architecture.
 * UI MUST hide entries for capabilities not declared in [capabilities].
 */
interface MusicSource {
    val id: String
    val displayName: String
    val capabilities: Set<SourceCapability>

    fun supports(capability: SourceCapability): Boolean = capability in capabilities

    suspend fun searchTracks(query: String, limit: Int = 30): Result<List<SourceTrack>> =
        Result.failure(UnsupportedOperationException("$displayName does not support SEARCH"))

    suspend fun resolvePlaybackUrl(
        track: SourceTrack,
        qualityLevel: String,
    ): Result<ResolvedAudioStream> =
        Result.failure(UnsupportedOperationException("$displayName does not support PLAYBACK_RESOLVE"))

    suspend fun fetchLyrics(track: SourceTrack): Result<SourceLyricsResult?> =
        Result.success(null)
}

/**
 * Rejects suspicious preview clips (e.g. 30s VIP trials) or wildly mismatched durations
 * so [MusicSourceRegistry] can fall back automatically to the next configured source.
 */
fun validateResolvedAudioDuration(
    actualDurationMs: Long,
    expectedDurationMs: Long,
): Boolean {
    if (actualDurationMs <= 0L || expectedDurationMs <= 0L) return true
    if (expectedDurationMs >= 90_000L && actualDurationMs <= 45_000L) {
        return false
    }
    val delta = abs(actualDurationMs - expectedDurationMs).toDouble()
    return (delta / expectedDurationMs.toDouble()) <= 0.30
}
