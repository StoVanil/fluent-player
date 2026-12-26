package io.github.zennmn.fluentplayer.core.source

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.function
import io.github.zennmn.fluentplayer.core.ncm.isPrivateOrLocalHost
import io.github.zennmn.fluentplayer.service.ScriptSourceSandboxService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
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
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class ScriptSourceFormat(val id: String, val label: String) {
    LX_CUSTOM("lx_custom", "LX 自定义音源"),
    MUSICFREE_CJS("musicfree_cjs", "MusicFree CommonJS");

    companion object {
        fun fromId(id: String?): ScriptSourceFormat =
            entries.firstOrNull { it.id == id } ?: LX_CUSTOM
    }
}

data class ScriptSourceRecord(
    val id: String,
    val name: String,
    val format: ScriptSourceFormat,
    val code: String,
    val sha256: String,
    val allowedDomains: List<String>,
    val enabled: Boolean = true,
    val priority: Int = 100,
)

/**
 * Pure JVM security, integrity, and format-detection helpers for plugin scripts.
 */
object ScriptSourceSecurity {
    fun computeSha256(code: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(code.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyScriptIntegrity(record: ScriptSourceRecord): Boolean {
        if (record.sha256.length != 64 || record.code.isBlank()) return false
        return computeSha256(record.code).equals(record.sha256, ignoreCase = true)
    }

    fun detectFormat(code: String): ScriptSourceFormat {
        val lower = code.lowercase()
        return if (lower.contains("module.exports") || lower.contains("getmediasource")) {
            ScriptSourceFormat.MUSICFREE_CJS
        } else {
            ScriptSourceFormat.LX_CUSTOM
        }
    }

    fun extractDeclaredDomains(code: String): List<String> {
        val regex = Regex("""https://([A-Za-z0-9.-]+\.[A-Za-z]{2,})""")
        return regex.findAll(code)
            .map { it.groupValues[1].lowercase() }
            .filterNot { isPrivateOrLocalHost(it) }
            .distinct()
            .take(12)
            .toList()
    }

    /**
     * Strictly enforces HTTPS, blocks loopback/private/LAN hosts, and requires
     * the target domain to match the script's declared & approved [allowedDomains].
     */
    fun validateScriptRequestUrl(
        urlStr: String,
        allowedDomains: Collection<String>,
    ): Result<URL> = runCatching {
        val uri = URI(urlStr.trim())
        val scheme = uri.scheme?.lowercase().orEmpty()
        require(scheme == "https") { "脚本仅允许访问 https:// 接口" }
        val host = uri.host?.lowercase().orEmpty()
        require(host.isNotEmpty()) { "脚本请求缺少域名" }
        require(!isPrivateOrLocalHost(host)) { "已拦截脚本访问内网/本机地址：$host" }
        val normalizedAllow = allowedDomains.map { it.trim().lowercase().removePrefix("*.") }.filter { it.isNotEmpty() }
        require(normalizedAllow.isNotEmpty()) { "该脚本未声明允许访问的域名" }
        val permitted = normalizedAllow.any { allow -> host == allow || host.endsWith(".$allow") }
        require(permitted) { "已拦截未授权脚本域名：$host" }
        URL(urlStr.trim())
    }
}

/**
 * Abstraction for executing script actions so unit tests and the isolated
 * `:script_sandbox` process share one identical contract.
 */
interface ScriptRuntimeRunner {
    suspend fun resolveMusicUrl(
        record: ScriptSourceRecord,
        track: SourceTrack,
        qualityLevel: String,
    ): Result<ResolvedAudioStream>

    suspend fun searchTracks(
        record: ScriptSourceRecord,
        query: String,
        limit: Int,
    ): Result<List<SourceTrack>>

    suspend fun fetchLyrics(
        record: ScriptSourceRecord,
        track: SourceTrack,
    ): Result<SourceLyricsResult?>
}

/**
 * In-engine QuickJS executor supporting both LX Custom Source (`globalThis.lx`)
 * and MusicFree CommonJS (`module.exports`) formats with memory cap, timeout,
 * SHA-256 verification, and whitelisted HTTPS bridge via `HttpURLConnection`.
 */
object QuickJsScriptExecutor : ScriptRuntimeRunner {
    private const val MEMORY_LIMIT_BYTES = 16L * 1024L * 1024L
    private const val EXEC_TIMEOUT_MS = 12_000L
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override suspend fun resolveMusicUrl(
        record: ScriptSourceRecord,
        track: SourceTrack,
        qualityLevel: String,
    ): Result<ResolvedAudioStream> = runInQuickJs(
        record = record,
        action = "resolveMusicUrl",
        payloadJson = buildJsonObject {
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("id", track.remoteId)
            put("durationMs", track.durationMs)
            put("quality", mapQualityToLxType(qualityLevel))
        }.toString(),
    ).mapCatching { raw ->
        val obj = json.parseToJsonElement(raw).jsonObject
        val url = (obj["url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        require(url.startsWith("https://", ignoreCase = true)) { "脚本未返回有效的 HTTPS 音频地址" }
        ResolvedAudioStream(
            url = url,
            sourceId = record.id,
            qualityLabel = (obj["quality"] as? JsonPrimitive)?.contentOrNull ?: qualityLevel,
            durationMs = (obj["durationMs"] as? JsonPrimitive)?.longOrNull ?: 0L,
        )
    }

    override suspend fun searchTracks(
        record: ScriptSourceRecord,
        query: String,
        limit: Int,
    ): Result<List<SourceTrack>> = runInQuickJs(
        record = record,
        action = "searchTracks",
        payloadJson = buildJsonObject {
            put("query", query)
            put("limit", limit)
        }.toString(),
    ).mapCatching { raw ->
        val arr = json.parseToJsonElement(raw).jsonArray
        arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = (o["id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val title = (o["title"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (title.isBlank()) return@mapNotNull null
            SourceTrack(
                sourceId = record.id,
                remoteId = id.ifBlank { UUID.randomUUID().toString() },
                title = title,
                artist = (o["artist"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                album = (o["album"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                artworkUrl = (o["artwork"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                durationMs = (o["durationMs"] as? JsonPrimitive)?.longOrNull ?: 0L,
            )
        }
    }

    override suspend fun fetchLyrics(
        record: ScriptSourceRecord,
        track: SourceTrack,
    ): Result<SourceLyricsResult?> = runInQuickJs(
        record = record,
        action = "fetchLyrics",
        payloadJson = buildJsonObject {
            put("title", track.title)
            put("artist", track.artist)
            put("id", track.remoteId)
        }.toString(),
    ).mapCatching { raw ->
        if (raw.isBlank() || raw == "null") return@mapCatching null
        val o = json.parseToJsonElement(raw).jsonObject
        val lrc = (o["rawLrc"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        if (lrc.isBlank()) null
        else SourceLyricsResult(
            primaryLrc = lrc,
            translationLrc = (o["translation"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            sourceLabel = record.name,
        )
    }

    private suspend fun runInQuickJs(
        record: ScriptSourceRecord,
        action: String,
        payloadJson: String,
    ): Result<String> = withContext(Dispatchers.Default) {
        runCatching {
            require(ScriptSourceSecurity.verifyScriptIntegrity(record)) {
                "脚本完整性校验失败（SHA-256 不匹配），已拒绝执行"
            }
            withTimeout(EXEC_TIMEOUT_MS) {
                val quickJs = QuickJs.create(Dispatchers.Default)
                try {
                    quickJs.memoryLimit = MEMORY_LIMIT_BYTES
                    quickJs.asyncFunction("fluentHttpRequest") { args ->
                        val urlStr = args.getOrNull(0)?.toString().orEmpty()
                        val method = args.getOrNull(1)?.toString()?.uppercase()?.ifBlank { "GET" } ?: "GET"
                        val body = args.getOrNull(2)?.toString()
                        val validated = ScriptSourceSecurity.validateScriptRequestUrl(urlStr, record.allowedDomains)
                            .getOrThrow()
                        executeWhitelistedHttp(validated, method, body)
                    }
                    quickJs.function("fluentBase64Encode") { args ->
                        val text = args.getOrNull(0)?.toString().orEmpty()
                        Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))
                    }
                    quickJs.function("fluentMd5Hex") { args ->
                        val text = args.getOrNull(0)?.toString().orEmpty()
                        MessageDigest.getInstance("MD5")
                            .digest(text.toByteArray(Charsets.UTF_8))
                            .joinToString("") { "%02x".format(it) }
                    }

                    val bootstrap = buildBootstrapScript(record, action, payloadJson)
                    val out = quickJs.evaluate<String>(bootstrap)
                    out
                } finally {
                    quickJs.close()
                }
            }
        }
    }

    private suspend fun executeWhitelistedHttp(
        url: URL,
        method: String,
        body: String?,
    ): String = withContext(Dispatchers.IO) {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = if (method == "POST") "POST" else "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json, text/plain, */*")
            if (requestMethod == "POST" && !body.isNullOrEmpty()) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
        }
        try {
            val status = conn.responseCode
            val stream = if (status in 200..399) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            buildJsonObject {
                put("statusCode", status)
                put("body", text)
            }.toString()
        } finally {
            conn.disconnect()
        }
    }

    private fun mapQualityToLxType(qualityLevel: String): String = when (qualityLevel.lowercase()) {
        "lossless", "hires", "jymaster", "jyeffect", "sky" -> "flac"
        "exhigh" -> "320k"
        else -> "128k"
    }

    private fun buildBootstrapScript(
        record: ScriptSourceRecord,
        action: String,
        payloadJson: String,
    ): String {
        val safePayload = payloadJson.replace("\\", "\\\\").replace("'", "\\'")
        val prelude = """
            var __fluentListeners = {};
            var __fluentInitSources = {};
            var module = { exports: {} };
            var exports = module.exports;
            function require(name) {
                if (name === 'axios') {
                    return {
                        get: async function(url) {
                            const res = JSON.parse(await fluentHttpRequest(url, 'GET', ''));
                            let data = res.body;
                            try { data = JSON.parse(res.body); } catch (_) {}
                            return { status: res.statusCode, data: data };
                        },
                        post: async function(url, body) {
                            const res = JSON.parse(await fluentHttpRequest(url, 'POST', JSON.stringify(body || {})));
                            let data = res.body;
                            try { data = JSON.parse(res.body); } catch (_) {}
                            return { status: res.statusCode, data: data };
                        }
                    };
                }
                if (name === 'crypto-js') {
                    return {
                        MD5: function(s) { return { toString: function() { return fluentMd5Hex(String(s)); } }; }
                    };
                }
                return {};
            }
            globalThis.lx = {
                version: '2.0.0',
                env: 'mobile',
                EVENT_NAMES: { request: 'request', inited: 'inited', updateAlert: 'updateAlert' },
                currentScriptInfo: { name: '${record.name.replace("'", "\\'")}', description: 'FluentLyric Sandbox' },
                on: function(eventName, handler) { __fluentListeners[eventName] = handler; },
                send: function(eventName, data) {
                    if (eventName === 'inited' && data && data.sources) {
                        __fluentInitSources = data.sources;
                    }
                    return Promise.resolve();
                },
                request: function(url, options, callback) {
                    const method = (options && options.method) ? options.method : 'GET';
                    const body = (options && options.body) ? (typeof options.body === 'string' ? options.body : JSON.stringify(options.body)) : '';
                    fluentHttpRequest(url, method, body).then(function(raw) {
                        const parsed = JSON.parse(raw);
                        let respBody = parsed.body;
                        try { respBody = JSON.parse(parsed.body); } catch (_) {}
                        if (callback) callback(null, { statusCode: parsed.statusCode, body: respBody }, respBody);
                    }).catch(function(err) {
                        if (callback) callback(err, null, null);
                    });
                    return function() {};
                },
                utils: {
                    buffer: {
                        from: function(str) { return { toString: function(enc) { return enc === 'base64' ? fluentBase64Encode(String(str)) : String(str); } }; }
                    }
                }
            };
        """.trimIndent()

        val driver = """
            (async function() {
                const payload = JSON.parse('$safePayload');
                if ('$action' === 'resolveMusicUrl') {
                    if (typeof module.exports.getMediaSource === 'function') {
                        const res = await module.exports.getMediaSource({
                            id: payload.id,
                            title: payload.title,
                            artist: payload.artist,
                            album: payload.album,
                            duration: Math.round((payload.durationMs || 0) / 1000)
                        }, payload.quality);
                        return JSON.stringify({ url: (res && res.url) || '', quality: payload.quality, durationMs: 0 });
                    }
                    if (typeof __fluentListeners['request'] === 'function') {
                        const url = await __fluentListeners['request']({
                            source: 'wy',
                            action: 'musicUrl',
                            info: {
                                type: payload.quality,
                                musicInfo: {
                                    songmid: payload.id,
                                    name: payload.title,
                                    singer: payload.artist,
                                    albumName: payload.album,
                                    interval: Math.round((payload.durationMs || 0) / 1000)
                                }
                            }
                        });
                        return JSON.stringify({ url: String(url || ''), quality: payload.quality, durationMs: 0 });
                    }
                    throw new Error('脚本未实现 getMediaSource 或 lx.on(request)');
                }
                if ('$action' === 'searchTracks') {
                    if (typeof module.exports.search === 'function') {
                        const res = await module.exports.search(payload.query, 1, 'music');
                        const list = (res && res.data) ? res.data : [];
                        return JSON.stringify(list.slice(0, payload.limit || 20));
                    }
                    return '[]';
                }
                if ('$action' === 'fetchLyrics') {
                    if (typeof module.exports.getLyric === 'function') {
                        const res = await module.exports.getLyric({ id: payload.id, title: payload.title, artist: payload.artist });
                        return JSON.stringify(res || null);
                    }
                    return 'null';
                }
                return 'null';
            })()
        """.trimIndent()

        return "$prelude\n;\n${record.code}\n;\n$driver"
    }
}

/**
 * IPC client executing plugin scripts inside the isolated `:script_sandbox` process
 * so crashes or memory spikes inside third-party scripts never bring down the player.
 */
class SandboxedScriptRunner(
    private val context: Context,
) : ScriptRuntimeRunner {

    private suspend fun callSandbox(
        record: ScriptSourceRecord,
        action: String,
        track: SourceTrack? = null,
        qualityLevel: String = "exhigh",
        query: String = "",
        limit: Int = 20,
    ): Result<String> = withContext(Dispatchers.Main) {
        runCatching {
            withTimeout(15_000L) {
                suspendCancellableCoroutine<String> { cont ->
                    var unbound = false
                    var serviceConnection: ServiceConnection? = null
                    fun safeUnbind() {
                        if (!unbound) {
                            unbound = true
                            serviceConnection?.let { runCatching { context.unbindService(it) } }
                        }
                    }

                    val replyMessenger = Messenger(
                        object : Handler(Looper.getMainLooper()) {
                            override fun handleMessage(msg: Message) {
                                val ok = msg.data?.getBoolean(ScriptSourceSandboxService.KEY_OK, false) == true
                                val payload = msg.data?.getString(ScriptSourceSandboxService.KEY_RESULT).orEmpty()
                                val err = msg.data?.getString(ScriptSourceSandboxService.KEY_ERROR).orEmpty()
                                safeUnbind()
                                if (cont.isActive) {
                                    if (ok) cont.resume(payload)
                                    else cont.resumeWithException(IllegalStateException(err.ifBlank { "脚本沙箱执行失败" }))
                                }
                            }
                        },
                    )

                    val conn = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                            val remote = Messenger(service)
                            val request = Message.obtain(null, ScriptSourceSandboxService.MSG_EXECUTE).apply {
                                replyTo = replyMessenger
                                data = Bundle().apply {
                                    putString(ScriptSourceSandboxService.KEY_ACTION, action)
                                    putString(ScriptSourceSandboxService.KEY_ID, record.id)
                                    putString(ScriptSourceSandboxService.KEY_NAME, record.name)
                                    putString(ScriptSourceSandboxService.KEY_FORMAT, record.format.id)
                                    putString(ScriptSourceSandboxService.KEY_CODE, record.code)
                                    putString(ScriptSourceSandboxService.KEY_SHA256, record.sha256)
                                    putStringArrayList(ScriptSourceSandboxService.KEY_DOMAINS, ArrayList(record.allowedDomains))
                                    putString(ScriptSourceSandboxService.KEY_QUALITY, qualityLevel)
                                    putString(ScriptSourceSandboxService.KEY_QUERY, query)
                                    putInt(ScriptSourceSandboxService.KEY_LIMIT, limit)
                                    if (track != null) {
                                        putString(ScriptSourceSandboxService.KEY_TRACK_ID, track.remoteId)
                                        putString(ScriptSourceSandboxService.KEY_TRACK_TITLE, track.title)
                                        putString(ScriptSourceSandboxService.KEY_TRACK_ARTIST, track.artist)
                                        putString(ScriptSourceSandboxService.KEY_TRACK_ALBUM, track.album)
                                        putLong(ScriptSourceSandboxService.KEY_TRACK_DURATION_MS, track.durationMs)
                                    }
                                }
                            }
                            runCatching { remote.send(request) }
                                .onFailure { err ->
                                    safeUnbind()
                                    if (cont.isActive) cont.resumeWithException(err)
                                }
                        }

                        override fun onServiceDisconnected(name: ComponentName?) {
                            safeUnbind()
                            if (cont.isActive) {
                                cont.resumeWithException(IllegalStateException("脚本沙箱进程已意外退出"))
                            }
                        }
                    }
                    serviceConnection = conn
                    cont.invokeOnCancellation { safeUnbind() }
                    val bound = context.bindService(
                        Intent(context, ScriptSourceSandboxService::class.java),
                        conn,
                        Context.BIND_AUTO_CREATE,
                    )
                    if (!bound && cont.isActive) {
                        safeUnbind()
                        cont.resumeWithException(IllegalStateException("无法启动脚本沙箱隔离进程"))
                    }
                }
            }
        }
    }

    override suspend fun resolveMusicUrl(
        record: ScriptSourceRecord,
        track: SourceTrack,
        qualityLevel: String,
    ): Result<ResolvedAudioStream> = callSandbox(
        record = record,
        action = "resolveMusicUrl",
        track = track,
        qualityLevel = qualityLevel,
    ).mapCatching { raw ->
        val obj = Json.parseToJsonElement(raw).jsonObject
        ResolvedAudioStream(
            url = (obj["url"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            sourceId = record.id,
            qualityLabel = (obj["quality"] as? JsonPrimitive)?.contentOrNull ?: qualityLevel,
            durationMs = (obj["durationMs"] as? JsonPrimitive)?.longOrNull ?: 0L,
        )
    }

    override suspend fun searchTracks(
        record: ScriptSourceRecord,
        query: String,
        limit: Int,
    ): Result<List<SourceTrack>> = callSandbox(
        record = record,
        action = "searchTracks",
        query = query,
        limit = limit,
    ).mapCatching { raw ->
        Json.parseToJsonElement(raw).jsonArray.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val title = (o["title"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (title.isBlank()) return@mapNotNull null
            SourceTrack(
                sourceId = record.id,
                remoteId = (o["id"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                title = title,
                artist = (o["artist"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                album = (o["album"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                durationMs = (o["durationMs"] as? JsonPrimitive)?.longOrNull ?: 0L,
            )
        }
    }

    override suspend fun fetchLyrics(
        record: ScriptSourceRecord,
        track: SourceTrack,
    ): Result<SourceLyricsResult?> = callSandbox(
        record = record,
        action = "fetchLyrics",
        track = track,
    ).mapCatching { raw ->
        if (raw.isBlank() || raw == "null") return@mapCatching null
        val o = Json.parseToJsonElement(raw).jsonObject
        val lrc = (o["primaryLrc"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        if (lrc.isBlank()) null
        else SourceLyricsResult(
            primaryLrc = lrc,
            translationLrc = (o["translationLrc"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            sourceLabel = record.name,
        )
    }
}

class ScriptMusicSource(
    val record: ScriptSourceRecord,
    private val runner: ScriptRuntimeRunner,
) : MusicSource {
    override val id: String = record.id
    override val displayName: String = record.name
    override val capabilities: Set<SourceCapability> = when (record.format) {
        ScriptSourceFormat.LX_CUSTOM -> setOf(SourceCapability.PLAYBACK_RESOLVE)
        ScriptSourceFormat.MUSICFREE_CJS -> setOf(
            SourceCapability.SEARCH,
            SourceCapability.PLAYBACK_RESOLVE,
            SourceCapability.LYRICS,
        )
    }

    override suspend fun searchTracks(query: String, limit: Int): Result<List<SourceTrack>> =
        runner.searchTracks(record, query, limit)

    override suspend fun resolvePlaybackUrl(
        track: SourceTrack,
        qualityLevel: String,
    ): Result<ResolvedAudioStream> = runner.resolveMusicUrl(record, track, qualityLevel)

    override suspend fun fetchLyrics(track: SourceTrack): Result<SourceLyricsResult?> =
        runner.fetchLyrics(record, track)
}

class ScriptSourceStore(context: Context) {
    private val file = File(context.filesDir, "script_sources.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val lock = Any()

    fun loadAll(): List<ScriptSourceRecord> = synchronized(lock) {
        if (!file.exists()) return emptyList()
        runCatching {
            val arr = json.parseToJsonElement(file.readText(Charsets.UTF_8)).jsonArray
            arr.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val id = o.str("id")
                val code = o.str("code")
                if (id.isBlank() || code.isBlank()) return@mapNotNull null
                val domains = (o["allowedDomains"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    .orEmpty()
                ScriptSourceRecord(
                    id = id,
                    name = o.str("name").ifBlank { "脚本音源" },
                    format = ScriptSourceFormat.fromId(o.str("format")),
                    code = code,
                    sha256 = o.str("sha256").ifBlank { ScriptSourceSecurity.computeSha256(code) },
                    allowedDomains = domains,
                    enabled = (o["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true,
                    priority = (o["priority"] as? JsonPrimitive)?.intOrNull ?: 100,
                )
            }.sortedBy { it.priority }
        }.getOrDefault(emptyList())
    }

    fun saveAll(records: List<ScriptSourceRecord>) = synchronized(lock) {
        runCatching {
            val arr = buildJsonArray {
                records.forEachIndexed { idx, r ->
                    add(
                        buildJsonObject {
                            put("id", r.id)
                            put("name", r.name)
                            put("format", r.format.id)
                            put("code", r.code)
                            put("sha256", r.sha256)
                            put("enabled", r.enabled)
                            put("priority", idx)
                            put(
                                "allowedDomains",
                                buildJsonArray {
                                    r.allowedDomains.forEach { d -> add(JsonPrimitive(d)) }
                                },
                            )
                        },
                    )
                }
            }
            file.writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
}
