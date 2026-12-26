package io.github.zennmn.fluentplayer.core.source

import io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality
import io.github.zennmn.fluentplayer.core.ncm.NcmClient

/**
 * Wraps the existing [NcmClient] as the built-in primary [MusicSource]
 * without altering any of its existing playback, login, or caching behavior.
 */
class NeteaseSource(
    private val ncmClient: NcmClient,
) : MusicSource {
    override val id: String = SOURCE_ID
    override val displayName: String = "网易云音乐"
    override val capabilities: Set<SourceCapability> = SourceCapability.entries.toSet()

    override suspend fun searchTracks(query: String, limit: Int): Result<List<SourceTrack>> {
        return runCatching {
            ncmClient.cloudSearch(query, limit = limit).map { song ->
                SourceTrack(
                    sourceId = id,
                    remoteId = song.id.toString(),
                    title = song.name,
                    artist = song.artists,
                    album = song.album,
                    artworkUrl = song.artworkUrl,
                    durationMs = song.durationMs,
                    rawSongId = song.id,
                )
            }
        }
    }

    override suspend fun resolvePlaybackUrl(
        track: SourceTrack,
        qualityLevel: String,
    ): Result<ResolvedAudioStream> {
        val songId = track.rawSongId ?: track.remoteId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("无效的网易云歌曲 ID"))
        val quality = NcmAudioQuality.entries.firstOrNull { it.level == qualityLevel }
            ?: NcmAudioQuality.EXHIGH
        return runCatching {
            val info = ncmClient.getSongUrl(songId, quality)
                ?: throw IllegalStateException("未返回播放链接")
            ResolvedAudioStream(
                url = info.url,
                sourceId = id,
                qualityLabel = quality.label,
                mimeExt = info.type.ifBlank { "mp3" },
                durationMs = if (info.isTrial) 30_000L else track.durationMs,
            )
        }
    }

    override suspend fun fetchLyrics(track: SourceTrack): Result<SourceLyricsResult?> {
        val songId = track.rawSongId ?: track.remoteId.toLongOrNull()
            ?: return Result.success(null)
        return runCatching {
            val lyric = ncmClient.getLyricNew(songId)
            if (lyric.lrcText.isBlank() && lyric.yrcText.isBlank()) null
            else SourceLyricsResult(
                primaryLrc = lyric.yrcText.ifBlank { lyric.lrcText },
                translationLrc = lyric.translationText,
                sourceLabel = if (lyric.yrcText.isNotBlank()) "网易云 YRC" else "网易云 LRC",
            )
        }
    }

    companion object {
        const val SOURCE_ID = "netease"
    }
}
