package io.github.zennmn.fluentplayer.core.ncm

import android.content.Context
import io.github.zennmn.fluentplayer.core.CrashLogStore
import io.github.zennmn.fluentplayer.core.runCatchingCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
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
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private val IP_V4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

fun isPrivateOrLocalHost(rawHost: String): Boolean {
    val host = rawHost.trim().trimStart('[').trimEnd(']').lowercase()
    if (host.isEmpty()) return true
    if (host == "localhost" || host == "0.0.0.0" || host == "::1" || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".internal")) {
        return true
    }
    if (host.startsWith("fc") || host.startsWith("fd") || host.startsWith("fe80:") || host.startsWith("fe90:") || host.startsWith("fea0:") || host.startsWith("feb0:")) {
        if (host.contains(':')) return true
    }
    val ipv4Match = IP_V4_REGEX.matchEntire(host)
    if (ipv4Match != null) {
        val o1 = ipv4Match.groupValues[1].toIntOrNull() ?: return true
        val o2 = ipv4Match.groupValues[2].toIntOrNull() ?: return true
        if (o1 == 127 || o1 == 10 || o1 == 0) return true
        if (o1 == 172 && o2 in 16..31) return true
        if (o1 == 192 && o2 == 168) return true
        if (o1 == 169 && o2 == 254) return true
    }
    return false
}

/**
 * Validates user-configured external `ncm-server` base URL:
 * - Requires HTTPS scheme (rejects cleartext HTTP and malformed URLs).
 * - Rejects embedded userInfo (`user:pass@host`) and control characters.
 * - Rejects loopback/private/LAN hosts unless [trustLan] is explicitly enabled.
 * - Optionally enforces an explicit [allowedHosts] whitelist.
 */
fun validateExternalServerUrl(
    rawUrl: String,
    trustLan: Boolean,
    allowedHosts: Set<String> = emptySet(),
): Result<String> = runCatching {
    val cleaned = rawUrl.trim().trimEnd('/')
    require(cleaned.isNotEmpty()) { "请输入自建服务器地址" }
    require(cleaned.none { it.isISOControl() || it.isWhitespace() }) { "服务器地址包含非法字符" }
    val uri = URI(cleaned)
    val scheme = uri.scheme?.lowercase().orEmpty()
    require(scheme == "https") { "自建服务器必须使用 https:// 地址" }
    require(uri.rawUserInfo.isNullOrEmpty()) { "服务器地址不得包含用户名或密码" }
    val host = uri.host?.lowercase().orEmpty()
    require(host.isNotEmpty()) { "服务器地址缺少有效域名或 IP" }
    if (!trustLan && isPrivateOrLocalHost(host)) {
        throw IllegalArgumentException("已阻止局域网/本机地址，如确需连接请在设置中开启「信任局域网自建服务器」")
    }
    if (allowedHosts.isNotEmpty()) {
        val normalizedAllow = allowedHosts.map { it.trim().lowercase() }.toSet()
        require(host in normalizedAllow) { "服务器域名 $host 不在允许列表内" }
    }
    cleaned
}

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
/**
 * Consistent Android mobile fingerprint for NetEase EAPI/WEAPI requests so device
 * headers never contradict each other (`os=pc` + `1920x1080` + uppercase PC hex removed).
 *
 * WatchMan / `netease/mobsec` evaluation note:
 * Embedding closed-source WatchMan native SDKs is out of scope for an AGPL-3.0 player.
 * [riskTokenProvider] reserves a clean hook for future user-supplied signing tokens.
 */
data class NcmDeviceFingerprint(
    val os: String = "android",
    val osVer: String = "14",
    val appVer: String = "9.1.75",
    val versionCode: String = "9001075",
    val mobileName: String = "Android",
    val resolution: String = "1080x2400",
    val channel: String = "netease",
    val deviceId: String = "",
) {
    val userAgent: String
        get() = "NeteaseMusic/$appVer.$versionCode (Linux; Android $osVer; $mobileName)"

    val cookieSuffix: String
        get() = "os=$os; appver=$appVer"
}

class NcmClient(context: Context) {
    private val prefs = context.getSharedPreferences("fluent_ncm_prefs", Context.MODE_PRIVATE)
    private val secureCookies = SecureCookieStore(context, prefs)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val displayMetrics = context.resources.displayMetrics
    private val fingerprint: NcmDeviceFingerprint by lazy {
        val rawId = deviceId.lowercase()
        val resW = minOf(displayMetrics.widthPixels, displayMetrics.heightPixels).coerceAtLeast(720)
        val resH = maxOf(displayMetrics.widthPixels, displayMetrics.heightPixels).coerceAtLeast(1280)
        NcmDeviceFingerprint(
            os = "android",
            osVer = android.os.Build.VERSION.RELEASE.orEmpty().ifBlank { "14" },
            appVer = "9.1.75",
            versionCode = "9001075",
            mobileName = android.os.Build.MODEL.orEmpty().ifBlank { "Android" },
            resolution = "${resW}x${resH}",
            channel = "netease",
            deviceId = rawId,
        )
    }

    /** Optional hook for external WatchMan / mobsec anti-risk signing tokens. */
    @Volatile
    var riskTokenProvider: (() -> String?)? = null

    data class SessionSnapshot(
        val cookie: String,
        val vipCookie: String,
        val anonymousToken: String,
        val sharedVipMode: Boolean,
        val useExternalServer: Boolean,
        val serverBaseUrl: String,
        val trustLanServer: Boolean,
    )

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

        fun normalizeAudioUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.startsWith("http://", ignoreCase = true)) {
                val host = runCatching { URI(trimmed).host?.lowercase().orEmpty() }.getOrDefault("")
                if (host.endsWith("music.126.net") || host.endsWith("music.163.com")) {
                    return "https://" + trimmed.substring(7)
                }
            }
            return trimmed
        }
    }

    private enum class CryptoMode { WEAPI, EAPI }

    @Volatile
    var useExternalServer: Boolean = prefs.getBoolean("use_external_server", false)
        private set

    @Volatile
    var serverBaseUrl: String = prefs.getString("server_base_url", "").orEmpty()
        private set

    @Volatile
    var trustLanServer: Boolean = prefs.getBoolean("ncm_trust_lan_server", false)
        private set

    private val deviceId: String = (prefs.getString("device_id", null)?.lowercase() ?: NcmCrypto.generateDeviceId()).also {
        if (prefs.getString("device_id", null) != it) {
            prefs.edit().putString("device_id", it).apply()
        }
    }
    private val wnmcid: String = prefs.getString("wnmcid", null) ?: NcmCrypto.generateWnmcid().also {
        prefs.edit().putString("wnmcid", it).apply()
    }

    @Volatile
    private var cookieString: String = secureCookies.getSecret(
        SecureCookieStore.ENC_COOKIE_KEY,
        SecureCookieStore.LEGACY_COOKIE_KEY,
    )

    @Volatile
    private var vipCookieString: String = secureCookies.getSecret(
        SecureCookieStore.ENC_VIP_COOKIE_KEY,
        SecureCookieStore.LEGACY_VIP_COOKIE_KEY,
    )

    @Volatile
    var sharedVipMode: Boolean = prefs.getBoolean("shared_vip_mode", false)
        private set

    @Volatile
    private var anonymousToken: String = secureCookies.getSecret(
        SecureCookieStore.ENC_ANON_TOKEN_KEY,
        SecureCookieStore.LEGACY_ANON_TOKEN_KEY,
    )

    /** When true, personal MUSIC_U cookie is stripped from requests without clearing saved login. */
    @Volatile
    var incognitoMode: Boolean = false

    fun hasLoginCookie(): Boolean = parseCookie(cookieString).containsKey("MUSIC_U")

    fun hasVipCookie(): Boolean = parseCookie(vipCookieString).containsKey("MUSIC_U")

    fun setSharedVipMode(enabled: Boolean) {
        sharedVipMode = enabled
        prefs.edit().putBoolean("shared_vip_mode", enabled).apply()
    }

    fun updateServerConfig(
        useExternal: Boolean,
        baseUrl: String,
        trustLan: Boolean = trustLanServer,
    ): Result<Unit> {
        val cleanUrl = if (useExternal && baseUrl.trim().isNotEmpty()) {
            val validated = validateExternalServerUrl(baseUrl, trustLan = trustLan)
            if (validated.isFailure) return Result.failure(validated.exceptionOrNull()!!)
            validated.getOrThrow()
        } else {
            baseUrl.trim().trimEnd('/')
        }
        trustLanServer = trustLan
        useExternalServer = useExternal && cleanUrl.isNotEmpty()
        serverBaseUrl = cleanUrl
        prefs.edit()
            .putBoolean("use_external_server", useExternalServer)
            .putString("server_base_url", serverBaseUrl)
            .putBoolean("ncm_trust_lan_server", trustLanServer)
            .apply()
        return Result.success(Unit)
    }

    fun setRawCookie(raw: String) {
        cookieString = normalizeRawCookie(raw)
        secureCookies.setSecret(
            SecureCookieStore.ENC_COOKIE_KEY,
            SecureCookieStore.LEGACY_COOKIE_KEY,
            cookieString,
        )
    }

    fun setVipRawCookie(raw: String) {
        vipCookieString = normalizeRawCookie(raw)
        secureCookies.setSecret(
            SecureCookieStore.ENC_VIP_COOKIE_KEY,
            SecureCookieStore.LEGACY_VIP_COOKIE_KEY,
            vipCookieString,
        )
    }

    fun exportSessionSnapshot(): SessionSnapshot = SessionSnapshot(
        cookie = cookieString,
        vipCookie = vipCookieString,
        anonymousToken = anonymousToken,
        sharedVipMode = sharedVipMode,
        useExternalServer = useExternalServer,
        serverBaseUrl = serverBaseUrl,
        trustLanServer = trustLanServer,
    )

    fun importSessionSnapshot(snapshot: SessionSnapshot) {
        cookieString = snapshot.cookie
        vipCookieString = snapshot.vipCookie
        anonymousToken = snapshot.anonymousToken
        secureCookies.setSecret(SecureCookieStore.ENC_COOKIE_KEY, SecureCookieStore.LEGACY_COOKIE_KEY, cookieString)
        secureCookies.setSecret(SecureCookieStore.ENC_VIP_COOKIE_KEY, SecureCookieStore.LEGACY_VIP_COOKIE_KEY, vipCookieString)
        secureCookies.setSecret(SecureCookieStore.ENC_ANON_TOKEN_KEY, SecureCookieStore.LEGACY_ANON_TOKEN_KEY, anonymousToken)
        setSharedVipMode(snapshot.sharedVipMode)
        updateServerConfig(snapshot.useExternalServer, snapshot.serverBaseUrl, snapshot.trustLanServer)
    }

    private fun normalizeRawCookie(raw: String): String {
        val cleaned = raw.trim()
        val parsed = parseCookie(cleaned)
        return if (parsed.isEmpty() && !cleaned.contains("=") && cleaned.length > 20) {
            "MUSIC_U=$cleaned; ${fingerprint.cookieSuffix}"
        } else {
            serializeCookie(parsed)
        }
    }

    fun clearSession() {
        cookieString = ""
        secureCookies.setSecret(SecureCookieStore.ENC_COOKIE_KEY, SecureCookieStore.LEGACY_COOKIE_KEY, "")
    }

    fun clearVipSession() {
        vipCookieString = ""
        secureCookies.setSecret(SecureCookieStore.ENC_VIP_COOKIE_KEY, SecureCookieStore.LEGACY_VIP_COOKIE_KEY, "")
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
                secureCookies.setSecret(
                    SecureCookieStore.ENC_ANON_TOKEN_KEY,
                    SecureCookieStore.LEGACY_ANON_TOKEN_KEY,
                    musicA,
                )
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
                    secureCookies.setSecret(
                        SecureCookieStore.ENC_VIP_COOKIE_KEY,
                        SecureCookieStore.LEGACY_VIP_COOKIE_KEY,
                        vipCookieString,
                    )
                } else {
                    cookieString = mergedCookie
                    secureCookies.setSecret(
                        SecureCookieStore.ENC_COOKIE_KEY,
                        SecureCookieStore.LEGACY_COOKIE_KEY,
                        cookieString,
                    )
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

    /**
     * Ported from MeiloX mobile login flow: sends SMS verification code via NetEase API.
     */
    suspend fun sendMobileSmsCode(phone: String, countryCode: String = "86"): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatchingCancellable {
                val cleanPhone = phone.trim().filter(Char::isDigit)
                val cleanCt = countryCode.trim().filter(Char::isDigit).ifBlank { "86" }
                require(cleanPhone.length >= 6) { "请输入有效的手机号" }
                val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                    serverGet(
                        "/captcha/sent",
                        mapOf(
                            "phone" to cleanPhone,
                            "ctcode" to cleanCt,
                            "timestamp" to System.currentTimeMillis().toString(),
                        ),
                    )
                } else {
                    directPost(
                        uri = "/api/sms/captcha/sent",
                        data = buildJsonObject {
                            put("cellphone", cleanPhone)
                            put("ctcode", cleanCt)
                        },
                        mode = CryptoMode.WEAPI,
                    )
                }
                val code = res.body["code"]?.jsonPrimitive?.intOrNull ?: 0
                if (code != 200) {
                    val msg = res.body["message"]?.jsonPrimitive?.contentOrNull
                        ?: res.body["msg"]?.jsonPrimitive?.contentOrNull
                        ?: "发送验证码失败（状态码 $code）"
                    throw IllegalStateException(msg)
                }
            }
        }

    /**
     * Ported from MeiloX mobile SMS login flow: verifies SMS code and stores account cookies.
     */
    suspend fun loginWithMobileSms(
        phone: String,
        countryCode: String = "86",
        captcha: String,
        saveToVip: Boolean = false,
    ): Result<NcmAccount> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val cleanPhone = phone.trim().filter(Char::isDigit)
            val cleanCt = countryCode.trim().filter(Char::isDigit).ifBlank { "86" }
            val cleanCode = captcha.trim().filter(Char::isDigit)
            require(cleanPhone.length >= 6) { "请输入有效的手机号" }
            require(cleanCode.length >= 4) { "请输入完整的短信验证码" }

            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet(
                    "/login/cellphone",
                    mapOf(
                        "phone" to cleanPhone,
                        "countrycode" to cleanCt,
                        "captcha" to cleanCode,
                        "timestamp" to System.currentTimeMillis().toString(),
                    ),
                )
            } else {
                directPost(
                    uri = "/api/login/cellphone",
                    data = buildJsonObject {
                        put("phone", cleanPhone)
                        put("countrycode", cleanCt)
                        put("captcha", cleanCode)
                        put("rememberLogin", "true")
                    },
                    mode = CryptoMode.WEAPI,
                )
            }
            finalizeMobileLoginResponse(res, saveToVip)
        }
    }

    /**
     * Ported from MeiloX mobile password login flow: hashes password with MD5 before submission.
     */
    suspend fun loginWithMobilePassword(
        phone: String,
        countryCode: String = "86",
        password: String,
        saveToVip: Boolean = false,
    ): Result<NcmAccount> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val cleanPhone = phone.trim().filter(Char::isDigit)
            val cleanCt = countryCode.trim().filter(Char::isDigit).ifBlank { "86" }
            require(cleanPhone.length >= 6) { "请输入有效的手机号" }
            require(password.isNotEmpty()) { "请输入登录密码" }
            val md5Password = NcmCrypto.md5HexLower(password.toByteArray(StandardCharsets.UTF_8))

            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet(
                    "/login/cellphone",
                    mapOf(
                        "phone" to cleanPhone,
                        "countrycode" to cleanCt,
                        "md5_password" to md5Password,
                        "timestamp" to System.currentTimeMillis().toString(),
                    ),
                )
            } else {
                directPost(
                    uri = "/api/login/cellphone",
                    data = buildJsonObject {
                        put("phone", cleanPhone)
                        put("countrycode", cleanCt)
                        put("password", md5Password)
                        put("rememberLogin", "true")
                    },
                    mode = CryptoMode.WEAPI,
                )
            }
            finalizeMobileLoginResponse(res, saveToVip)
        }
    }

    private suspend fun finalizeMobileLoginResponse(res: RawResponse, saveToVip: Boolean): NcmAccount {
        val code = res.body["code"]?.jsonPrimitive?.intOrNull ?: 0
        if (code != 200) {
            val msg = res.body["message"]?.jsonPrimitive?.contentOrNull
                ?: res.body["msg"]?.jsonPrimitive?.contentOrNull
                ?: when (code) {
                    502 -> "账号或密码错误"
                    503 -> "验证码错误"
                    400 -> "请求参数错误或账号格式不正确"
                    else -> "登录失败（状态码 $code），若触发风控请改用二维码登录"
                }
            throw IllegalStateException(msg)
        }
        val bodyCookie = res.body["cookie"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val baseCookie = if (saveToVip) vipCookieString else cookieString
        val mergedCookie = mergeSetCookies(baseCookie, bodyCookie, res.setCookies)
        if (mergedCookie.isBlank() || !parseCookie(mergedCookie).containsKey("MUSIC_U")) {
            throw IllegalStateException("登录响应未返回有效凭证，若触发网易云安全校验请改用二维码登录")
        }
        if (saveToVip) {
            vipCookieString = mergedCookie
            secureCookies.setSecret(
                SecureCookieStore.ENC_VIP_COOKIE_KEY,
                SecureCookieStore.LEGACY_VIP_COOKIE_KEY,
                vipCookieString,
            )
        } else {
            cookieString = mergedCookie
            secureCookies.setSecret(
                SecureCookieStore.ENC_COOKIE_KEY,
                SecureCookieStore.LEGACY_COOKIE_KEY,
                cookieString,
            )
        }
        val account = getLoginStatusForCookie(overrideCookie = mergedCookie)
            ?: res.body["profile"]?.jsonObject?.let { profile ->
                val uid = profile["userId"]?.jsonPrimitive?.longOrNull ?: return@let null
                NcmAccount(
                    uid = uid,
                    nickname = profile["nickname"]?.jsonPrimitive?.contentOrNull ?: "网易云用户",
                    avatarUrl = normalizeImageUrl(profile["avatarUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(), 160),
                    vipType = profile["vipType"]?.jsonPrimitive?.intOrNull ?: 0,
                )
            }
            ?: throw IllegalStateException("已获取凭证但读取用户信息失败")
        return account
    }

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
        CrashLogStore.recordError("NcmApi", "getSongUrl failed songId=$songId quality=${quality.level}: $lastReason")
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
                creatorUid = obj["creator"]?.jsonObject?.get("userId")?.jsonPrimitive?.longOrNull ?: 0L,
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
        val chunkBackoffs = longArrayOf(0L, 500L, 1_200L)
        for ((chunkIdx, chunk) in chunks.withIndex()) {
            val cJson = buildJsonArray {
                chunk.forEach { tid ->
                    add(buildJsonObject { put("id", tid) })
                }
            }.toString()
            var songsArr: JsonArray? = null
            var lastChunkError: Throwable? = null
            for (waitMs in chunkBackoffs) {
                if (waitMs > 0L) delay(waitMs)
                val attempt = runCatchingCancellable {
                    directPost(
                        uri = "/api/v3/song/detail",
                        data = buildJsonObject { put("c", cJson) },
                        mode = CryptoMode.EAPI,
                    )
                }
                if (attempt.isSuccess) {
                    val arr = attempt.getOrNull()?.body?.get("songs")?.jsonArray
                    if (arr != null && arr.isNotEmpty()) {
                        songsArr = arr
                        break
                    }
                } else {
                    lastChunkError = attempt.exceptionOrNull()
                }
            }
            if (songsArr == null) {
                CrashLogStore.recordError(
                    "NcmPlaylist",
                    "Failed loading chunk $chunkIdx/${chunks.size} (size=${chunk.size}) for playlistId=$playlistId",
                    lastChunkError,
                )
                continue
            }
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
        val artistId = artistsArr?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.longOrNull ?: 0L
        val albumObj = obj["al"]?.jsonObject ?: obj["album"]?.jsonObject
        val albumId = albumObj?.get("id")?.jsonPrimitive?.longOrNull ?: 0L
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
            artistId = artistId,
            albumId = albumId,
        )
    }

    suspend fun searchAlbums(keywords: String, limit: Int = 30): Result<List<NcmAlbum>> = withContext(Dispatchers.IO) {
        if (keywords.isBlank()) return@withContext Result.success(emptyList())
        ensureAnonymousIfNeeded()
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/cloudsearch", mapOf("keywords" to keywords, "type" to "10", "limit" to limit.toString()))
            } else {
                directPost(
                    uri = "/api/cloudsearch/pc",
                    data = buildJsonObject {
                        put("s", keywords)
                        put("type", 10)
                        put("limit", limit)
                        put("offset", 0)
                        put("total", true)
                    },
                    mode = CryptoMode.WEAPI,
                )
            }
            NcmExtendedParsers.parseAlbumSearch(res.body)
        }
    }

    suspend fun searchArtists(keywords: String, limit: Int = 30): Result<List<NcmArtist>> = withContext(Dispatchers.IO) {
        if (keywords.isBlank()) return@withContext Result.success(emptyList())
        ensureAnonymousIfNeeded()
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/cloudsearch", mapOf("keywords" to keywords, "type" to "100", "limit" to limit.toString()))
            } else {
                directPost(
                    uri = "/api/cloudsearch/pc",
                    data = buildJsonObject {
                        put("s", keywords)
                        put("type", 100)
                        put("limit", limit)
                        put("offset", 0)
                        put("total", true)
                    },
                    mode = CryptoMode.WEAPI,
                )
            }
            NcmExtendedParsers.parseArtistSearch(res.body)
        }
    }

    suspend fun searchPlaylists(keywords: String, limit: Int = 30): Result<List<NcmPlaylist>> = withContext(Dispatchers.IO) {
        if (keywords.isBlank()) return@withContext Result.success(emptyList())
        ensureAnonymousIfNeeded()
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/cloudsearch", mapOf("keywords" to keywords, "type" to "1000", "limit" to limit.toString()))
            } else {
                directPost(
                    uri = "/api/cloudsearch/pc",
                    data = buildJsonObject {
                        put("s", keywords)
                        put("type", 1000)
                        put("limit", limit)
                        put("offset", 0)
                        put("total", true)
                    },
                    mode = CryptoMode.WEAPI,
                )
            }
            NcmExtendedParsers.parsePlaylistSearch(res.body)
        }
    }

    suspend fun getArtistDetail(artistId: Long): Result<NcmArtistDetail> = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        runCatchingCancellable {
            val artistRes = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/artists", mapOf("id" to artistId.toString()))
            } else {
                directPost("/api/v1/artist/$artistId", buildJsonObject {}, CryptoMode.WEAPI)
            }
            val albumsRes = runCatchingCancellable {
                if (useExternalServer && serverBaseUrl.isNotBlank()) {
                    serverGet("/artist/album", mapOf("id" to artistId.toString(), "limit" to "30"))
                } else {
                    directPost(
                        "/api/artist/albums/$artistId",
                        buildJsonObject {
                            put("limit", 30)
                            put("offset", 0)
                            put("total", true)
                        },
                        CryptoMode.WEAPI,
                    )
                }
            }.getOrNull()
            val detail = NcmExtendedParsers.parseArtistDetail(artistId, artistRes.body, albumsRes?.body)
            val hotSongs = artistRes.body["hotSongs"]?.jsonArray?.let { parseSongsArray(it) }.orEmpty()
            val followed = artistRes.body["artist"]?.jsonObject?.get("followed")?.jsonPrimitive?.booleanOrNull ?: false
            detail.copy(hotSongs = hotSongs, isFollowed = followed)
        }
    }

    suspend fun getAlbumDetail(albumId: Long): Result<NcmAlbumDetail> = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/album", mapOf("id" to albumId.toString()))
            } else {
                directPost("/api/v1/album/$albumId", buildJsonObject {}, CryptoMode.WEAPI)
            }
            val album = NcmExtendedParsers.parseAlbumObject(res.body["album"]?.jsonObject, albumId)
            val songs = res.body["songs"]?.jsonArray?.let { parseSongsArray(it) }.orEmpty()
                .map { s -> if (s.artworkUrl.isBlank() && album.coverUrl.isNotBlank()) s.copy(artworkUrl = album.coverUrl) else s }
            val subscribed = res.body["album"]?.jsonObject?.get("isSub")?.jsonPrimitive?.booleanOrNull ?: false
            val moreAlbums = if (album.artistId > 0L) {
                runCatchingCancellable {
                    val albRes = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                        serverGet("/artist/album", mapOf("id" to album.artistId.toString(), "limit" to "15"))
                    } else {
                        directPost(
                            "/api/artist/albums/${album.artistId}",
                            buildJsonObject {
                                put("limit", 15)
                                put("offset", 0)
                                put("total", true)
                            },
                            CryptoMode.WEAPI,
                        )
                    }
                    (albRes.body["hotAlbums"] as? JsonArray)?.mapNotNull { el ->
                        val o = el as? JsonObject ?: return@mapNotNull null
                        val id = o["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                        if (id == albumId) null else NcmExtendedParsers.parseAlbumObject(o, id)
                    }.orEmpty()
                }.getOrDefault(emptyList())
            } else emptyList()
            NcmAlbumDetail(album = album, songs = songs, isSubscribed = subscribed, artistAlbums = moreAlbums)
        }
    }

    suspend fun getUserDetail(uid: Long): Result<NcmUserDetail> = withContext(Dispatchers.IO) {
        if (uid <= 0L) return@withContext Result.failure(IllegalArgumentException("无效的用户 ID"))
        ensureAnonymousIfNeeded()
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/user/detail", mapOf("uid" to uid.toString()))
            } else {
                directPost("/api/v1/user/detail/$uid", buildJsonObject {}, CryptoMode.WEAPI)
            }
            val profile = res.body["profile"] as? JsonObject
            val playlists = runCatchingCancellable { getUserPlaylists(uid) }.getOrDefault(emptyList())
            val recordSongs = runCatchingCancellable {
                getUserPlayRecord(uid, type = 1).getOrDefault(emptyList()).map { it.song }
            }.getOrDefault(emptyList())
            val fallbackSongs = if (recordSongs.isEmpty()) {
                playlists.firstOrNull()?.let { pl ->
                    runCatchingCancellable { getPlaylistTracks(pl.id, limit = 30) }.getOrDefault(emptyList())
                }.orEmpty()
            } else recordSongs
            NcmUserDetail(
                uid = uid,
                nickname = profile?.get("nickname")?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "用户 #$uid" },
                avatarUrl = normalizeImageUrl(profile?.get("avatarUrl")?.jsonPrimitive?.contentOrNull.orEmpty(), 512),
                backgroundUrl = normalizeImageUrl(profile?.get("backgroundUrl")?.jsonPrimitive?.contentOrNull.orEmpty(), 960),
                signature = profile?.get("signature")?.jsonPrimitive?.contentOrNull.orEmpty(),
                level = res.body["level"]?.jsonPrimitive?.intOrNull ?: 0,
                listenSongs = res.body["listenSongs"]?.jsonPrimitive?.intOrNull ?: 0,
                followeds = profile?.get("followeds")?.jsonPrimitive?.intOrNull ?: 0,
                follows = profile?.get("follows")?.jsonPrimitive?.intOrNull ?: 0,
                isFollowed = profile?.get("followed")?.jsonPrimitive?.booleanOrNull ?: false,
                playlists = playlists,
                topSongs = fallbackSongs,
            )
        }
    }

    suspend fun subscribeArtist(artistId: Long, subscribe: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        if (incognitoMode || !hasLoginCookie()) return@withContext Result.success(subscribe)
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet(
                    "/artist/sub",
                    mapOf("id" to artistId.toString(), "t" to if (subscribe) "1" else "0"),
                    isAudioUrlRequest = false,
                )
            } else {
                val action = if (subscribe) "sub" else "unsub"
                directPost(
                    uri = "/api/artist/$action",
                    data = buildJsonObject {
                        put("artistId", artistId)
                        put("artistIds", "[$artistId]")
                    },
                    mode = CryptoMode.WEAPI,
                    isAudioUrlRequest = false,
                )
            }
            val code = res.body["code"]?.jsonPrimitive?.intOrNull ?: 200
            if (code in 200..299) subscribe else error("操作失败 (code=$code)")
        }
    }

    suspend fun subscribeAlbum(albumId: Long, subscribe: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        if (incognitoMode || !hasLoginCookie()) return@withContext Result.success(subscribe)
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet(
                    "/album/sub",
                    mapOf("id" to albumId.toString(), "t" to if (subscribe) "1" else "0"),
                    isAudioUrlRequest = false,
                )
            } else {
                val action = if (subscribe) "sub" else "unsub"
                directPost(
                    uri = "/api/album/$action",
                    data = buildJsonObject { put("id", albumId) },
                    mode = CryptoMode.WEAPI,
                    isAudioUrlRequest = false,
                )
            }
            val code = res.body["code"]?.jsonPrimitive?.intOrNull ?: 200
            if (code in 200..299) subscribe else error("操作失败 (code=$code)")
        }
    }

    suspend fun followUser(uid: Long, follow: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        if (incognitoMode || !hasLoginCookie()) return@withContext Result.success(follow)
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet(
                    "/follow",
                    mapOf("id" to uid.toString(), "t" to if (follow) "1" else "0"),
                    isAudioUrlRequest = false,
                )
            } else {
                val action = if (follow) "follow" else "delfollow"
                directPost(
                    uri = "/api/user/$action/$uid",
                    data = buildJsonObject {},
                    mode = CryptoMode.WEAPI,
                    isAudioUrlRequest = false,
                )
            }
            val code = res.body["code"]?.jsonPrimitive?.intOrNull ?: 200
            if (code in 200..299) follow else error("操作失败 (code=$code)")
        }
    }

    suspend fun getSongComments(songId: Long, limit: Int = 25, offset: Int = 0): Result<NcmCommentsPage> =
        withContext(Dispatchers.IO) {
            ensureAnonymousIfNeeded()
            runCatchingCancellable {
                val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                    serverGet(
                        "/comment/music",
                        mapOf("id" to songId.toString(), "limit" to limit.toString(), "offset" to offset.toString()),
                    )
                } else {
                    directPost(
                        uri = "/api/v1/resource/comments/R_SO_4_$songId",
                        data = buildJsonObject {
                            put("rid", "R_SO_4_$songId")
                            put("limit", limit)
                            put("offset", offset)
                            put("beforeTime", 0)
                        },
                        mode = CryptoMode.WEAPI,
                    )
                }
                NcmExtendedParsers.parseCommentsPage(res.body)
            }
        }

    suspend fun getSongWiki(song: NcmSong): Result<NcmSongWiki> = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        runCatchingCancellable {
            val res = runCatchingCancellable {
                if (useExternalServer && serverBaseUrl.isNotBlank()) {
                    serverGet("/song/wiki/summary", mapOf("id" to song.id.toString()))
                } else {
                    directPost(
                        uri = "/api/song/wiki/summary",
                        data = buildJsonObject { put("songId", song.id) },
                        mode = CryptoMode.EAPI,
                    )
                }
            }.getOrNull()
            NcmExtendedParsers.parseSongWiki(song, res?.body)
        }
    }

    suspend fun getPersonalFm(): Result<List<NcmSong>> = withContext(Dispatchers.IO) {
        ensureAnonymousIfNeeded()
        runCatchingCancellable {
            val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/personal_fm", mapOf("timestamp" to System.currentTimeMillis().toString()))
            } else {
                directPost(
                    uri = "/api/v1/radio/get",
                    data = buildJsonObject {},
                    mode = CryptoMode.WEAPI,
                )
            }
            val arr = res.body["data"]?.jsonArray ?: return@runCatchingCancellable emptyList()
            parseSongsArray(arr)
        }
    }

    suspend fun trashFmSong(songId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            if (useExternalServer && serverBaseUrl.isNotBlank()) {
                serverGet("/fm_trash", mapOf("id" to songId.toString()))
            } else {
                directPost(
                    uri = "/api/radio/trash/add",
                    data = buildJsonObject {
                        put("songId", songId)
                        put("time", 25)
                        put("alg", "RT")
                    },
                    mode = CryptoMode.WEAPI,
                )
            }
            Unit
        }
    }

    suspend fun getUserPlayRecord(uid: Long, type: Int = 1): Result<List<NcmUserPlayRecordItem>> =
        withContext(Dispatchers.IO) {
            if (uid <= 0L) return@withContext Result.success(emptyList())
            runCatchingCancellable {
                val res = if (useExternalServer && serverBaseUrl.isNotBlank()) {
                    serverGet("/user/record", mapOf("uid" to uid.toString(), "type" to type.toString()))
                } else {
                    directPost(
                        uri = "/api/v1/play/record",
                        data = buildJsonObject {
                            put("uid", uid)
                            put("type", type)
                        },
                        mode = CryptoMode.WEAPI,
                    )
                }
                val listKey = if (type == 1) "weekData" else "allData"
                val arr = res.body[listKey]?.jsonArray ?: return@runCatchingCancellable emptyList()
                arr.mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    val songObj = o["song"]?.jsonObject ?: return@mapNotNull null
                    val song = parseSongsArray(JsonArray(listOf(songObj))).firstOrNull() ?: return@mapNotNull null
                    NcmUserPlayRecordItem(
                        song = song,
                        playCount = o["playCount"]?.jsonPrimitive?.intOrNull ?: 0,
                        score = o["score"]?.jsonPrimitive?.intOrNull ?: 0,
                    )
                }
            }
        }

    private data class RawResponse(val body: JsonObject, val setCookies: List<String>)

    private fun serverGet(
        path: String,
        params: Map<String, String>,
        isAudioUrlRequest: Boolean = false,
        overrideCookie: String? = null,
    ): RawResponse {
        val validatedBase = validateExternalServerUrl(serverBaseUrl, trustLan = trustLanServer)
            .getOrElse { throw IllegalStateException(it.message ?: "自建服务器地址未通过安全校验", it) }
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
        val requestCookie = when {
            selectedCookie != null -> selectedCookie
            incognitoMode && anonymousToken.isNotBlank() -> "MUSIC_A=$anonymousToken; ${fingerprint.cookieSuffix}"
            else -> null
        }
        val query = merged.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val urlStr = if (query.isNotEmpty()) "$validatedBase$path?$query" else "$validatedBase$path"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            if (!requestCookie.isNullOrBlank()) {
                setRequestProperty("Cookie", requestCookie)
            }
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
                put("deviceId", fingerprint.deviceId)
                put("os", fingerprint.os)
                put("appver", fingerprint.appVer)
                put("versioncode", fingerprint.versionCode)
                put("mobilename", fingerprint.mobileName)
                put("buildver", cookieMap["buildver"] ?: nowSec)
                put("resolution", fingerprint.resolution)
                put("__csrf", csrf)
                put("channel", fingerprint.channel)
                put("requestId", reqId)
                riskTokenProvider?.invoke()?.takeIf { it.isNotBlank() }?.let { put("verifyId", it) }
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
            ua = fingerprint.userAgent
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
        map.putIfAbsent("osver", fingerprint.osVer)
        map.putIfAbsent("deviceId", fingerprint.deviceId)
        map.putIfAbsent("os", fingerprint.os)
        map.putIfAbsent("channel", fingerprint.channel)
        map.putIfAbsent("appver", fingerprint.appVer)
        map.putIfAbsent("versioncode", fingerprint.versionCode)
        map.putIfAbsent("mobilename", fingerprint.mobileName)
        map.putIfAbsent("resolution", fingerprint.resolution)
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

/**
 * Pure JSON parsers for extended NetEase Cloud Music endpoints (unit-testable offline).
 */
object NcmExtendedParsers {

    fun parseAlbumSearch(body: JsonObject): List<NcmAlbum> {
        val arr = (body["result"] as? JsonObject)?.get("albums") as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            parseAlbumObject(obj, id)
        }
    }

    fun parseArtistSearch(body: JsonObject): List<NcmArtist> {
        val arr = (body["result"] as? JsonObject)?.get("artists") as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            parseArtistObject(obj)
        }
    }

    fun parsePlaylistSearch(body: JsonObject): List<NcmPlaylist> {
        val arr = (body["result"] as? JsonObject)?.get("playlists") as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val cover = obj["coverImgUrl"]?.jsonPrimitive?.contentOrNull
                ?: obj["picUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val trackCount = obj["trackCount"]?.jsonPrimitive?.intOrNull ?: 0
            val playCount = obj["playCount"]?.jsonPrimitive?.longOrNull ?: 0L
            val creatorObj = obj["creator"] as? JsonObject
            val creator = creatorObj?.get("nickname")?.jsonPrimitive?.contentOrNull.orEmpty()
            val creatorUid = creatorObj?.get("userId")?.jsonPrimitive?.longOrNull ?: 0L
            NcmPlaylist(
                id = id,
                name = name,
                coverUrl = NcmClient.normalizeImageUrl(cover, 360),
                trackCount = trackCount,
                playCount = playCount,
                creatorName = creator,
                creatorUid = creatorUid,
            )
        }
    }

    fun parseArtistObject(obj: JsonObject): NcmArtist? {
        val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return null
        val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val pic = obj["picUrl"]?.jsonPrimitive?.contentOrNull
            ?: obj["img1v1Url"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val alias = (obj["alias"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }
            ?.joinToString(" / ").orEmpty()
        return NcmArtist(
            id = id,
            name = name,
            avatarUrl = NcmClient.normalizeImageUrl(pic, 360),
            alias = alias,
            albumSize = obj["albumSize"]?.jsonPrimitive?.intOrNull ?: 0,
            musicSize = obj["musicSize"]?.jsonPrimitive?.intOrNull ?: 0,
            briefDesc = obj["briefDesc"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }

    fun parseAlbumObject(obj: JsonObject?, fallbackId: Long = 0L): NcmAlbum {
        val id = obj?.get("id")?.jsonPrimitive?.longOrNull ?: fallbackId
        val name = obj?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "未知专辑" }
        val artistObj = obj?.get("artist") as? JsonObject
        val artistName = artistObj?.get("name")?.jsonPrimitive?.contentOrNull
            ?: (obj?.get("artists") as? JsonArray)?.mapNotNull {
                (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull
            }?.joinToString(" / ").orEmpty()
        val artistId = artistObj?.get("id")?.jsonPrimitive?.longOrNull
            ?: (obj?.get("artists") as? JsonArray)?.firstOrNull()?.let {
                (it as? JsonObject)?.get("id")?.jsonPrimitive?.longOrNull
            } ?: 0L
        val pic = obj?.get("picUrl")?.jsonPrimitive?.contentOrNull.orEmpty()
        return NcmAlbum(
            id = id,
            name = name,
            artistName = artistName.ifBlank { "未知歌手" },
            artistId = artistId,
            coverUrl = NcmClient.normalizeImageUrl(pic, 512),
            publishTimeMs = obj?.get("publishTime")?.jsonPrimitive?.longOrNull ?: 0L,
            size = obj?.get("size")?.jsonPrimitive?.intOrNull ?: 0,
            company = obj?.get("company")?.jsonPrimitive?.contentOrNull.orEmpty(),
            description = obj?.get("description")?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }

    fun parseArtistDetail(artistId: Long, artistBody: JsonObject, albumsBody: JsonObject?): NcmArtistDetail {
        val artistObj = artistBody["artist"] as? JsonObject
        val artist = artistObj?.let { parseArtistObject(it) }
            ?: NcmArtist(id = artistId, name = "歌手 #$artistId")
        val albumsArr = albumsBody?.get("hotAlbums") as? JsonArray
        val albums = albumsArr?.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            parseAlbumObject(obj, id)
        }.orEmpty()
        return NcmArtistDetail(artist = artist, hotSongs = emptyList(), albums = albums)
    }

    fun parseCommentsPage(body: JsonObject): NcmCommentsPage {
        val total = body["total"]?.jsonPrimitive?.longOrNull ?: 0L
        val hasMore = body["more"]?.jsonPrimitive?.booleanOrNull ?: false
        val hot = (body["hotComments"] as? JsonArray)?.mapNotNull { parseComment(it as? JsonObject) }.orEmpty()
        val latest = (body["comments"] as? JsonArray)?.mapNotNull { parseComment(it as? JsonObject) }.orEmpty()
        return NcmCommentsPage(
            total = total,
            hotComments = hot,
            comments = latest,
            hasMore = hasMore,
        )
    }

    private fun parseComment(obj: JsonObject?): NcmComment? {
        if (obj == null) return null
        val id = obj["commentId"]?.jsonPrimitive?.longOrNull ?: return null
        val user = obj["user"] as? JsonObject
        val replied = (obj["beReplied"] as? JsonArray)?.firstOrNull() as? JsonObject
        val repliedUser = (replied?.get("user") as? JsonObject)?.get("nickname")?.jsonPrimitive?.contentOrNull.orEmpty()
        val repliedContent = replied?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
        return NcmComment(
            id = id,
            userName = user?.get("nickname")?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "网易云用户" },
            userAvatar = NcmClient.normalizeImageUrl(user?.get("avatarUrl")?.jsonPrimitive?.contentOrNull.orEmpty(), 96),
            content = obj["content"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            timeStr = obj["timeStr"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            likedCount = obj["likedCount"]?.jsonPrimitive?.longOrNull ?: 0L,
            repliedUser = repliedUser,
            repliedContent = repliedContent,
            userId = user?.get("userId")?.jsonPrimitive?.longOrNull ?: 0L,
        )
    }

    fun parseSongWiki(song: NcmSong, body: JsonObject?): NcmSongWiki {
        val blocks = ArrayList<NcmWikiBlock>()
        val tags = ArrayList<String>()
        val genres = ArrayList<String>()
        val languages = ArrayList<String>()
        var bpm = ""
        var publishTime = ""

        val rawBlocks = ((body?.get("data") as? JsonObject)?.get("blocks") as? JsonArray).orEmpty()
        for (blockEl in rawBlocks) {
            val blockObj = blockEl as? JsonObject ?: continue
            val uiElement = blockObj["uiElement"] as? JsonObject
            val blockTitle = (uiElement?.get("mainTitle") as? JsonObject)
                ?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
            val creatives = (blockObj["creatives"] as? JsonArray).orEmpty()
            val collectedLines = ArrayList<String>()
            for (cEl in creatives) {
                val cObj = cEl as? JsonObject ?: continue
                val cTitle = ((cObj["uiElement"] as? JsonObject)?.get("mainTitle") as? JsonObject)
                    ?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
                val textLinks = ((cObj["uiElement"] as? JsonObject)?.get("textLinks") as? JsonArray)
                    ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val resources = (cObj["resources"] as? JsonArray).orEmpty()
                val resTitles = resources.mapNotNull { rEl ->
                    val rUi = (rEl as? JsonObject)?.get("uiElement") as? JsonObject
                    (rUi?.get("mainTitle") as? JsonObject)?.get("title")?.jsonPrimitive?.contentOrNull
                }.filter { it.isNotBlank() }

                val values = (textLinks + resTitles).distinct()
                when {
                    cTitle.contains("曲风") || cTitle.contains("流派") -> genres.addAll(values)
                    cTitle.contains("语种") -> languages.addAll(values)
                    cTitle.contains("BPM", ignoreCase = true) -> if (bpm.isBlank()) bpm = values.joinToString(" / ")
                    cTitle.contains("发行") -> if (publishTime.isBlank()) publishTime = values.joinToString(" / ")
                    cTitle.contains("标签") || cTitle.contains("场景") || cTitle.contains("情绪") -> tags.addAll(values)
                }
                if (cTitle.isNotBlank() && values.isNotEmpty()) {
                    collectedLines.add("$cTitle：${values.joinToString("、")}")
                } else if (values.isNotEmpty()) {
                    collectedLines.add(values.joinToString("、"))
                } else {
                    val desc = ((cObj["uiElement"] as? JsonObject)?.get("descriptions") as? JsonArray)
                        ?.mapNotNull { (it as? JsonObject)?.get("description")?.jsonPrimitive?.contentOrNull }
                        ?.joinToString("\n").orEmpty()
                    if (desc.isNotBlank()) collectedLines.add(desc)
                }
            }
            if (blockTitle.isNotBlank() && collectedLines.isNotEmpty()) {
                blocks.add(NcmWikiBlock(title = blockTitle, content = collectedLines.joinToString("\n")))
            }
        }

        if (blocks.isEmpty()) {
            blocks.add(
                NcmWikiBlock(
                    title = "基础档案",
                    content = buildString {
                        append("歌曲：${song.name}\n")
                        append("歌手：${song.artists}\n")
                        if (song.album.isNotBlank()) append("专辑：${song.album}\n")
                        if (song.durationMs > 0L) {
                            val sec = song.durationMs / 1000L
                            append("时长：${sec / 60}分${sec % 60}秒")
                        }
                    }.trim(),
                ),
            )
        }

        return NcmSongWiki(
            songId = song.id,
            songName = song.name,
            artists = song.artists,
            albumName = song.album,
            publishTime = publishTime,
            genres = genres.distinct(),
            languages = languages.distinct(),
            bpm = bpm,
            tags = tags.distinct(),
            blocks = blocks,
        )
    }
}
