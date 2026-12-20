package io.github.zennmn.fluentplayer.core

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TrackListenStat(
    val key: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String = "",
    val ncmSongId: Long? = null,
    val playCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
)

data class ArtistListenStat(
    val artist: String,
    val playCount: Int = 0,
    val totalDurationMs: Long = 0L,
)

data class DailyListenStat(
    val dateKey: String,
    val durationMs: Long = 0L,
    val playCount: Int = 0,
)

data class ListeningStatsSnapshot(
    val totalDurationMs: Long = 0L,
    val totalPlayCount: Int = 0,
    val topTracks: List<TrackListenStat> = emptyList(),
    val topArtists: List<ArtistListenStat> = emptyList(),
    val dailyStats: List<DailyListenStat> = emptyList(),
)

/**
 * Pure local listening-stats aggregator & JSON store (zero `@Serializable` plugin dependency).
 */
class ListeningStatsAggregator {
    private val trackMap = LinkedHashMap<String, TrackListenStat>()
    private val dailyMap = LinkedHashMap<String, DailyListenStat>()

    private fun todayKey(nowMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(nowMs))
    }

    private fun trackKey(track: TrackItem): String =
        track.ncmSongId?.let { "ncm:$it" } ?: "local:${track.uriString}"

    fun recordTrackPlayStart(track: TrackItem, nowMs: Long = System.currentTimeMillis()) {
        val key = trackKey(track)
        val prev = trackMap[key]
        trackMap[key] = TrackListenStat(
            key = key,
            title = track.displayTitle,
            artist = track.displayArtist,
            album = track.metadata.album,
            artworkUrl = track.artworkUrl.orEmpty(),
            ncmSongId = track.ncmSongId,
            playCount = (prev?.playCount ?: 0) + 1,
            totalDurationMs = prev?.totalDurationMs ?: 0L,
            lastPlayedAtMs = nowMs,
        )
        val day = todayKey(nowMs)
        val prevDay = dailyMap[day]
        dailyMap[day] = DailyListenStat(
            dateKey = day,
            durationMs = prevDay?.durationMs ?: 0L,
            playCount = (prevDay?.playCount ?: 0) + 1,
        )
        trimIfNeeded()
    }

    fun recordListenTick(track: TrackItem, deltaMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (deltaMs <= 0L || deltaMs > 15_000L) return
        val key = trackKey(track)
        val prev = trackMap[key]
        trackMap[key] = TrackListenStat(
            key = key,
            title = track.displayTitle,
            artist = track.displayArtist,
            album = track.metadata.album,
            artworkUrl = track.artworkUrl.orEmpty(),
            ncmSongId = track.ncmSongId,
            playCount = (prev?.playCount ?: 1).coerceAtLeast(1),
            totalDurationMs = (prev?.totalDurationMs ?: 0L) + deltaMs,
            lastPlayedAtMs = nowMs,
        )
        val day = todayKey(nowMs)
        val prevDay = dailyMap[day]
        dailyMap[day] = DailyListenStat(
            dateKey = day,
            durationMs = (prevDay?.durationMs ?: 0L) + deltaMs,
            playCount = prevDay?.playCount ?: 0,
        )
    }

    private fun trimIfNeeded() {
        if (trackMap.size > 300) {
            val drop = trackMap.values
                .sortedBy { it.lastPlayedAtMs }
                .take(trackMap.size - 300)
            drop.forEach { trackMap.remove(it.key) }
        }
        if (dailyMap.size > 90) {
            val dropKeys = dailyMap.keys.sorted().take(dailyMap.size - 90)
            dropKeys.forEach { dailyMap.remove(it) }
        }
    }

    fun clear() {
        trackMap.clear()
        dailyMap.clear()
    }

    fun snapshot(): ListeningStatsSnapshot {
        val tracks = trackMap.values.toList()
        val totalDuration = tracks.sumOf { it.totalDurationMs }
        val totalPlays = tracks.sumOf { it.playCount }
        val topTracks = tracks
            .sortedWith(compareByDescending<TrackListenStat> { it.totalDurationMs }.thenByDescending { it.playCount })
            .take(30)

        val artistTotals = LinkedHashMap<String, ArtistListenStat>()
        for (t in tracks) {
            val artist = t.artist.split('/', '、', ',').firstOrNull()?.trim().orEmpty().ifBlank { "未知艺术家" }
            val cur = artistTotals[artist]
            artistTotals[artist] = ArtistListenStat(
                artist = artist,
                playCount = (cur?.playCount ?: 0) + t.playCount,
                totalDurationMs = (cur?.totalDurationMs ?: 0L) + t.totalDurationMs,
            )
        }
        val topArtists = artistTotals.values
            .sortedWith(compareByDescending<ArtistListenStat> { it.totalDurationMs }.thenByDescending { it.playCount })
            .take(20)

        val daily = dailyMap.values.sortedBy { it.dateKey }.takeLast(7)
        return ListeningStatsSnapshot(
            totalDurationMs = totalDuration,
            totalPlayCount = totalPlays,
            topTracks = topTracks,
            topArtists = topArtists,
            dailyStats = daily,
        )
    }

    fun toJsonString(): String = buildJsonObject {
        put("tracks", buildJsonArray {
            trackMap.values.forEach { t ->
                add(buildJsonObject {
                    put("key", t.key)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("artworkUrl", t.artworkUrl)
                    t.ncmSongId?.let { put("ncmSongId", it) }
                    put("playCount", t.playCount)
                    put("totalDurationMs", t.totalDurationMs)
                    put("lastPlayedAtMs", t.lastPlayedAtMs)
                })
            }
        })
        put("daily", buildJsonArray {
            dailyMap.values.forEach { d ->
                add(buildJsonObject {
                    put("dateKey", d.dateKey)
                    put("durationMs", d.durationMs)
                    put("playCount", d.playCount)
                })
            }
        })
    }.toString()

    fun loadFromJsonString(raw: String) {
        if (raw.isBlank()) return
        val json = Json { ignoreUnknownKeys = true }
        val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return
        trackMap.clear()
        dailyMap.clear()
        (root["tracks"] as? JsonArray)?.forEach { elem ->
            val o = elem as? JsonObject ?: return@forEach
            val key = o.str("key")
            if (key.isBlank()) return@forEach
            trackMap[key] = TrackListenStat(
                key = key,
                title = o.str("title"),
                artist = o.str("artist"),
                album = o.str("album"),
                artworkUrl = o.str("artworkUrl"),
                ncmSongId = o.longOrNull("ncmSongId"),
                playCount = o.intVal("playCount"),
                totalDurationMs = o.longVal("totalDurationMs"),
                lastPlayedAtMs = o.longVal("lastPlayedAtMs"),
            )
        }
        (root["daily"] as? JsonArray)?.forEach { elem ->
            val o = elem as? JsonObject ?: return@forEach
            val dateKey = o.str("dateKey")
            if (dateKey.isBlank()) return@forEach
            dailyMap[dateKey] = DailyListenStat(
                dateKey = dateKey,
                durationMs = o.longVal("durationMs"),
                playCount = o.intVal("playCount"),
            )
        }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()

    private fun JsonObject.intVal(key: String): Int =
        (this[key] as? JsonPrimitive)?.intOrNull ?: 0

    private fun JsonObject.longVal(key: String): Long =
        (this[key] as? JsonPrimitive)?.longOrNull ?: 0L

    private fun JsonObject.longOrNull(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull
}

class ListeningStatsStore(context: Context) {
    private val file = File(context.filesDir, "listening_stats.json")
    private val aggregator = ListeningStatsAggregator()

    init {
        runCatching {
            if (file.exists()) {
                aggregator.loadFromJsonString(file.readText(Charsets.UTF_8))
            }
        }
    }

    @Synchronized
    fun recordTrackPlayStart(track: TrackItem) {
        aggregator.recordTrackPlayStart(track)
        saveInternal()
    }

    @Synchronized
    fun recordListenTick(track: TrackItem, deltaMs: Long, persistNow: Boolean = false) {
        aggregator.recordListenTick(track, deltaMs)
        if (persistNow) saveInternal()
    }

    @Synchronized
    fun persist() = saveInternal()

    @Synchronized
    fun loadSnapshot(): ListeningStatsSnapshot = aggregator.snapshot()

    @Synchronized
    fun clearStats() {
        aggregator.clear()
        runCatching { if (file.exists()) file.delete() }
    }

    private fun saveInternal() {
        runCatching {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(aggregator.toJsonString(), Charsets.UTF_8)
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }
}
