package io.github.zennmn.fluentplayer.core.ncm

import android.content.Context
import io.github.zennmn.fluentplayer.core.runCatchingCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Deduplicates track IDs while preserving exact playlist order, then splits into
 * a fast initial chunk ([firstChunkSize]) followed by larger detail batches ([batchSize]).
 */
fun chunkTrackIdsForDetail(
    trackIds: List<Long>,
    firstChunkSize: Int = 200,
    batchSize: Int = 400,
): List<List<Long>> {
    if (trackIds.isEmpty()) return emptyList()
    val safeFirst = firstChunkSize.coerceAtLeast(1)
    val safeBatch = batchSize.coerceAtLeast(1)
    val deduped = LinkedHashSet<Long>(trackIds.size)
    deduped.addAll(trackIds)
    val ordered = deduped.toList()
    val result = ArrayList<List<Long>>()
    var offset = 0
    val firstEnd = minOf(safeFirst, ordered.size)
    result.add(ordered.subList(0, firstEnd))
    offset = firstEnd
    while (offset < ordered.size) {
        val end = minOf(offset + safeBatch, ordered.size)
        result.add(ordered.subList(offset, end))
        offset = end
    }
    return result
}

/**
 * Dual-mode Netease Cloud Music client derived from `SPlayer-Dev/ncm-api-rs` (WTFPL):
 * 1) Built-in direct mode: executes WEAPI / EAPI encryption directly on device (zero `.so` / server needed).
 * 2) External `ncm-server` mode: delegates to a user-hosted `ncm-api-rs --features server` HTTP endpoint.
 */
class NcmClient(context: Context) {
    private val prefs = context.getSharedPreferences("fluent_ncm_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    companion object {
        private const val API_DOMAIN = "https://interface.music.163.com"
        private const val DOMAIN = "https://music.163.com"
        private const val UA_WEAPI =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36 Edg/124.0.0.0"
        const val UA_PC =
            "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Safari/537.36 Chrome/91.0.4472.164 NeteaseMusicDesktop/3.0.18.203152"

        fun normalizeImageUrl(raw: String, sizePx: Int = 360): String {
            if (raw.isBlank()) return ""
            val https = raw.trim().replaceFirst(Regex("^http://"), "https://")
            return if (https.contains("?")) "$https&param=${sizePx}y${sizePx}"
            else "$https?param=${sizePx}y${sizePx}"
        }

        fun normalizeAudioUrl(raw: String): String = raw.trim()
    }

    private enum class CryptoMode { WEAPI, EAPI }

    @Volatile
    var useExternalServer: Boolean = prefs.getBoolean("use_external_server", false)
        private set

    @Volatile
    var serverBaseUrl: String = prefs.getString("server_base_url", "").orEmpty()
        private set

    private val deviceId: String = prefs.getString("device_id", null) ?: NcmCrypto.generateDeviceId().also {
        prefs.edit().putString("device_id", it).apply()
    }
    private val wnmcid: String = prefs.getString("wnmcid", null) ?: NcmCrypto.generateWnmcid().also {
        prefs.edit().putString("wnmcid", it).apply()
    }

    @Volatile
    private var cookieString: String = prefs.getString("cookie", "").orEmpty()

    @Volatile
    private var vipCookieString: String = prefs.getString("vip_audio_cookie", "").orEmpty()

    @Volatile
    var sharedVipMode: Boolean = prefs.getBoolean("shared_vip_mode", false)
        private set

    @Volatile
    private var anonymousToken: String = prefs.getString("anonymous_token", "").orEmpty()

    /** When true, personal MUSIC_U cookie is stripped from requests without clearing saved login. */
    @Volatile
    var incognitoMode: Boolean = false

    fun hasLoginCookie(): Boolean = parseCookie(cookieString).containsKey("MUSIC_U")

    fun hasVipCookie(): Boolean = parseCookie(vipCookieString).containsKey("MUSIC_U")

    fun setSharedVipMode(enabled: Boolean) {
        sharedVipMode = enabled
        prefs.edit().putBoolean("shared_vip_mode", enabled).apply()
    }

    fun updateServerConfig(useExternal: Boolean, baseUrl: String) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        useExternalServer = useExternal && cleanUrl.isNotEmpty()
        serverBaseUrl = cleanUrl
        prefs.edit()
            .putBoolean("use_external_server", useExternalServer)
            .putString("server_base_url", serverBaseUrl)
            .apply()
    }

    fun setRawCookie(raw: String) {
        cookieString = normalizeRawCookie(raw)
        prefs.edit().putString("cookie", cookieString).apply()
    }

    fun setVipRawCookie(raw: String) {
        vipCookieString = normalizeRawCookie(raw)
        prefs.edit().putString("vip_audio_cookie", vipCookieString).apply()
    }

    private fun normalizeRawCookie(raw: String): String {
        val cleaned = raw.trim()
        val parsed = parseCookie(cleaned)
        return if (parsed.isEmpty() && !cleaned.contains("=") && cleaned.length > 20) {
            "MUSIC_U=$cleaned; os=pc; appver=3.1.17.204416"
        } else {
            serializeCookie(parsed)
        }
    }

    fun clearSession() {
        cookieString = ""
        prefs.edit().remove("cookie").apply()
    }

    fun clearVipSession() {
        vipCookieString = ""
        prefs.edit().remove("vip_audio_cookie").apply()
    }

    suspend fun ensureAnonymousIfNeeded() = withContext(Dispatchers.IO) {
        if (hasLoginCookie() || anonymousToken.isNotBlank()) return@withContext
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/register/anonimous", emptyMap())
            } else {
                val username = NcmCrypto.encodeAnonymousUsername(deviceId)
                directPost(
                    uri = "/api/register/anonimous",
                    data = buildJsonObject { put("username", username) },
                    mode = CryptoMode.WEAPI,
                )
            }
            val parsed = parseResponseCookies(res.setCookies)
            val musicA = parsed["MUSIC_A"]
            if (!musicA.isNullOrBlank()) {
                anonymousToken = musicA
                prefs.edit().putString("anonymous_token", musicA).apply()
            }
        }
    }

    suspend fun createQrLogin(): Pair<String, String> = withContext(Dispatchers.IO) {
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet("/login/qr/key", mapOf("timestamp" to System.currentTimeMillis().toString()))
        } else {
            directPost(
                uri = "/api/login/qrcode/unikey",
                data = buildJsonObject { put("type", 3) },
                mode = CryptoMode.EAPI,
            )
        }
        val key = res.body["data"]?.jsonObject?.get("unikey")?.jsonPrimitive?.contentOrNull
            ?: res.body["unikey"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("未能获取网易云登录二维码 key")
        key to "https://music.163.com/login?codekey=$key"
    }

    suspend fun checkQrLogin(key: String, saveToVip: Boolean = false): NcmQrStatus = withContext(Dispatchers.IO) {
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet(
                "/login/qr/check",
                mapOf("key" to key, "timestamp" to System.currentTimeMillis().toString()),
            )
        } else {
            directPost(
                uri = "/api/login/qrcode/client/login",
                data = buildJsonObject {
                    put("key", key)
                    put("type", 3)
                },
                mode = CryptoMode.EAPI,
            )
        }
        val code = res.body["code"]?.jsonPrimitive?.intOrNull ?: 0
        val message = res.body["message"]?.jsonPrimitive?.contentOrNull
            ?: res.body["msg"]?.jsonPrimitive?.contentOrNull
            ?: when (code) {
                800 -> "二维码已过期，请点击刷新"
                801 -> "请使用网易云音乐 App 扫码登录"
                802 -> "扫码成功，请在手机上确认登录"
                803 -> "登录成功"
                else -> "状态码 $code"
            }
        var mergedCookie = ""
        if (code == 803) {
            val bodyCookie = res.body["cookie"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val baseCookie = if (saveToVip) vipCookieString else cookieString
            mergedCookie = mergeSetCookies(baseCookie, bodyCookie, res.setCookies)
            if (mergedCookie.isNotBlank()) {
                if (saveToVip) {
                    vipCookieString = mergedCookie
                    prefs.edit().putString("vip_audio_cookie", vipCookieString).apply()
                } else {
                    cookieString = mergedCookie
                    prefs.edit().putString("cookie", cookieString).apply()
                }
            }
        }
        NcmQrStatus(code = code, message = message, cookie = mergedCookie)
    }

    suspend fun getLoginStatus(): NcmAccount? = getLoginStatusForCookie(overrideCookie = null)

    suspend fun getLoginStatusForCookie(overrideCookie: String? = null): NcmAccount? = withContext(Dispatchers.IO) {
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet(
                "/login/status",
                mapOf("timestamp" to System.currentTimeMillis().toString()),
                overrideCookie = overrideCookie,
            )
        } else {
            directPost(
                uri = "/api/w/nuser/account/get",
                data = buildJsonObject {},
                mode = CryptoMode.WEAPI,
                overrideCookie = overrideCookie,
            )
        }
        val root = res.body["data"]?.jsonObject ?: res.body
        val profile = root["profile"]?.jsonObject ?: return@withContext null
        val uid = profile["userId"]?.jsonPrimitive?.longOrNull ?: return@withContext null
        val nickname = profile["nickname"]?.jsonPrimitive?.contentOrNull ?: "网易云用户"
        val avatarUrl = profile["avatarUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val vipType = profile["vipType"]?.jsonPrimitive?.intOrNull ?: 0
        NcmAccount(uid = uid, nickname = nickname, avatarUrl = normalizeImageUrl(avatarUrl, 160), vipType = vipType)
    }

    suspend fun loginWithCookie(rawCookie: String): NcmAccount? = withContext(Dispatchers.IO) {
        setRawCookie(rawCookie)
        val account = getLoginStatusForCookie(overrideCookie = cookieString)
        if (account == null) {
            clearSession()
        }
        account
    }

    suspend fun loginVipWithCookie(rawCookie: String): NcmAccount? = withContext(Dispatchers.IO) {
        setVipRawCookie(rawCookie)
        val account = getLoginStatusForCookie(overrideCookie = vipCookieString)
        if (account == null) {
            clearVipSession()
        }
        account
    }

    fun getVipCookieForStatusCheck(): String = vipCookieString

    suspend fun cloudSearch(keywords: String, limit: Int = 30, offset: Int = 0): List<NcmSong> = withContext(Dispatchers.IO) {
        val clean = keywords.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        ensureAnonymousIfNeeded()
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet(
                "/cloudsearch",
                mapOf(
                    "keywords" to clean,
                    "type" to "1",
                    "limit" to limit.toString(),
                    "offset" to offset.toString(),
                ),
            )
        } else {
            directPost(
                uri = "/api/cloudsearch/pc",
                data = buildJsonObject {
                    put("s", clean)
                    put("type", 1)
                    put("limit", limit)
                    put("offset", offset)
                    put("total", true)
                },
                mode = CryptoMode.EAPI,
            )
        }
        val songs = res.body["result"]?.jsonObject?.get("songs")?.jsonArray ?: return@withContext emptyList()
        parseSongsArray(songs)
    }

    suspend fun getSongUrl(songId: Long, quality: NcmAudioQuality): NcmSongUrl? = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        if (useExternalServer && serverBaseUrl.isNotBlank()) {
            val res = serverGet(
                "/song/url/v1",
                mapOf("id" to songId.toString(), "level" to quality.level),
                isAudioUrlRequest = true,
            )
            return@withContext parseSongUrlResponse(res.body)
                ?: throw IllegalStateException(extractErrorReason(res.body))
        }

        val attempts = buildList {
            add(CryptoMode.EAPI to quality.level)
            add(CryptoMode.WEAPI to quality.level)
            if (quality.level != "standard") {
                add(CryptoMode.WEAPI to "standard")
            }
        }

        var lastReason = "未返回有效播放链接"
        for ((mode, level) in attempts) {
            val res = runCatchingCancellable {
                directPost(
                    uri = "/api/song/enhance/player/url/v1",
                    data = buildJsonObject {
                        put("ids", "[$songId]")
                        put("level", level)
                        put("encodeType", "flac")
                        if (level == "sky") put("immerseType", "c51")
                    },
                    mode = mode,
                    isAudioUrlRequest = true,
                )
            }.getOrElse { err ->
                lastReason = err.message ?: "网络请求异常"
                continue
            }
            val parsed = parseSongUrlResponse(res.body)
            if (parsed != null) return@withContext parsed
            lastReason = extractErrorReason(res.body)
        }
        throw IllegalStateException(lastReason)
    }

    private fun parseSongUrlResponse(body: JsonObject): NcmSongUrl? {
        val first = body["data"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
        val url = first["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (url.isBlank()) return null
        val br = first["br"]?.jsonPrimitive?.longOrNull ?: 0L
        val type = first["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val freeTrialInfo = first["freeTrialInfo"]
        val isTrial = freeTrialInfo != null && freeTrialInfo.toString() != "null"
        return NcmSongUrl(
            url = normalizeAudioUrl(url),
            bitrateBps = br,
            type = type.uppercase(),
            isTrial = isTrial,
        )
    }

    private fun extractErrorReason(body: JsonObject): String {
        val code = body["code"]?.jsonPrimitive?.intOrNull
        val msg = body["message"]?.jsonPrimitive?.contentOrNull
            ?: body["msg"]?.jsonPrimitive?.contentOrNull
        if (!msg.isNullOrBlank()) return if (code != null) "$msg (code=$code)" else msg
        val itemCode = body["data"]?.jsonArray?.firstOrNull()?.jsonObject?.get("code")?.jsonPrimitive?.intOrNull
        return when {
            itemCode == -110 -> "无版权或需要黑胶会员 (code=-110)"
            itemCode == 404 -> "音源不可用 (code=404)"
            code == -460 -> "触发风控限制 (code=-460)"
            code != null && code != 200 -> "接口返回异常 (code=$code)"
            itemCode != null && itemCode != 200 -> "无法播放 (code=$itemCode)"
            else -> "未返回播放链接（可能需要会员或版权受限）"
        }
    }

    suspend fun getLyricNew(songId: Long): NcmLyricBundle = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet("/lyric/new", mapOf("id" to songId.toString()))
        } else {
            directPost(
                uri = "/api/song/lyric/v1",
                data = buildJsonObject {
                    put("id", songId.toString())
                    put("cp", false)
                    put("tv", 0)
                    put("lv", 0)
                    put("rv", 0)
                    put("kv", 0)
                    put("yv", 0)
                    put("ytv", 0)
                    put("yrv", 0)
                },
                mode = CryptoMode.EAPI,
            )
        }
        NcmLyricBundle(
            yrcText = res.body["yrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull.orEmpty(),
            lrcText = res.body["lrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull.orEmpty(),
            translationText = res.body["tlyric"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull.orEmpty(),
            romanizationText = res.body["romalrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }

    suspend fun getPersonalizedPlaylists(limit: Int = 18): List<NcmPlaylist> = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet("/personalized", mapOf("limit" to limit.toString()))
        } else {
            directPost(
                uri = "/api/personalized/playlist",
                data = buildJsonObject {
                    put("limit", limit)
                    put("total", true)
                    put("n", 1000)
                },
                mode = CryptoMode.WEAPI,
            )
        }
        val arr = res.body["result"]?.jsonArray ?: return@withContext emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            NcmPlaylist(
                id = id,
                name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                coverUrl = normalizeImageUrl(obj["picUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(), 300),
                trackCount = obj["trackCount"]?.jsonPrimitive?.intOrNull ?: 0,
                playCount = obj["playCount"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        }
    }

    suspend fun getDailyRecommendSongs(): List<NcmSong> = withContext(Dispatchers.IO) {
        if (!hasLoginCookie()) return@withContext emptyList()
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet("/recommend/songs", emptyMap())
        } else {
            directPost(
                uri = "/api/v3/discovery/recommend/songs",
                data = buildJsonObject {},
                mode = CryptoMode.WEAPI,
            )
        }
        val songs = res.body["data"]?.jsonObject?.get("dailySongs")?.jsonArray ?: return@withContext emptyList()
        parseSongsArray(songs)
    }

    suspend fun getToplists(): List<NcmPlaylist> = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet("/toplist", emptyMap())
        } else {
            directPost(
                uri = "/api/toplist",
                data = buildJsonObject {},
                mode = CryptoMode.WEAPI,
            )
        }
        val arr = res.body["list"]?.jsonArray ?: return@withContext emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            NcmPlaylist(
                id = id,
                name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                coverUrl = normalizeImageUrl(obj["coverImgUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(), 300),
                trackCount = obj["trackCount"]?.jsonPrimitive?.intOrNull ?: 0,
                playCount = obj["playCount"]?.jsonPrimitive?.longOrNull ?: 0L,
                creatorName = obj["updateFrequency"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }
    }

    suspend fun getPersonalizedNewSongs(limit: Int = 18): List<NcmSong> = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet("/personalized/newsong", mapOf("limit" to limit.toString()))
        } else {
            directPost(
                uri = "/api/personalized/newsong",
                data = buildJsonObject {
                    put("type", "recommend")
                    put("limit", limit)
                    put("areaId", 0)
                },
                mode = CryptoMode.WEAPI,
            )
        }
        val arr = res.body["result"]?.jsonArray ?: return@withContext emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val songObj = obj["song"]?.jsonObject ?: obj
            val id = obj["id"]?.jsonPrimitive?.longOrNull
                ?: songObj["id"]?.jsonPrimitive?.longOrNull
                ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull
                ?: songObj["name"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val artists = songObj["artists"]?.jsonArray
                ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
                ?.joinToString(" / ")
                .orEmpty()
            val albumObj = songObj["album"]?.jsonObject
            val albumName = albumObj?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
            val rawPic = obj["picUrl"]?.jsonPrimitive?.contentOrNull
                ?: albumObj?.get("picUrl")?.jsonPrimitive?.contentOrNull
                ?: ""
            val durationMs = songObj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            val fee = songObj["fee"]?.jsonPrimitive?.intOrNull ?: 0
            NcmSong(
                id = id,
                name = name,
                artists = artists.ifBlank { "未知艺术家" },
                album = albumName,
                artworkUrl = normalizeImageUrl(rawPic, 300),
                durationMs = durationMs,
                fee = fee,
            )
        }
    }

    suspend fun getUserPlaylists(uid: Long): List<NcmPlaylist> = withContext(Dispatchers.IO) {
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet("/user/playlist", mapOf("uid" to uid.toString(), "limit" to "200"))
        } else {
            directPost(
                uri = "/api/user/playlist",
                data = buildJsonObject {
                    put("uid", uid.toString())
                    put("limit", 200)
                    put("offset", 0)
                    put("includeVideo", true)
                },
                mode = CryptoMode.WEAPI,
            )
        }
        val arr = res.body["playlist"]?.jsonArray ?: return@withContext emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            NcmPlaylist(
                id = id,
                name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                coverUrl = normalizeImageUrl(obj["coverImgUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(), 300),
                trackCount = obj["trackCount"]?.jsonPrimitive?.intOrNull ?: 0,
                playCount = obj["playCount"]?.jsonPrimitive?.longOrNull ?: 0L,
                creatorName = obj["creator"]?.jsonObject?.get("nickname")?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }
    }

    suspend fun getPlaylistTracks(
        playlistId: Long,
        limit: Int = Int.MAX_VALUE,
        onProgress: (suspend (loaded: List<NcmSong>, totalExpected: Int) -> Unit)? = null,
    ): List<NcmSong> = withContext(Dispatchers.IO) {
        val maxItems = if (limit == Int.MAX_VALUE) 10_000 else limit.coerceAtLeast(1)
        if (useExternalServer && serverBaseUrl.isNotBlank()) {
            val pageSize = 500
            var offset = 0
            val accumulated = ArrayList<NcmSong>()
            val seenIds = HashSet<Long>()
            while (accumulated.size < maxItems) {
                val requestLimit = minOf(pageSize, maxItems - accumulated.size)
                val res = serverGet(
                    "/playlist/track/all",
                    mapOf(
                        "id" to playlistId.toString(),
                        "limit" to requestLimit.toString(),
                        "offset" to offset.toString(),
                    ),
                )
                val songsArr = res.body["songs"]?.jsonArray ?: break
                val pageSongs = parseSongsArray(songsArr)
                if (pageSongs.isEmpty()) break
                var addedCount = 0
                for (song in pageSongs) {
                    if (seenIds.add(song.id)) {
                        accumulated.add(song)
                        addedCount++
                    }
                }
                if (addedCount > 0) {
                    onProgress?.invoke(accumulated.toList(), accumulated.size)
                }
                if (addedCount == 0 || pageSongs.size < requestLimit) break
                offset += pageSongs.size
            }
            return@withContext accumulated
        }

        // Direct two-step protocol matching ncm-api-rs/src/api/playlist_track_all.rs
        val detailRes = directPost(
            uri = "/api/v6/playlist/detail",
            data = buildJsonObject {
                put("id", playlistId.toString())
                put("n", 100000)
                put("s", 8)
            },
            mode = CryptoMode.EAPI,
        )
        val rawIds = detailRes.body["playlist"]?.jsonObject?.get("trackIds")?.jsonArray
            ?.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.longOrNull }
            .orEmpty()
        val cappedIds = if (limit < Int.MAX_VALUE) rawIds.take(maxItems) else rawIds
        val chunks = chunkTrackIdsForDetail(cappedIds, firstChunkSize = 200, batchSize = 400)
        val totalExpected = chunks.sumOf { it.size }
        if (totalExpected == 0) return@withContext emptyList()

        val accumulated = ArrayList<NcmSong>(totalExpected)
        for (chunk in chunks) {
            val cJson = buildJsonArray {
                chunk.forEach { tid ->
                    add(buildJsonObject { put("id", tid) })
                }
            }.toString()
            val songsRes = directPost(
                uri = "/api/v3/song/detail",
                data = buildJsonObject { put("c", cJson) },
                mode = CryptoMode.EAPI,
            )
            val songsArr = songsRes.body["songs"]?.jsonArray ?: continue
            val byId = parseSongsArray(songsArr).associateBy { it.id }
            for (tid in chunk) {
                byId[tid]?.let { accumulated.add(it) }
            }
            onProgress?.invoke(accumulated.toList(), totalExpected)
        }
        accumulated
    }

    /**
     * Fetches liked song IDs for the primary NetEase account (`isAudioUrlRequest = false`
     * so shared VIP mode never leaks into the donor VIP account).
     */
    suspend fun getLikeList(uid: Long): Set<Long> = withContext(Dispatchers.IO) {
        if (incognitoMode || !hasLoginCookie()) return@withContext emptySet()
        val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
            serverGet(
                "/likelist",
                mapOf("uid" to uid.toString(), "timestamp" to System.currentTimeMillis().toString()),
                isAudioUrlRequest = false,
            )
        } else {
            directPost(
                uri = "/api/song/like/get",
                data = buildJsonObject { put("uid", uid) },
                mode = CryptoMode.WEAPI,
                isAudioUrlRequest = false,
            )
        }
        val ids = res.body["ids"]?.jsonArray ?: return@withContext emptySet()
        ids.mapNotNullTo(LinkedHashSet()) { it.jsonPrimitive.longOrNull }
    }

    /**
     * Likes or unlikes a song on the primary NetEase account (`isAudioUrlRequest = false`).
     * Tries EAPI first then falls back to WEAPI to reduce risk-control rejections.
     */
    suspend fun likeSong(songId: Long, like: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (incognitoMode || !hasLoginCookie()) return@withContext false
        if (useExternalServer && serverBaseUrl.isNotBlank()) {
            val res = serverGet(
                "/like",
                mapOf(
                    "id" to songId.toString(),
                    "like" to like.toString(),
                    "timestamp" to System.currentTimeMillis().toString(),
                ),
                isAudioUrlRequest = false,
            )
            return@withContext (res.body["code"]?.jsonPrimitive?.intOrNull ?: 0) == 200
        }

        val payload = buildJsonObject {
            put("alg", "itembased")
            put("trackId", songId.toString())
            put("like", like)
            put("time", "3")
        }
        val eapiRes = runCatchingCancellable {
            directPost(
                uri = "/api/radio/like",
                data = payload,
                mode = CryptoMode.EAPI,
                isAudioUrlRequest = false,
            )
        }.getOrNull()
        if ((eapiRes?.body?.get("code")?.jsonPrimitive?.intOrNull ?: 0) == 200) {
            return@withContext true
        }
        val weapiRes = runCatchingCancellable {
            directPost(
                uri = "/api/radio/like",
                data = payload,
                mode = CryptoMode.WEAPI,
                isAudioUrlRequest = false,
            )
        }.getOrNull()
        (weapiRes?.body?.get("code")?.jsonPrimitive?.intOrNull ?: 0) == 200
    }

    private fun parseSongsArray(arr: JsonArray): List<NcmSong> = arr.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
        val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val artistsArr = obj["ar"]?.jsonArray ?: obj["artists"]?.jsonArray
        val artists = artistsArr?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
            ?.joinToString(" / ")
            .orEmpty()
            .ifBlank { "未知艺术家" }
        val albumObj = obj["al"]?.jsonObject ?: obj["album"]?.jsonObject
        val album = albumObj?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
        val picUrl = albumObj?.get("picUrl")?.jsonPrimitive?.contentOrNull.orEmpty()
        val dt = obj["dt"]?.jsonPrimitive?.longOrNull ?: obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
        val fee = obj["fee"]?.jsonPrimitive?.intOrNull ?: 0
        NcmSong(
            id = id,
            name = name,
            artists = artists,
            album = album,
            artworkUrl = normalizeImageUrl(picUrl, 512),
            durationMs = dt,
            fee = fee,
        )
    }

    private data class RawResponse(val body: JsonObject, val setCookies: List<String>)

    private fun serverGet(
        path: String,
        params: Map<String, String>,
        isAudioUrlRequest: Boolean = false,
        overrideCookie: String? = null,
    ): RawResponse {
        val merged = LinkedHashMap<String, String>(params)
        val selectedCookie = if (overrideCookie != null) {
            overrideCookie.trim().ifEmpty { null }
        } else {
            selectNcmCookieForRequest(
                isAudioUrlRequest = isAudioUrlRequest,
                incognitoMode = incognitoMode,
                sharedVipMode = sharedVipMode,
                primaryCookie = cookieString,
                vipCookie = vipCookieString,
            )
        }
        if (selectedCookie != null) {
            merged["cookie"] = selectedCookie
        } else if (incognitoMode && anonymousToken.isNotBlank()) {
            merged["cookie"] = "MUSIC_A=$anonymousToken; os=pc; appver=3.1.17.204416"
        }
        val query = merged.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val urlStr = if (query.isNotEmpty()) "$serverBaseUrl$path?$query" else "$serverBaseUrl$path"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
        }
        return readResponse(conn)
    }

    private fun directPost(
        uri: String,
        data: JsonObject,
        mode: CryptoMode,
        isAudioUrlRequest: Boolean = false,
        overrideCookie: String? = null,
    ): RawResponse {
        val cookieMap = buildCookieMap(uri, isAudioUrlRequest, overrideCookie)
        val cookieHeader = serializeCookie(cookieMap)
        val csrf = cookieMap["__csrf"].orEmpty()

        val targetUrl: String
        val formMap: Map<String, String>
        val ua: String
        val requestCookieHeader: String

        if (mode == CryptoMode.WEAPI) {
            val payload = buildJsonObject {
                data.forEach { (k, v) -> put(k, v) }
                put("csrf_token", csrf)
            }
            formMap = NcmCrypto.weapi(payload.toString())
            targetUrl = "$DOMAIN/weapi/${uri.removePrefix("/api/")}"
            ua = UA_WEAPI
            requestCookieHeader = cookieHeader
        } else {
            val nowSec = (System.currentTimeMillis() / 1000L).toString()
            val reqId = "${System.currentTimeMillis()}_${(100..999).random().toString().padStart(4, '0')}"
            val headerMap = LinkedHashMap<String, String>().apply {
                put("osver", cookieMap["osver"].orEmpty())
                put("deviceId", cookieMap["deviceId"].orEmpty())
                put("os", cookieMap["os"].orEmpty())
                put("appver", cookieMap["appver"].orEmpty())
                put("versioncode", cookieMap["versioncode"] ?: "140")
                put("mobilename", cookieMap["mobilename"].orEmpty())
                put("buildver", cookieMap["buildver"] ?: nowSec)
                put("resolution", cookieMap["resolution"] ?: "1920x1080")
                put("__csrf", csrf)
                put("channel", cookieMap["channel"].orEmpty())
                put("requestId", reqId)
                cookieMap["MUSIC_U"]?.let { put("MUSIC_U", it) }
                cookieMap["MUSIC_A"]?.let { put("MUSIC_A", it) }
            }
            val headerObj = buildJsonObject {
                headerMap.forEach { (k, v) -> put(k, v) }
            }
            val payload = buildJsonObject {
                data.forEach { (k, v) -> put(k, v) }
                put("header", headerObj)
                put("e_r", false)
            }
            formMap = NcmCrypto.eapi(uri, payload.toString())
            targetUrl = "$API_DOMAIN/eapi/${uri.removePrefix("/api/")}"
            // Must match os=pc to avoid Netease -460 risk control
            ua = UA_PC
            requestCookieHeader = headerMap.entries.joinToString("; ") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
        }

        val bodyBytes = formMap.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }.toByteArray(StandardCharsets.UTF_8)

        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("User-Agent", ua)
            setRequestProperty("Cookie", requestCookieHeader)
            if (mode == CryptoMode.WEAPI) {
                setRequestProperty("Referer", DOMAIN)
            }
            outputStream.use { it.write(bodyBytes) }
        }
        return readResponse(conn)
    }

    private fun readResponse(conn: HttpURLConnection): RawResponse {
        try {
            val stream = if (conn.responseCode in 200..399) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            val setCookies = conn.headerFields.entries
                .firstOrNull { it.key.equals("Set-Cookie", ignoreCase = true) }
                ?.value
                .orEmpty()
            val parsed = runCatching { json.parseToJsonElement(text).jsonObject }
                .getOrElse { buildJsonObject { put("raw", text) } }
            return RawResponse(body = parsed, setCookies = setCookies)
        } finally {
            conn.disconnect()
        }
    }

    private fun buildCookieMap(
        uri: String,
        isAudioUrlRequest: Boolean = false,
        overrideCookie: String? = null,
    ): LinkedHashMap<String, String> {
        val isAuthEndpoint = uri.contains("login") || uri.contains("anonimous")
        val rawSelected = when {
            overrideCookie != null -> overrideCookie.trim().ifEmpty { null }
            isAuthEndpoint -> null
            else -> selectNcmCookieForRequest(
                isAudioUrlRequest = isAudioUrlRequest,
                incognitoMode = incognitoMode,
                sharedVipMode = sharedVipMode,
                primaryCookie = cookieString,
                vipCookie = vipCookieString,
            )
        }
        val map = if (rawSelected != null) {
            LinkedHashMap<String, String>(parseCookie(rawSelected))
        } else {
            LinkedHashMap()
        }
        val nuid = NcmCrypto.randomHex(16)
        val now = System.currentTimeMillis().toString()
        map.putIfAbsent("__remember_me", "true")
        map.putIfAbsent("ntes_kaola_ad", "1")
        map.putIfAbsent("_ntes_nnid", "$nuid,$now")
        map.putIfAbsent("_ntes_nuid", nuid)
        map.putIfAbsent("WNMCID", wnmcid)
        map.putIfAbsent("WEVNSM", "1.0.0")
        map.putIfAbsent("osver", "Microsoft-Windows-10-Professional-build-19045-64bit")
        map.putIfAbsent("deviceId", deviceId)
        map.putIfAbsent("os", "pc")
        map.putIfAbsent("channel", "netease")
        map.putIfAbsent("appver", "3.1.17.204416")
        if (!uri.contains("login")) {
            map.putIfAbsent("NMTID", NcmCrypto.randomHex(8))
        }
        if (incognitoMode && overrideCookie == null) {
            map.remove("MUSIC_U")
        }
        if (!map.containsKey("MUSIC_U") && anonymousToken.isNotBlank()) {
            map.putIfAbsent("MUSIC_A", anonymousToken)
        }
        return map
    }

    private fun mergeSetCookies(baseCookie: String, existing: String, setCookies: List<String>): String {
        val map = LinkedHashMap<String, String>()
        map.putAll(parseCookie(baseCookie))
        map.putAll(parseCookie(existing))
        map.putAll(parseResponseCookies(setCookies))
        return serializeCookie(map)
    }

    private fun parseResponseCookies(setCookies: List<String>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (line in setCookies) {
            val pair = line.substringBefore(";").trim()
            val eq = pair.indexOf('=')
            if (eq > 0) {
                val k = pair.substring(0, eq).trim()
                val v = pair.substring(eq + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) map[k] = v
            }
        }
        return map
    }

    private fun parseCookie(raw: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        if (raw.isBlank()) return map
        for (part in raw.split(";")) {
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                val k = trimmed.substring(0, eq).trim()
                val v = trimmed.substring(eq + 1).trim()
                if (k.isNotEmpty()) map[k] = v
            }
        }
        return map
    }

    private fun serializeCookie(map: Map<String, String>): String =
        map.entries.joinToString("; ") { (k, v) -> "$k=$v" }
}
