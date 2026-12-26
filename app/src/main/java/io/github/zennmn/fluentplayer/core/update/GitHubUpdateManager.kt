package io.github.zennmn.fluentplayer.core.update

import android.content.Context
import io.github.zennmn.fluentplayer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

enum class GitHubMirrorPreset(
    val id: String,
    val label: String,
    val prefix: String,
) {
    DIRECT("direct", "直连 GitHub", ""),
    GH_FAST("ghfast", "ghfast.top", "https://ghfast.top/"),
    GH_PROXY_NET("ghproxy_net", "ghproxy.net", "https://ghproxy.net/"),
    CUSTOM("custom", "自定义", ""),
}

data class GitHubReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val body: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val isPrerelease: Boolean,
)

enum class UpdateStatus {
    IDLE,
    CHECKING,
    UPDATE_AVAILABLE,
    UP_TO_DATE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR,
}

data class AppUpdateState(
    val status: UpdateStatus = UpdateStatus.IDLE,
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val latestRelease: GitHubReleaseInfo? = null,
    val downloadedApkPath: String? = null,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null,
    val lastCheckedAtMs: Long = 0L,
    val autoCheckOnStartup: Boolean = false,
    val githubRepo: String = BuildConfig.GITHUB_REPO,
    val mirrorPreset: GitHubMirrorPreset = GitHubMirrorPreset.DIRECT,
    val customMirrorPrefix: String = "",
    val skippedVersionTag: String = "",
    val showUpdateDialog: Boolean = false,
    val showSignatureMismatchDialog: Boolean = false,
)

object GitHubUpdateManager {

    private val repoRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private val sha256HexRegex = Regex("^[0-9a-fA-F]{64}$")
    private val sha256LineRegex = Regex("""(?im)SHA-?256\s*[:：]\s*`?([0-9a-fA-F]{64})`?""")
    private val json = Json { ignoreUnknownKeys = true }
    private const val MIN_VALID_APK_BYTES = 100L * 1024L
    private const val MAX_REDIRECTS = 5
    private const val PROGRESS_NOTIFY_INTERVAL_MS = 120L

    val ALLOWED_UPDATE_HOSTS: Set<String> = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "codeload.github.com",
        "ghfast.top",
        "ghproxy.net",
    )

    fun validateUpdateUrl(
        urlStr: String,
        extraAllowedHosts: Set<String> = emptySet(),
    ): Result<URL> = runCatching {
        val url = URL(urlStr.trim())
        val protocol = url.protocol.lowercase()
        require(protocol == "https") { "更新地址必须使用 HTTPS 协议：$protocol" }
        val host = url.host.lowercase()
        require(host.isNotEmpty()) { "更新地址缺少有效域名" }
        val allowed = ALLOWED_UPDATE_HOSTS + extraAllowedHosts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        require(host in allowed) { "已拦截非白名单更新域名：$host" }
        url
    }

    fun extractHost(urlStr: String): String? =
        runCatching { URL(urlStr.trim()).host?.lowercase()?.takeIf { it.isNotEmpty() } }.getOrNull()

    fun extractExpectedSha256(releaseBody: String, assetName: String? = null): String? {
        if (releaseBody.isBlank()) return null
        if (!assetName.isNullOrBlank()) {
            val escaped = Regex.escape(assetName)
            val assetMatch = Regex("""(?im)$escaped.*?\b([0-9a-fA-F]{64})\b|\b([0-9a-fA-F]{64})\b\s+\*?$escaped""")
                .find(releaseBody)
            if (assetMatch != null) {
                val hash = assetMatch.groupValues[1].ifEmpty { assetMatch.groupValues[2] }
                if (sha256HexRegex.matches(hash)) return hash.lowercase()
            }
        }
        val lineMatch = sha256LineRegex.find(releaseBody) ?: return null
        return lineMatch.groupValues[1].lowercase()
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun normalizeGitHubRepo(input: String): String? {
        var value = input.trim()
        if (value.isEmpty()) return null

        value = value
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removePrefix("ssh://git@github.com/")
            .removePrefix("git@github.com:")
            .substringBefore('?')
            .substringBefore('#')
            .trimEnd('/')
            .removeSuffix(".git")
            .trimEnd('/')

        val parts = value.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val candidate = "${parts[0]}/${parts[1]}"
        return if (repoRegex.matches(candidate)) candidate else null
    }

    fun compareSemVer(remoteVersion: String, localVersion: String): Int {
        val remote = parseSemVer(remoteVersion)
        val local = parseSemVer(localVersion)

        val maxLen = maxOf(remote.core.size, local.core.size)
        for (i in 0 until maxLen) {
            val r = remote.core.getOrElse(i) { 0 }
            val l = local.core.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }

        val rPre = remote.prerelease
        val lPre = local.prerelease
        return when {
            rPre.isEmpty() && lPre.isEmpty() -> 0
            rPre.isEmpty() && lPre.isNotEmpty() -> 1
            rPre.isNotEmpty() && lPre.isEmpty() -> -1
            else -> comparePrerelease(rPre, lPre)
        }
    }

    private data class ParsedSemVer(
        val core: List<Int>,
        val prerelease: List<String>,
    )

    private fun parseSemVer(raw: String): ParsedSemVer {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('+')
        val corePart = cleaned.substringBefore('-')
        val prePart = if (cleaned.contains('-')) cleaned.substringAfter('-') else ""
        val core = corePart.split('.').mapNotNull { seg ->
            seg.trim().takeWhile { it.isDigit() }.toIntOrNull()
        }.ifEmpty { listOf(0) }
        val pre = if (prePart.isBlank()) emptyList() else prePart.split('.').filter { it.isNotBlank() }
        return ParsedSemVer(core, pre)
    }

    private fun comparePrerelease(remote: List<String>, local: List<String>): Int {
        val maxLen = maxOf(remote.size, local.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrNull(i) ?: return -1
            val l = local.getOrNull(i) ?: return 1
            val rNum = r.toIntOrNull()
            val lNum = l.toIntOrNull()
            val cmp = when {
                rNum != null && lNum != null -> rNum.compareTo(lNum)
                rNum != null && lNum == null -> -1
                rNum == null && lNum != null -> 1
                else -> r.compareTo(l, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    fun selectBestApkAsset(assets: List<GitHubReleaseAsset>): GitHubReleaseAsset? {
        val candidates = assets.filter { asset ->
            val lower = asset.name.lowercase()
            lower.endsWith(".apk") &&
                !lower.contains("androidtest") &&
                !lower.contains("exporter") &&
                asset.downloadUrl.isNotBlank()
        }
        if (candidates.isEmpty()) return null

        return candidates.maxWithOrNull(
            compareBy<GitHubReleaseAsset>(
                {
                    val lower = it.name.lowercase()
                    when {
                        lower.contains("fluentlyric") -> 3
                        lower.contains("release") -> 2
                        lower.contains("universal") -> 1
                        lower.contains("fluentplayer") -> 1
                        else -> 0
                    }
                },
                { it.sizeBytes },
            ),
        )
    }

    fun parseGitHubReleaseJson(jsonText: String): GitHubReleaseInfo? {
        val root = runCatching { json.parseToJsonElement(jsonText).jsonObject }.getOrNull()
            ?: return null
        return parseReleaseObject(root)
    }

    fun parseGitHubReleaseListJson(jsonText: String): GitHubReleaseInfo? {
        val array = runCatching { json.parseToJsonElement(jsonText).jsonArray }.getOrNull()
            ?: return null
        for (element in array) {
            val obj = element as? JsonObject ?: continue
            val isDraft = obj.booleanField("draft")
            if (isDraft) continue
            val info = parseReleaseObject(obj)
            if (info != null) return info
        }
        return null
    }

    private fun parseReleaseObject(obj: JsonObject): GitHubReleaseInfo? {
        val tagName = obj.stringField("tag_name").trim()
        if (tagName.isEmpty()) return null
        val versionName = tagName.removePrefix("v").removePrefix("V").trim()
        val releaseName = obj.stringField("name").ifBlank { tagName }
        val body = obj.stringField("body")
        val htmlUrl = obj.stringField("html_url")
        val publishedAt = obj.stringField("published_at")
        val isPrerelease = obj.booleanField("prerelease")

        val assets = (obj["assets"] as? JsonArray)?.mapNotNull { elem ->
            val assetObj = elem as? JsonObject ?: return@mapNotNull null
            val name = assetObj.stringField("name")
            val url = assetObj.stringField("browser_download_url")
            val size = assetObj.longField("size")
            if (name.isBlank() || url.isBlank()) null
            else GitHubReleaseAsset(name = name, downloadUrl = url, sizeBytes = size)
        }.orEmpty()

        val bestApk = selectBestApkAsset(assets)
        return GitHubReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            releaseName = releaseName,
            body = body,
            htmlUrl = htmlUrl,
            publishedAt = publishedAt,
            apkName = bestApk?.name,
            apkDownloadUrl = bestApk?.downloadUrl,
            apkSizeBytes = bestApk?.sizeBytes ?: 0L,
            isPrerelease = isPrerelease,
        )
    }

    fun buildDownloadUrl(
        rawUrl: String,
        mirrorPreset: GitHubMirrorPreset,
        customPrefix: String,
    ): String {
        val trimmedUrl = rawUrl.trim()
        if (mirrorPreset == GitHubMirrorPreset.DIRECT) return trimmedUrl
        if (!trimmedUrl.startsWith("https://github.com/")) return trimmedUrl

        val rawPrefix = when (mirrorPreset) {
            GitHubMirrorPreset.DIRECT -> ""
            GitHubMirrorPreset.CUSTOM -> customPrefix.trim()
            else -> mirrorPreset.prefix
        }
        if (rawPrefix.isEmpty()) return trimmedUrl
        if (!rawPrefix.startsWith("https://", ignoreCase = true)) {
            throw IllegalArgumentException("自定义镜像必须使用 https:// 前缀")
        }
        val normalizedPrefix = if (rawPrefix.endsWith("/")) rawPrefix else "$rawPrefix/"
        return if (trimmedUrl.startsWith(normalizedPrefix)) trimmedUrl else "$normalizedPrefix$trimmedUrl"
    }

    suspend fun fetchLatestRelease(repoInput: String): Result<GitHubReleaseInfo> =
        withContext(Dispatchers.IO) {
            val repo = normalizeGitHubRepo(repoInput)
                ?: return@withContext Result.failure(IllegalArgumentException("GitHub 仓库格式无效，应为 owner/repo"))

            try {
                val latestResult = httpGet("https://api.github.com/repos/$repo/releases/latest")
                when (latestResult.code) {
                    in 200..299 -> {
                        val parsed = parseGitHubReleaseJson(latestResult.body)
                            ?: return@withContext Result.failure(IllegalStateException("无法解析 GitHub Release 数据"))
                        Result.success(parsed)
                    }
                    404 -> {
                        val listResult = httpGet("https://api.github.com/repos/$repo/releases?per_page=5")
                        if (listResult.code in 200..299) {
                            val parsed = parseGitHubReleaseListJson(listResult.body)
                                ?: return@withContext Result.failure(IllegalStateException("仓库暂未发布任何 Release"))
                            Result.success(parsed)
                        } else {
                            Result.failure(IllegalStateException("未找到仓库 $repo 或暂无可用 Release（HTTP ${listResult.code}）"))
                        }
                    }
                    403 -> {
                        Result.failure(IllegalStateException("GitHub API 访问受限（可能触发频率限制，请稍后重试）"))
                    }
                    else -> {
                        Result.failure(IllegalStateException("检查更新失败（HTTP ${latestResult.code}）"))
                    }
                }
            } catch (e: Exception) {
                Result.failure(IllegalStateException("网络请求失败：${e.message ?: "请检查网络或代理设置"}", e))
            }
        }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        fileName: String,
        expectedSize: Long,
        expectedSha256: String? = null,
        extraAllowedHosts: Set<String> = emptySet(),
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.exists()) updatesDir.mkdirs()
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                runCatching { file.delete() }
            }
        }

        val sanitizedBase = fileName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "FluentLyric-update.apk" }
        val finalName = if (sanitizedBase.lowercase().endsWith(".apk")) sanitizedBase else "$sanitizedBase.apk"
        val partFile = File(updatesDir, "$finalName.part")
        val finalFile = File(updatesDir, finalName)

        var conn: HttpURLConnection? = null
        try {
            conn = openWithRedirects(downloadUrl, extraAllowedHosts)
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("下载失败（HTTP $code），可切换加速源或浏览器下载"),
                )
            }

            val total = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSize.coerceAtLeast(0L)
            var downloaded = 0L
            var lastNotifyAt = 0L
            val buffer = ByteArray(16 * 1024)

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastNotifyAt >= PROGRESS_NOTIFY_INTERVAL_MS) {
                            lastNotifyAt = now
                            onProgress(downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(downloaded, total.takeIf { it > 0L } ?: downloaded)

            if (partFile.length() < MIN_VALID_APK_BYTES || !hasZipMagic(partFile)) {
                runCatching { partFile.delete() }
                return@withContext Result.failure(
                    IllegalStateException("下载的文件不是有效的 APK 安装包，请切换加速源或使用浏览器下载"),
                )
            }

            val normalizedExpectedSha = expectedSha256?.trim()?.lowercase()?.takeIf { sha256HexRegex.matches(it) }
            if (normalizedExpectedSha != null) {
                val actualSha = computeFileSha256(partFile)
                if (actualSha != normalizedExpectedSha) {
                    runCatching { partFile.delete() }
                    return@withContext Result.failure(
                        IllegalStateException("APK SHA-256 校验失败，已删除文件，请切换直连源重试"),
                    )
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            Result.success(finalFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            runCatching { partFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            Result.failure(
                IllegalStateException("下载异常：${e.message ?: "请检查网络或切换加速源"}", e),
            )
        } finally {
            conn?.disconnect()
        }
    }

    private data class HttpResponseData(val code: Int, val body: String)

    private fun httpGet(urlString: String): HttpResponseData {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "FluentLyric/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResponseData(code, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun openWithRedirects(
        startUrl: String,
        extraAllowedHosts: Set<String> = emptySet(),
    ): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS + 1) {
            val validated = validateUpdateUrl(currentUrl, extraAllowedHosts)
                .getOrElse { throw IllegalStateException(it.message ?: "更新下载地址未通过安全校验", it) }
            val conn = (validated.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "FluentLyric/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("重定向地址为空")
                }
                val nextUrl = URL(validated, location).toString()
                validateUpdateUrl(nextUrl, extraAllowedHosts)
                    .getOrElse { throw IllegalStateException("重定向地址被拦截：${it.message}", it) }
                currentUrl = nextUrl
            } else {
                return conn
            }
        }
        throw IllegalStateException("重定向次数过多")
    }

    private fun hasZipMagic(file: File): Boolean {
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }

    private fun JsonObject.stringField(key: String): String {
        val prim = this[key] as? JsonPrimitive ?: return ""
        return if (prim.isString) prim.content else prim.content.takeIf { it != "null" }.orEmpty()
    }

    private fun JsonObject.booleanField(key: String): Boolean {
        val prim = this[key] as? JsonPrimitive ?: return false
        return prim.booleanOrNull ?: false
    }

    private fun JsonObject.longField(key: String): Long {
        val prim = this[key] as? JsonPrimitive ?: return 0L
        return prim.longOrNull ?: 0L
    }
}
