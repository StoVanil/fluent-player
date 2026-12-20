package io.github.zennmn.fluentplayer.core

import android.content.Context
import io.github.zennmn.fluentplayer.core.ncm.NcmClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import kotlin.random.Random

enum class OnlineLyricSource(val label: String) {
    AUTO("自动优选"),
    NETEASE("网易云"),
    AMLL("AMLL TTML"),
    QQ("QQ 音乐"),
    LRCLIB("LrcLib"),
}

data class OnlineLyricCandidate(
    val id: String,
    val source: OnlineLyricSource,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val score: Int = 0,
    val platformTag: String = "",
    val amllPlatform: String? = null,
    val amllIds: List<String> = emptyList(),
    val qqMid: String? = null,
    val qqSongId: Long? = null,
    val ncmSongId: Long? = null,
    val directLyricsText: String? = null,
)

@Serializable
data class CachedOnlineLyric(
    val sourceLabel: String,
    val primaryText: String,
    val translationText: String = "",
    val romanizationText: String = "",
    val isQrc: Boolean = false,
)

val DefaultLyricSourcePriority: List<OnlineLyricSource> = listOf(
    OnlineLyricSource.AMLL,
    OnlineLyricSource.NETEASE,
    OnlineLyricSource.QQ,
    OnlineLyricSource.LRCLIB,
)

fun normalizeLyricSourcePriority(raw: List<OnlineLyricSource>): List<OnlineLyricSource> {
    val result = ArrayList<OnlineLyricSource>(DefaultLyricSourcePriority.size)
    for (src in raw) {
        if (src != OnlineLyricSource.AUTO && src !in result) {
            result.add(src)
        }
    }
    for (src in DefaultLyricSourcePriority) {
        if (src !in result) result.add(src)
    }
    return result
}

fun serializeLyricSourcePriority(list: List<OnlineLyricSource>): String =
    normalizeLyricSourcePriority(list).joinToString(",") { it.name }

fun deserializeLyricSourcePriority(raw: String?): List<OnlineLyricSource> {
    if (raw.isNullOrBlank()) return DefaultLyricSourcePriority
    val parsed = raw.split(",")
        .mapNotNull { token -> OnlineLyricSource.entries.firstOrNull { it.name == token.trim() } }
    return normalizeLyricSourcePriority(parsed)
}

/**
 * Filters candidates within the same lyric source by [minScore] and returns them
 * strictly ordered by highest match score first.
 */
fun selectBestCandidatesForSource(
    candidates: List<OnlineLyricCandidate>,
    minScore: Int = LyricMatchScore.AUTO_MATCH_MIN_SCORE,
): List<OnlineLyricCandidate> = candidates
    .filter { it.score >= minScore }
    .sortedByDescending { it.score }

class OnlineLyricRepository(
    context: Context,
    private val ncmClient: NcmClient? = null,
) {
    @Volatile
    var incognitoMode: Boolean = false

    @Volatile
    var priorityOrder: List<OnlineLyricSource> = DefaultLyricSourcePriority
        set(value) {
            field = normalizeLyricSourcePriority(value)
        }

    private val cacheDir = File(context.filesDir, "lyric_cache").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 3_500
        private const val READ_TIMEOUT_MS = 5_000
        private const val USER_AGENT = "MiuixPlayer/1.0.3 (LyricKt Android)"
    }

    fun cacheKeyFor(metadata: AudioMetadata): String {
        val raw = "${metadata.title.trim().lowercase()}|${metadata.artist.trim().lowercase()}|${metadata.durationMs / 1000L}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    fun readCache(metadata: AudioMetadata): CachedOnlineLyric? {
        val file = File(cacheDir, "${cacheKeyFor(metadata)}.json")
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<CachedOnlineLyric>(file.readText(StandardCharsets.UTF_8))
        }.getOrNull()
    }

    fun saveCache(metadata: AudioMetadata, entry: CachedOnlineLyric) {
        if (incognitoMode) return
        runCatching {
            val file = File(cacheDir, "${cacheKeyFor(metadata)}.json")
            file.writeText(json.encodeToString(entry), StandardCharsets.UTF_8)
        }
    }

    fun cacheDirectory(): File = cacheDir

    fun cacheCount(): Int = cacheDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.size ?: 0

    fun clearCache(): Int {
        val files = cacheDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
        var removed = 0
        for (f in files) if (f.delete()) removed++
        return removed
    }

    suspend fun searchCandidates(
        source: OnlineLyricSource,
        query: String,
        target: LyricMatchTarget,
    ): List<OnlineLyricCandidate> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()
        val raw = when (source) {
            OnlineLyricSource.NETEASE -> searchNetease(cleanQuery, target)
            OnlineLyricSource.AMLL -> searchAmll(cleanQuery, target)
            OnlineLyricSource.QQ -> searchQq(cleanQuery, target)
            OnlineLyricSource.LRCLIB -> searchLrcLib(cleanQuery, target)
            OnlineLyricSource.AUTO -> {
                val combined = ArrayList<OnlineLyricCandidate>()
                for (src in normalizeLyricSourcePriority(priorityOrder)) {
                    combined += when (src) {
                        OnlineLyricSource.AMLL -> runCatchingCancellable { searchAmll(cleanQuery, target).take(8) }.getOrDefault(emptyList())
                        OnlineLyricSource.NETEASE -> runCatchingCancellable { searchNetease(cleanQuery, target).take(8) }.getOrDefault(emptyList())
                        OnlineLyricSource.QQ -> runCatchingCancellable { searchQq(cleanQuery, target).take(8) }.getOrDefault(emptyList())
                        OnlineLyricSource.LRCLIB -> runCatchingCancellable { searchLrcLib(cleanQuery, target).take(6) }.getOrDefault(emptyList())
                        OnlineLyricSource.AUTO -> emptyList()
                    }
                }
                combined
            }
        }
        raw.sortedWith(
            compareByDescending<OnlineLyricCandidate> { it.score }
                .thenBy { sourcePriority(it.source) },
        ).take(25)
    }

    suspend fun fetchCandidateLyrics(candidate: OnlineLyricCandidate): CachedOnlineLyric? = withContext(Dispatchers.IO) {
        when (candidate.source) {
            OnlineLyricSource.NETEASE -> fetchNeteaseLyrics(candidate)
            OnlineLyricSource.AMLL -> fetchAmllLyrics(candidate)
            OnlineLyricSource.QQ -> fetchQqLyrics(candidate)
            OnlineLyricSource.LRCLIB -> {
                val text = candidate.directLyricsText?.takeIf { it.isNotBlank() } ?: return@withContext null
                CachedOnlineLyric(
                    sourceLabel = "LrcLib",
                    primaryText = text,
                )
            }
            OnlineLyricSource.AUTO -> null
        }
    }

    private suspend fun searchNetease(query: String, target: LyricMatchTarget): List<OnlineLyricCandidate> {
        val client = ncmClient ?: return emptyList()
        val songs = runCatchingCancellable { client.cloudSearch(query, limit = 12) }.getOrDefault(emptyList())
        return songs.map { song ->
            val score = LyricMatchScore.calculateScore(
                target,
                LyricMatchCandidateInfo(song.name, song.artists, song.album, song.durationMs),
            )
            OnlineLyricCandidate(
                id = "ncm:${song.id}",
                source = OnlineLyricSource.NETEASE,
                title = song.name,
                artist = song.artists,
                album = song.album,
                durationMs = song.durationMs,
                score = score,
                platformTag = "网易云 YRC",
                ncmSongId = song.id,
            )
        }.sortedByDescending { it.score }
    }

    private suspend fun fetchNeteaseLyrics(candidate: OnlineLyricCandidate): CachedOnlineLyric? {
        val client = ncmClient ?: return null
        val songId = candidate.ncmSongId ?: return null
        val bundle = runCatchingCancellable { client.getLyricNew(songId) }.getOrNull() ?: return null
        return when {
            bundle.yrcText.isNotBlank() -> CachedOnlineLyric(
                sourceLabel = "网易云 YRC",
                primaryText = bundle.yrcText,
                translationText = bundle.translationText,
                romanizationText = bundle.romanizationText,
            )
            bundle.lrcText.isNotBlank() -> CachedOnlineLyric(
                sourceLabel = "网易云 LRC",
                primaryText = bundle.lrcText,
                translationText = bundle.translationText,
                romanizationText = bundle.romanizationText,
            )
            else -> null
        }
    }

    suspend fun autoMatchBest(metadata: AudioMetadata): CachedOnlineLyric? = withContext(Dispatchers.IO) {
        val title = metadata.title.trim()
        if (title.isEmpty()) return@withContext null
        val artist = metadata.artist.trim()
        val target = LyricMatchTarget(
            title = title,
            artist = artist,
            album = metadata.album.trim(),
            durationMs = metadata.durationMs,
        )
        val queryWithDash = if (artist.isNotEmpty()) "$title - $artist" else title
        val queryPlain = if (artist.isNotEmpty()) "$title $artist" else title

        var fallbackLineLyric: CachedOnlineLyric? = null

        for (source in normalizeLyricSourcePriority(priorityOrder)) {
            when (source) {
                OnlineLyricSource.AMLL -> {
                    val bestList = selectBestCandidatesForSource(
                        runCatchingCancellable { searchAmll(queryWithDash, target) }.getOrDefault(emptyList()),
                    ).take(2)
                    for (cand in bestList) {
                        val fetched = runCatchingCancellable { fetchAmllLyrics(cand) }.getOrNull()
                        if (fetched != null) {
                            saveCache(metadata, fetched)
                            return@withContext fetched
                        }
                    }
                }
                OnlineLyricSource.NETEASE -> {
                    if (ncmClient == null) continue
                    val bestList = selectBestCandidatesForSource(
                        runCatchingCancellable { searchNetease(queryPlain, target) }.getOrDefault(emptyList()),
                    ).take(2)
                    for (cand in bestList) {
                        val fetched = runCatchingCancellable { fetchNeteaseLyrics(cand) }.getOrNull() ?: continue
                        if (fetched.sourceLabel.contains("YRC")) {
                            saveCache(metadata, fetched)
                            return@withContext fetched
                        }
                        if (fallbackLineLyric == null) fallbackLineLyric = fetched
                    }
                }
                OnlineLyricSource.QQ -> {
                    val bestList = selectBestCandidatesForSource(
                        runCatchingCancellable { searchQq(queryPlain, target) }.getOrDefault(emptyList()),
                    ).take(2)
                    for (cand in bestList) {
                        val fetched = runCatchingCancellable { fetchQqLyrics(cand) }.getOrNull() ?: continue
                        if (fetched.isQrc) {
                            saveCache(metadata, fetched)
                            return@withContext fetched
                        }
                        if (fallbackLineLyric == null) fallbackLineLyric = fetched
                    }
                }
                OnlineLyricSource.LRCLIB -> {
                    if (fallbackLineLyric != null) continue
                    val lrcBest = selectBestCandidatesForSource(
                        runCatchingCancellable { searchLrcLib(queryPlain, target) }.getOrDefault(emptyList())
                            .filter { !it.directLyricsText.isNullOrBlank() },
                    ).firstOrNull()
                    if (lrcBest != null) {
                        fallbackLineLyric = CachedOnlineLyric(
                            sourceLabel = "LrcLib",
                            primaryText = lrcBest.directLyricsText!!,
                        )
                    }
                }
                OnlineLyricSource.AUTO -> Unit
            }
        }

        if (fallbackLineLyric != null) {
            saveCache(metadata, fallbackLineLyric)
        }
        fallbackLineLyric
    }

    private fun sourcePriority(source: OnlineLyricSource): Int {
        val idx = normalizeLyricSourcePriority(priorityOrder).indexOf(source)
        return if (idx >= 0) idx else Int.MAX_VALUE
    }

    // region AMLL TTML DB
    private fun searchAmll(query: String, target: LyricMatchTarget): List<OnlineLyricCandidate> {
        val queries = LyricMatchScore.buildAmllSearchQueries(query)
        for (q in queries) {
            val params = buildList {
                q.q?.let { add("q=${urlEncode(it)}") }
                q.musicName?.let { add("musicName=${urlEncode(it)}") }
                q.artistName?.let { add("artistName=${urlEncode(it)}") }
                add("pageSize=30")
            }.joinToString("&")
            val body = httpGet("https://api.amll.dev/v1/lyrics/search?$params") ?: return emptyList()
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
            if (root["status"]?.jsonPrimitive?.content != "200") return emptyList()
            val items = root["data"]?.jsonObject?.get("items")?.jsonArray ?: continue
            val seen = HashSet<String>()
            val out = ArrayList<OnlineLyricCandidate>()
            for (el in items) {
                val obj = el as? JsonObject ?: continue
                val ncmIds = obj.stringList("ncmMusicIds")
                val qqIds = obj.stringList("qqMusicIds")
                val platform = when {
                    ncmIds.isNotEmpty() -> "ncm"
                    qqIds.isNotEmpty() -> "qq"
                    else -> continue
                }
                val dedupKeys = ncmIds.map { "ncm:$it" } + qqIds.map { "qq:$it" }
                if (dedupKeys.any { it in seen }) continue
                seen.addAll(dedupKeys)

                val names = obj.stringList("musicNames")
                val artists = obj.stringList("artistNames")
                val albums = obj.stringList("albumNames")
                val title = names.firstOrNull().orEmpty().ifBlank { "Unknown Song" }
                val artistStr = artists.joinToString(", ")
                val albumStr = albums.firstOrNull().orEmpty()
                val score = LyricMatchScore.calculateScore(
                    target,
                    LyricMatchCandidateInfo(title, artistStr, albumStr, 0L),
                )
                val ids = if (platform == "ncm") ncmIds else qqIds
                out += OnlineLyricCandidate(
                    id = "amll:$platform:${ids.first()}",
                    source = OnlineLyricSource.AMLL,
                    title = title,
                    artist = artistStr,
                    album = albumStr,
                    durationMs = 0L,
                    score = score,
                    platformTag = "AMLL TTML",
                    amllPlatform = platform,
                    amllIds = ids,
                )
            }
            if (out.isNotEmpty()) return out.sortedByDescending { it.score }
        }
        return emptyList()
    }

    private fun fetchAmllLyrics(candidate: OnlineLyricCandidate): CachedOnlineLyric? {
        val platform = candidate.amllPlatform ?: return null
        val key = if (platform == "qq") "qqMusicId" else "ncmMusicId"
        for (id in candidate.amllIds) {
            val body = httpGet("https://api.amll.dev/v1/lyrics/get?$key=${urlEncode(id)}") ?: continue
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: continue
            val ttml = root["data"]?.jsonObject?.get("lyrics")?.jsonPrimitive?.content ?: continue
            if (ttml.isNotBlank() && Regex("<tt(?:\\s|>)", RegexOption.IGNORE_CASE).containsMatchIn(ttml)) {
                return CachedOnlineLyric(
                    sourceLabel = "AMLL TTML ($platform)",
                    primaryText = ttml,
                )
            }
        }
        return null
    }
    // endregion

    // region QQ Music QRC
    private fun searchQq(query: String, target: LyricMatchTarget): List<OnlineLyricCandidate> {
        val cleanKeyword = query.trim().take(60)
        val searchId = (Random.nextLong(1_000_000_000_000L, 99_999_999_999_999L) + (System.currentTimeMillis() % 86_400_000L)).toString()
        val payload = """
            {
              "comm": {"ct":11,"cv":"1003006","v":"1003006","os_ver":"15","phonetype":"24122RKC7C","rom":"Redmi/miro/miro:15/AE3A.240806.005/OS2.0.102.0.VOMCNXM:user/release-keys","tmeAppID":"qqmusiclight","nettype":"NETWORK_WIFI","udid":"0","uid":"0"},
              "request": {
                "method": "DoSearchForQQMusicLite",
                "module": "music.search.SearchCgiService",
                "param": {
                  "search_id": ${jsonString(searchId)},
                  "remoteplace": "search.android.keyboard",
                  "query": ${jsonString(cleanKeyword)},
                  "search_type": 7,
                  "num_per_page": 20,
                  "page_num": 1,
                  "highlight": 0,
                  "nqc_flag": 0,
                  "page_id": 1,
                  "grp": 1
                }
              }
            }
        """.trimIndent()
        val body = httpPostJson("https://u.y.qq.com/cgi-bin/musicu.fcg", payload) ?: return emptyList()
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        val reqObj = root["request"]?.jsonObject ?: return emptyList()
        if (root["code"]?.jsonPrimitive?.content != "0" || reqObj["code"]?.jsonPrimitive?.content != "0") {
            return emptyList()
        }
        val songs = reqObj["data"]?.jsonObject?.get("body")?.jsonObject?.get("item_song")?.jsonArray ?: return emptyList()
        val out = ArrayList<OnlineLyricCandidate>()
        for (el in songs) {
            val info = el as? JsonObject ?: continue
            val songId = info["id"]?.jsonPrimitive?.longOrNull ?: continue
            val mid = info["mid"]?.jsonPrimitive?.content.orEmpty()
            val title = info["title"]?.jsonPrimitive?.content.orEmpty().ifBlank { "Unknown Song" }
            val singers = info["singer"]?.jsonArray?.mapNotNull {
                (it as? JsonObject)?.get("name")?.jsonPrimitive?.content
            }?.joinToString(", ").orEmpty()
            val album = info["album"]?.jsonObject?.get("name")?.jsonPrimitive?.content.orEmpty()
            val intervalSec = info["interval"]?.jsonPrimitive?.longOrNull ?: 0L
            val durMs = intervalSec * 1_000L
            val score = LyricMatchScore.calculateScore(
                target,
                LyricMatchCandidateInfo(title, singers, album, durMs),
            )
            out += OnlineLyricCandidate(
                id = "qq:$mid:$songId",
                source = OnlineLyricSource.QQ,
                title = title,
                artist = singers,
                album = album,
                durationMs = durMs,
                score = score,
                platformTag = "QQ QRC",
                qqMid = mid,
                qqSongId = songId,
            )
        }
        return out.sortedByDescending { it.score }
    }

    private fun fetchQqLyrics(candidate: OnlineLyricCandidate): CachedOnlineLyric? {
        val songId = candidate.qqSongId ?: return null
        val payload = """
            {
              "comm": {"ct":11,"cv":"1003006","v":"1003006","os_ver":"15","phonetype":"24122RKC7C","rom":"Redmi/miro/miro:15/AE3A.240806.005/OS2.0.102.0.VOMCNXM:user/release-keys","tmeAppID":"qqmusiclight","nettype":"NETWORK_WIFI","udid":"0","uid":"0"},
              "request": {
                "method": "GetPlayLyricInfo",
                "module": "music.musichallSong.PlayLyricInfo",
                "param": {
                  "albumName": ${jsonString(toBase64(candidate.album))},
                  "crypt": 1,
                  "ct": 19,
                  "cv": 2111,
                  "interval": ${candidate.durationMs / 1000L},
                  "lrc_t": 0,
                  "qrc": 1,
                  "qrc_t": 0,
                  "roma": 1,
                  "roma_t": 0,
                  "singerName": ${jsonString(toBase64(candidate.artist))},
                  "songID": $songId,
                  "songName": ${jsonString(toBase64(candidate.title))},
                  "trans": 1,
                  "trans_t": 0,
                  "type": 0
                }
              }
            }
        """.trimIndent()
        val body = httpPostJson("https://u.y.qq.com/cgi-bin/musicu.fcg", payload) ?: return null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val data = root["request"]?.jsonObject?.get("data")?.jsonObject ?: return null
        val lyricHex = data["lyric"]?.jsonPrimitive?.content.orEmpty()
        if (lyricHex.isBlank()) return null

        val primary = runCatching { QrcDecryptor.decryptHex(lyricHex) }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val transHex = data["trans"]?.jsonPrimitive?.content.orEmpty()
        val romaHex = data["roma"]?.jsonPrimitive?.content.orEmpty()
        val trans = if (transHex.isNotBlank()) runCatching { QrcDecryptor.decryptHex(transHex) }.getOrDefault("") else ""
        val roma = if (romaHex.isNotBlank()) runCatching { QrcDecryptor.decryptHex(romaHex) }.getOrDefault("") else ""
        val isQrc = QrcDecryptor.looksLikeQrc(primary)
        return CachedOnlineLyric(
            sourceLabel = if (isQrc) "QQ QRC" else "QQ LRC",
            primaryText = primary,
            translationText = trans,
            romanizationText = roma,
            isQrc = isQrc,
        )
    }
    // endregion

    // region LrcLib
    private fun searchLrcLib(query: String, target: LyricMatchTarget): List<OnlineLyricCandidate> {
        val body = httpGet("https://lrclib.net/api/search?q=${urlEncode(query)}") ?: return emptyList()
        val items = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: return emptyList()
        val out = ArrayList<OnlineLyricCandidate>()
        for (el in items) {
            val obj = el as? JsonObject ?: continue
            val synced = obj["syncedLyrics"]?.jsonPrimitive?.content.orEmpty()
            val plain = obj["plainLyrics"]?.jsonPrimitive?.content.orEmpty()
            if (synced.isBlank() && plain.isBlank()) continue
            val id = obj["id"]?.jsonPrimitive?.content.orEmpty()
            val title = obj["trackName"]?.jsonPrimitive?.content.orEmpty().ifBlank { "Unknown" }
            val artist = obj["artistName"]?.jsonPrimitive?.content.orEmpty()
            val album = obj["albumName"]?.jsonPrimitive?.content.orEmpty()
            val durSec = obj["duration"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
            val durMs = (durSec * 1_000.0).toLong()
            val score = LyricMatchScore.calculateScore(
                target,
                LyricMatchCandidateInfo(title, artist, album, durMs),
            )
            out += OnlineLyricCandidate(
                id = "lrclib:$id",
                source = OnlineLyricSource.LRCLIB,
                title = title,
                artist = artist,
                album = album,
                durationMs = durMs,
                score = score,
                platformTag = if (synced.isNotBlank()) "LrcLib 同步" else "LrcLib 纯文本",
                directLyricsText = synced.ifBlank { plain },
            )
        }
        return out.sortedByDescending { it.score }
    }
    // endregion

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpPostJson(urlStr: String, body: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Cookie", "tmeLoginType=-1;")
                setRequestProperty("User-Agent", "okhttp/3.14.9")
            }
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun JsonObject.stringList(key: String): List<String> {
        val arr = this[key] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { runCatching { it.jsonPrimitive.content }.getOrNull()?.takeIf { s -> s.isNotBlank() } }
    }

    private fun urlEncode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private fun toBase64(value: String): String =
        Base64.getEncoder().encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun jsonString(value: String): String = json.encodeToString(value)
}
