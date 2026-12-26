package io.github.zennmn.fluentplayer.core

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File

data class SavedTrackEntry(
    val id: String,
    val uriString: String,
    val isDemo: Boolean = false,
    val ncmSongId: Long? = null,
    val ncmArtistId: Long? = null,
    val ncmAlbumId: Long? = null,
    val artworkUrl: String? = null,
    val fileName: String = "",
    val containerFormat: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val sampleRateHz: Int = 0,
    val bitrateBps: Long = 0L,
) {
    fun toTrackItem(): TrackItem = TrackItem(
        id = id,
        uriString = uriString,
        isDemo = isDemo,
        ncmSongId = ncmSongId,
        ncmArtistId = ncmArtistId ?: 0L,
        ncmAlbumId = ncmAlbumId ?: 0L,
        artworkUrl = artworkUrl,
        metadata = AudioMetadata(
            fileName = fileName,
            containerFormat = containerFormat,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            sampleRateHz = sampleRateHz,
            bitrateBps = bitrateBps,
        ),
    )

    companion object {
        fun from(track: TrackItem): SavedTrackEntry = SavedTrackEntry(
            id = track.id,
            uriString = track.uriString,
            isDemo = track.isDemo,
            ncmSongId = track.ncmSongId,
            ncmArtistId = track.ncmArtistId,
            ncmAlbumId = track.ncmAlbumId,
            artworkUrl = track.artworkUrl,
            fileName = track.metadata.fileName,
            containerFormat = track.metadata.containerFormat,
            title = track.metadata.title,
            artist = track.metadata.artist,
            album = track.metadata.album,
            durationMs = track.metadata.durationMs,
            sampleRateHz = track.metadata.sampleRateHz,
            bitrateBps = track.metadata.bitrateBps,
        )
    }
}

data class SavedPlaybackSnapshot(
    val tracks: List<SavedTrackEntry> = emptyList(),
    val currentIndex: Int = -1,
    val repeatModeName: String = RepeatMode.LIST.name,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val savedAtMs: Long = 0L,
) {
    fun toQueueState(): PlaybackQueueState {
        val items = tracks.map { it.toTrackItem() }
        val safeIdx = if (items.isEmpty()) -1 else currentIndex.coerceIn(0, items.lastIndex)
        val mode = RepeatMode.entries.firstOrNull { it.name == repeatModeName } ?: RepeatMode.LIST
        return PlaybackQueueState(items = items, currentIndex = safeIdx, repeatMode = mode)
    }
}

/**
 * Pure helper keeping at most [maxTracks] items centered around `queue.currentIndex`
 * so large playlists never bloat `last_playback_state.json`.
 */
fun trimQueueForPersistence(
    queue: PlaybackQueueState,
    maxTracks: Int = 2000,
): Pair<List<TrackItem>, Int> {
    val items = queue.items
    if (items.isEmpty()) return emptyList<TrackItem>() to -1
    val safeMax = maxTracks.coerceAtLeast(1)
    val safeIndex = queue.currentIndex.coerceIn(0, items.lastIndex)
    if (items.size <= safeMax) return items to safeIndex

    val half = safeMax / 2
    var start = (safeIndex - half).coerceAtLeast(0)
    var end = start + safeMax
    if (end > items.size) {
        end = items.size
        start = (end - safeMax).coerceAtLeast(0)
    }
    return items.subList(start, end) to (safeIndex - start)
}

class PlaybackStateStore(context: Context) {
    private val file = File(context.filesDir, "last_playback_state.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun save(
        queue: PlaybackQueueState,
        positionMs: Long,
        durationMs: Long,
        playbackSpeed: Float,
    ) {
        if (queue.items.isEmpty() || queue.currentTrack == null) {
            clear()
            return
        }
        val (trimmed, newIndex) = trimQueueForPersistence(queue, maxTracks = 2000)
        runCatching {
            val encoded = buildJsonObject {
                put("currentIndex", newIndex)
                put("repeatModeName", queue.repeatMode.name)
                put("positionMs", positionMs.coerceAtLeast(0L))
                put("durationMs", durationMs.coerceAtLeast(0L))
                put("playbackSpeed", playbackSpeed.coerceIn(0.5f, 2.5f))
                put("savedAtMs", System.currentTimeMillis())
                put(
                    "tracks",
                    buildJsonArray {
                        for (track in trimmed) {
                            val e = SavedTrackEntry.from(track)
                            add(
                                buildJsonObject {
                                    put("id", e.id)
                                    put("uriString", e.uriString)
                                    put("isDemo", e.isDemo)
                                    e.ncmSongId?.let { put("ncmSongId", it) }
                                    e.ncmArtistId?.let { put("ncmArtistId", it) }
                                    e.ncmAlbumId?.let { put("ncmAlbumId", it) }
                                    e.artworkUrl?.let { put("artworkUrl", it) }
                                    put("fileName", e.fileName)
                                    put("containerFormat", e.containerFormat)
                                    put("title", e.title)
                                    put("artist", e.artist)
                                    put("album", e.album)
                                    put("durationMs", e.durationMs)
                                    put("sampleRateHz", e.sampleRateHz)
                                    put("bitrateBps", e.bitrateBps)
                                },
                            )
                        }
                    },
                )
            }.toString()
            file.writeText(encoded)
        }
    }

    fun load(): SavedPlaybackSnapshot? {
        if (!file.exists()) return null
        return runCatching {
            val root = json.parseToJsonElement(file.readText()).jsonObject
            val tracksArr = root["tracks"]?.jsonArray ?: return null
            val tracks = tracksArr.mapNotNull { el ->
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val uri = obj["uriString"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                SavedTrackEntry(
                    id = id,
                    uriString = uri,
                    isDemo = obj["isDemo"]?.jsonPrimitive?.booleanOrNull ?: false,
                    ncmSongId = obj["ncmSongId"]?.jsonPrimitive?.longOrNull,
                    ncmArtistId = obj["ncmArtistId"]?.jsonPrimitive?.longOrNull,
                    ncmAlbumId = obj["ncmAlbumId"]?.jsonPrimitive?.longOrNull,
                    artworkUrl = obj["artworkUrl"]?.jsonPrimitive?.contentOrNull,
                    fileName = obj["fileName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    containerFormat = obj["containerFormat"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    artist = obj["artist"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    album = obj["album"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    durationMs = obj["durationMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                    sampleRateHz = obj["sampleRateHz"]?.jsonPrimitive?.intOrNull ?: 0,
                    bitrateBps = obj["bitrateBps"]?.jsonPrimitive?.longOrNull ?: 0L,
                )
            }
            val currentIndex = root["currentIndex"]?.jsonPrimitive?.intOrNull ?: -1
            if (tracks.isEmpty() || currentIndex !in tracks.indices) return null
            SavedPlaybackSnapshot(
                tracks = tracks,
                currentIndex = currentIndex,
                repeatModeName = root["repeatModeName"]?.jsonPrimitive?.contentOrNull ?: RepeatMode.LIST.name,
                positionMs = root["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                durationMs = root["durationMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                playbackSpeed = root["playbackSpeed"]?.jsonPrimitive?.floatOrNull ?: 1.0f,
                savedAtMs = root["savedAtMs"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        }.getOrNull()
    }

    fun clear() {
        runCatching {
            if (file.exists()) file.delete()
        }
    }
}
