package io.github.zennmn.fluentplayer.exporter

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class ExportInventoryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val present: Boolean,
    val sizeBytes: Long,
)

data class ExportInventory(
    val items: List<ExportInventoryItem>,
    val audioFilesCount: Int,
    val audioTotalBytes: Long,
    val totalMetadataBytes: Long,
    val hasEncryptedCookies: Boolean,
    val cookieDecryptedOk: Boolean,
)

data class ExportResultSummary(
    val file: File,
    val entryCount: Int,
    val audioFilesIncluded: Int,
    val zipSizeBytes: Long,
)

/**
 * Reads all persisted data written by legacy `io.github.zennmn.fluentplayer` installs
 * (including AndroidKeyStore AES-256/GCM encrypted NetEase cookies) and emits a v2
 * `FluentLyric-backup-*.zip` directly importable by `github.StoVanil.FluentLyric`.
 */
object LegacyDataExportEngine {
    private const val FORMAT_VERSION = 2
    private const val KEY_ALIAS = "fluent_ncm_cookie_aes_gcm_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val ENC_PREFIX = "enc:v1:"

    private const val ENTRY_MANIFEST = "manifest.json"
    private const val ENTRY_SESSION = "ncm_session.json"
    private const val ENTRY_LOCAL_ACCOUNT = "local_account.json"
    private const val ENTRY_DOWNLOADS_INDEX = "downloaded_songs.json"
    private const val ENTRY_LISTENING_STATS = "listening_stats.json"
    private const val ENTRY_PLAYBACK_QUEUE = "last_playback_state.json"
    private const val ENTRY_PLAYER_PREFS = "fluent_player_prefs.json"
    private const val ENTRY_VIPER_PREFS = "fluent_viper_dsp.json"
    private const val ENTRY_SCRIPT_SOURCES = "script_sources.json"
    private const val ENTRY_HERO_BANNER = "hero_banner_custom.jpg"
    private const val ENTRY_DOWNLOADS_PREFIX = "downloads/"

    private fun downloadsDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        return File(base, "FluentDownloads")
    }

    private fun loadKeystoreSecretKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        ks.getKey(KEY_ALIAS, null) as? SecretKey
    }.getOrNull()

    private fun decryptIfNeeded(stored: String, key: SecretKey?): Pair<String, Boolean> {
        if (stored.isEmpty()) return "" to true
        if (!stored.startsWith(ENC_PREFIX)) return stored to true
        if (key == null) return "" to false
        return runCatching {
            val payload = Base64.getDecoder().decode(stored.removePrefix(ENC_PREFIX))
            require(payload.size > 12)
            val iv = payload.copyOfRange(0, 12)
            val cipherBytes = payload.copyOfRange(12, payload.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8) to true
        }.getOrElse { "" to false }
    }

    private fun readNcmSecret(prefs: SharedPreferences, encKey: String, legacyKey: String, key: SecretKey?): Pair<String, Boolean> {
        val encVal = prefs.getString(encKey, "").orEmpty()
        if (encVal.isNotEmpty()) return decryptIfNeeded(encVal, key)
        return prefs.getString(legacyKey, "").orEmpty() to true
    }

    private fun encodePrefsMapJson(all: Map<String, *>): String {
        val root = JSONObject()
        for ((k, raw) in all) {
            when (raw) {
                is Boolean -> root.put(k, JSONObject().put("t", "bool").put("v", raw))
                is Int -> root.put(k, JSONObject().put("t", "int").put("v", raw))
                is Long -> root.put(k, JSONObject().put("t", "long").put("v", raw))
                is Float -> if (raw.isFinite()) {
                    root.put(k, JSONObject().put("t", "float").put("v", raw.toDouble()))
                }
                is String -> root.put(k, JSONObject().put("t", "string").put("v", raw))
                is Set<*> -> {
                    val arr = JSONArray()
                    raw.filterIsInstance<String>().forEach { arr.put(it) }
                    root.put(k, JSONObject().put("t", "set").put("v", arr))
                }
            }
        }
        return root.toString()
    }

    suspend fun scanInventory(context: Context): ExportInventory = withContext(Dispatchers.IO) {
        val ncmPrefs = context.getSharedPreferences("fluent_ncm_prefs", Context.MODE_PRIVATE)
        val playerPrefs = context.getSharedPreferences("fluent_player_prefs", Context.MODE_PRIVATE)
        val viperPrefs = context.getSharedPreferences("fluent_viper_dsp", Context.MODE_PRIVATE)

        val key = loadKeystoreSecretKey()
        val hasEnc = ncmPrefs.getString("cookie_enc", "").orEmpty().isNotEmpty() ||
            ncmPrefs.getString("vip_audio_cookie_enc", "").orEmpty().isNotEmpty()
        val (cookie, ok1) = readNcmSecret(ncmPrefs, "cookie_enc", "cookie", key)
        val (vipCookie, ok2) = readNcmSecret(ncmPrefs, "vip_audio_cookie_enc", "vip_audio_cookie", key)
        val (anonToken, ok3) = readNcmSecret(ncmPrefs, "anonymous_token_enc", "anonymous_token", key)
        val hasSession = cookie.isNotEmpty() || vipCookie.isNotEmpty() || anonToken.isNotEmpty() ||
            ncmPrefs.getString("server_base_url", "").orEmpty().isNotEmpty()

        val items = ArrayList<ExportInventoryItem>()
        var metaBytes = 0L

        val sessionEst = (cookie.length + vipCookie.length + anonToken.length + 128).toLong()
        if (hasSession) metaBytes += sessionEst
        items += ExportInventoryItem(
            id = "ncm_session",
            title = "网易云账号与会话",
            subtitle = when {
                cookie.isNotEmpty() && vipCookie.isNotEmpty() -> "主账号 + 共享 VIP Cookie（已解密）"
                cookie.isNotEmpty() -> "主账号登录态（已解密）"
                vipCookie.isNotEmpty() -> "共享 VIP Cookie（已解密）"
                hasEnc && !(ok1 && ok2) -> "检测到加密 Cookie，但密钥不可用"
                hasSession -> "自建服务器 / 匿名会话配置"
                else -> "未检测到网易云登录信息"
            },
            present = hasSession,
            sizeBytes = if (hasSession) sessionEst else 0L,
        )

        val playerPrefsBytes = encodePrefsMapJson(playerPrefs.all).toByteArray(Charsets.UTF_8).size.toLong()
        val hasPlayerPrefs = playerPrefs.all.isNotEmpty()
        if (hasPlayerPrefs) metaBytes += playerPrefsBytes
        items += ExportInventoryItem(
            id = "player_prefs",
            title = "应用设置与外观偏好",
            subtitle = if (hasPlayerPrefs) "${playerPrefs.all.size} 项设置（主题、背景、动画曲线、歌词）" else "无自定义设置",
            present = hasPlayerPrefs,
            sizeBytes = if (hasPlayerPrefs) playerPrefsBytes else 0L,
        )

        val viperBytes = encodePrefsMapJson(viperPrefs.all).toByteArray(Charsets.UTF_8).size.toLong()
        val hasViper = viperPrefs.all.isNotEmpty()
        if (hasViper) metaBytes += viperBytes
        items += ExportInventoryItem(
            id = "viper_dsp",
            title = "ViPER4Android 调音参数",
            subtitle = if (hasViper) "${viperPrefs.all.size} 项音效与均衡器参数" else "未保存调音配置",
            present = hasViper,
            sizeBytes = if (hasViper) viperBytes else 0L,
        )

        val directSpecs = listOf(
            Triple("local_account", ENTRY_LOCAL_ACCOUNT, "本地收藏与播放历史"),
            Triple("stats", ENTRY_LISTENING_STATS, "本地听歌统计"),
            Triple("queue", ENTRY_PLAYBACK_QUEUE, "上次播放队列与进度"),
            Triple("scripts", ENTRY_SCRIPT_SOURCES, "导入的 JS 音源脚本"),
            Triple("hero", ENTRY_HERO_BANNER, "自定义标题栏头图"),
        )
        for ((id, filename, label) in directSpecs) {
            val f = File(context.filesDir, filename)
            val exists = f.exists() && f.isFile && f.length() > 0L
            val sz = if (exists) f.length() else 0L
            metaBytes += sz
            items += ExportInventoryItem(
                id = id,
                title = label,
                subtitle = if (exists) "已检测到（${formatBytes(sz)}）" else "未检测到数据",
                present = exists,
                sizeBytes = sz,
            )
        }

        val dlDir = downloadsDir(context)
        val audioFiles = dlDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") && it.length() > 0L }.orEmpty()
        val dlIndex = File(context.filesDir, ENTRY_DOWNLOADS_INDEX)
        val audioBytes = audioFiles.sumOf { it.length() } + if (dlIndex.exists()) dlIndex.length() else 0L
        items += ExportInventoryItem(
            id = "downloads",
            title = "离线下载歌曲",
            subtitle = if (audioFiles.isNotEmpty()) "${audioFiles.size} 首音频（${formatBytes(audioBytes)}）" else "无离线下载文件",
            present = audioFiles.isNotEmpty() || (dlIndex.exists() && dlIndex.length() > 0L),
            sizeBytes = audioBytes,
        )

        ExportInventory(
            items = items,
            audioFilesCount = audioFiles.size,
            audioTotalBytes = audioBytes,
            totalMetadataBytes = metaBytes,
            hasEncryptedCookies = hasEnc,
            cookieDecryptedOk = ok1 && ok2 && ok3,
        )
    }

    suspend fun exportBackupZip(
        context: Context,
        includeAudioFiles: Boolean,
        onProgress: (String) -> Unit = {},
    ): Result<ExportResultSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
            backupDir.listFiles()?.forEach { old ->
                if (old.isFile && old.name.endsWith(".zip")) runCatching { old.delete() }
            }
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val zipFile = File(backupDir, "FluentLyric-backup-$stamp.zip")
            val staging = File(backupDir, "staging-$stamp").apply { mkdirs() }

            try {
                onProgress("正在读取并解密网易云会话...")
                val ncmPrefs = context.getSharedPreferences("fluent_ncm_prefs", Context.MODE_PRIVATE)
                val playerPrefs = context.getSharedPreferences("fluent_player_prefs", Context.MODE_PRIVATE)
                val viperPrefs = context.getSharedPreferences("fluent_viper_dsp", Context.MODE_PRIVATE)

                val key = loadKeystoreSecretKey()
                val (cookie, _) = readNcmSecret(ncmPrefs, "cookie_enc", "cookie", key)
                val (vipCookie, _) = readNcmSecret(ncmPrefs, "vip_audio_cookie_enc", "vip_audio_cookie", key)
                val (anonToken, _) = readNcmSecret(ncmPrefs, "anonymous_token_enc", "anonymous_token", key)

                val entries = ArrayList<Pair<String, File>>()

                val sessionFile = File(staging, ENTRY_SESSION)
                val sessionObj = JSONObject()
                    .put("cookie", cookie)
                    .put("vipCookie", vipCookie)
                    .put("anonymousToken", anonToken)
                    .put("sharedVipMode", ncmPrefs.getBoolean("shared_vip_mode", false))
                    .put("useExternalServer", ncmPrefs.getBoolean("use_external_server", false))
                    .put("serverBaseUrl", ncmPrefs.getString("server_base_url", "").orEmpty())
                    .put("trustLanServer", ncmPrefs.getBoolean("trust_lan_server", false))
                sessionFile.writeText(sessionObj.toString(), Charsets.UTF_8)
                entries += ENTRY_SESSION to sessionFile

                onProgress("正在导出应用设置与音效参数...")
                if (playerPrefs.all.isNotEmpty()) {
                    val f = File(staging, ENTRY_PLAYER_PREFS)
                    f.writeText(encodePrefsMapJson(playerPrefs.all), Charsets.UTF_8)
                    entries += ENTRY_PLAYER_PREFS to f
                }
                if (viperPrefs.all.isNotEmpty()) {
                    val f = File(staging, ENTRY_VIPER_PREFS)
                    f.writeText(encodePrefsMapJson(viperPrefs.all), Charsets.UTF_8)
                    entries += ENTRY_VIPER_PREFS to f
                }

                onProgress("正在打包收藏、统计、队列与音源...")
                val directFiles = listOf(
                    ENTRY_LOCAL_ACCOUNT,
                    ENTRY_LISTENING_STATS,
                    ENTRY_PLAYBACK_QUEUE,
                    ENTRY_SCRIPT_SOURCES,
                    ENTRY_HERO_BANNER,
                )
                for (name in directFiles) {
                    val src = File(context.filesDir, name)
                    if (src.exists() && src.isFile && src.length() > 0L) {
                        entries += name to src
                    }
                }

                var audioCount = 0
                if (includeAudioFiles) {
                    val indexSrc = File(context.filesDir, ENTRY_DOWNLOADS_INDEX)
                    if (indexSrc.exists() && indexSrc.isFile) {
                        entries += ENTRY_DOWNLOADS_INDEX to indexSrc
                    }
                    val dlDir = downloadsDir(context)
                    val audioFiles = dlDir.listFiles()?.filter {
                        it.isFile && !it.name.endsWith(".part") && it.length() > 0L
                    }.orEmpty()
                    audioFiles.forEachIndexed { idx, file ->
                        onProgress("正在复制离线歌曲 (${idx + 1}/${audioFiles.size})...")
                        entries += "$ENTRY_DOWNLOADS_PREFIX${file.name}" to file
                        audioCount++
                    }
                }

                val manifestFile = File(staging, ENTRY_MANIFEST)
                val manifestObj = JSONObject()
                    .put("formatVersion", FORMAT_VERSION)
                    .put("exportedAtMs", System.currentTimeMillis())
                    .put("packageName", context.packageName)
                    .put("exportedBy", "FluentLyric-DataExporter")
                    .put("audioCount", audioCount)
                manifestFile.writeText(manifestObj.toString(), Charsets.UTF_8)
                entries.add(0, ENTRY_MANIFEST to manifestFile)

                onProgress("正在生成迁移压缩包...")
                val buffer = ByteArray(16 * 1024)
                ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                    val seen = HashSet<String>()
                    for ((entryName, file) in entries) {
                        val normalized = entryName.replace('\\', '/').trimStart('/')
                        if (normalized.isEmpty() || !file.exists() || !seen.add(normalized)) continue
                        zos.putNextEntry(ZipEntry(normalized))
                        FileInputStream(file).use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                zos.write(buffer, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                }

                ExportResultSummary(
                    file = zipFile,
                    entryCount = entries.size,
                    audioFilesIncluded = audioCount,
                    zipSizeBytes = zipFile.length(),
                )
            } finally {
                runCatching { staging.deleteRecursively() }
            }
        }
    }

    suspend fun copyToUri(context: Context, source: File, destUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val out = context.contentResolver.openOutputStream(destUri)
                    ?: throw IllegalStateException("无法打开目标位置写入")
                out.use { output ->
                    FileInputStream(source).use { input ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                Unit
            }
        }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}
