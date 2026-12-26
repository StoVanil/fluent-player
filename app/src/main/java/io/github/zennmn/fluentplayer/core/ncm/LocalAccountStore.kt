package io.github.zennmn.fluentplayer.core.ncm

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File

enum class FavoriteStorageTarget {
    ACCOUNT_CLOUD,
    LOCAL_STORE,
    INCOGNITO_MEMORY,
}

/**
 * Determines where a favorite/like action should be persisted:
 * - Incognito mode: memory-only for current session (never hits account or disk).
 * - Non-incognito + logged-in primary NetEase account: syncs to the primary cloud account.
 * - Non-incognito + no primary account: stores in local JSON (`local_account.json`).
 */
fun resolveFavoriteStorageTarget(
    incognitoMode: Boolean,
    hasPrimaryAccount: Boolean,
): FavoriteStorageTarget = when {
    incognitoMode -> FavoriteStorageTarget.INCOGNITO_MEMORY
    hasPrimaryAccount -> FavoriteStorageTarget.ACCOUNT_CLOUD
    else -> FavoriteStorageTarget.LOCAL_STORE
}

/**
 * Pure routing rule for NetEase Cloud Music cookies.
 *
 * - Incognito mode always strips personal cookies (`null`).
 * - In shared VIP mode, **only** audio stream URL requests use the bound VIP cookie
 *   (falling back to primary cookie if no VIP cookie is set).
 * - All other requests (search, playlist, account status, daily recommend, lyrics)
 *   stay on the primary (non-VIP or guest) cookie so listening history and favorites
 *   remain isolated from the shared VIP account.
 */
fun selectNcmCookieForRequest(
    isAudioUrlRequest: Boolean,
    incognitoMode: Boolean,
    sharedVipMode: Boolean,
    primaryCookie: String,
    vipCookie: String,
): String? {
    if (incognitoMode) return null
    val cleanVip = vipCookie.trim()
    val cleanPrimary = primaryCookie.trim()
    return if (isAudioUrlRequest && sharedVipMode && cleanVip.isNotEmpty()) {
        cleanVip
    } else {
        cleanPrimary.ifEmpty { null }
    }
}

/**
 * Local JSON persistence for favorites and playback history when using
 * a local account or non-VIP primary account together with Shared VIP playback.
 */
class LocalAccountStore(context: Context) {
    private val file = File(context.filesDir, "local_account.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val lock = Any()

    companion object {
        private const val MAX_HISTORY_SIZE = 100
        const val LOCAL_FAVORITES_PLAYLIST_ID = -1001L
        const val LOCAL_HISTORY_PLAYLIST_ID = -1002L
    }

    private data class StoreData(
        val favorites: MutableList<NcmSong> = mutableListOf(),
        val history: MutableList<NcmSong> = mutableListOf(),
    )

    fun loadFavorites(): List<NcmSong> = synchronized(lock) { readData().favorites.toList() }

    fun loadHistory(): List<NcmSong> = synchronized(lock) { readData().history.toList() }

    /** Toggles favorite status and returns `true` if the song is now favorited. */
    fun toggleFavorite(song: NcmSong): Boolean = synchronized(lock) {
        val data = readData()
        val idx = data.favorites.indexOfFirst { it.id == song.id }
        val added = if (idx >= 0) {
            data.favorites.removeAt(idx)
            false
        } else {
            data.favorites.add(0, song)
            true
        }
        writeData(data)
        added
    }

    /** Records a played song (deduplicated, newest first, capped at [MAX_HISTORY_SIZE]). */
    fun recordPlay(song: NcmSong) = synchronized(lock) {
        val data = readData()
        data.history.removeAll { it.id == song.id }
        data.history.add(0, song)
        while (data.history.size > MAX_HISTORY_SIZE) {
            data.history.removeAt(data.history.lastIndex)
        }
        writeData(data)
    }

    fun clearHistory() = synchronized(lock) {
        val data = readData()
        data.history.clear()
        writeData(data)
    }

    fun removeHistorySong(songId: Long): List<NcmSong> = synchronized(lock) {
        val data = readData()
        data.history.removeAll { it.id == songId }
        writeData(data)
        data.history.toList()
    }

    fun clearFavorites() = synchronized(lock) {
        val data = readData()
        data.favorites.clear()
        writeData(data)
    }

    private fun readData(): StoreData {
        if (!file.exists()) return StoreData()
        return runCatching {
            val root = json.parseToJsonElement(file.readText(Charsets.UTF_8)).jsonObject
            val favs = root["favorites"]?.jsonArray?.let(::parseSongs).orEmpty().toMutableList()
            val hist = root["history"]?.jsonArray?.let(::parseSongs).orEmpty().toMutableList()
            StoreData(favorites = favs, history = hist)
        }.getOrElse { StoreData() }
    }

    private fun writeData(data: StoreData) {
        runCatching {
            val root = buildJsonObject {
                put("favorites", encodeSongs(data.favorites))
                put("history", encodeSongs(data.history))
            }
            file.writeText(root.toString(), Charsets.UTF_8)
        }
    }

    private fun encodeSongs(songs: List<NcmSong>): JsonArray = buildJsonArray {
        songs.forEach { song ->
            add(
                buildJsonObject {
                    put("id", song.id)
                    put("name", song.name)
                    put("artists", song.artists)
                    put("album", song.album)
                    put("artworkUrl", song.artworkUrl)
                    put("durationMs", song.durationMs)
                    put("fee", song.fee)
                },
            )
        }
    }

    private fun parseSongs(arr: JsonArray): List<NcmSong> = arr.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
        NcmSong(
            id = id,
            name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            artists = obj["artists"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            album = obj["album"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            artworkUrl = obj["artworkUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            durationMs = obj["durationMs"]?.jsonPrimitive?.longOrNull ?: 0L,
            fee = obj["fee"]?.jsonPrimitive?.intOrNull ?: 0,
        )
    }
}
