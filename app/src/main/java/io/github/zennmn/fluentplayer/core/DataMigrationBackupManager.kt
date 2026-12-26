package io.github.zennmn.fluentplayer.core

import android.content.Context
import android.net.Uri
import android.os.Environment
import io.github.zennmn.fluentplayer.core.ncm.NcmClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class MigrationImportSummary(
    val restoredSession: Boolean,
    val restoredLocalAccount: Boolean,
    val restoredStats: Boolean,
    val restoredQueue: Boolean,
    val copiedAudioFiles: Int,
)

/**
 * Pure JVM ZIP & path-rewriting helpers (unit-testable without Android runtime).
 */
object MigrationBackupCodec {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun rewriteDownloadedRecordsForDir(rawJson: String, targetDownloadsDir: File): String {
        if (rawJson.isBlank()) return "[]"
        val arr = runCatching { json.parseToJsonElement(rawJson).jsonArray }.getOrNull() ?: return "[]"
        val rewritten = buildJsonArray {
            for (elem in arr) {
                val obj = elem as? JsonObject ?: continue
                val oldPath = (obj["filePath"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val fileName = oldPath.replace('\\', '/').substringAfterLast('/').trim()
                val newPath = if (fileName.isNotEmpty()) {
                    File(targetDownloadsDir, fileName).absolutePath
                } else {
                    oldPath
                }
                add(
                    buildJsonObject {
                        for ((k, v) in obj) {
                            if (k == "filePath") put("filePath", newPath)
                            else put(k, v)
                        }
                    },
                )
            }
        }
        return rewritten.toString()
    }

    fun packEntriesToZip(entries: List<Pair<String, File>>, outputStream: OutputStream) {
        ZipOutputStream(BufferedOutputStream(outputStream)).use { zos ->
            val seen = HashSet<String>()
            val buffer = ByteArray(16 * 1024)
            for ((entryName, file) in entries) {
                val normalized = entryName.replace('\\', '/').trimStart('/')
                if (normalized.isEmpty() || !file.exists() || !file.isFile || !seen.add(normalized)) {
                    continue
                }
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
    }

    /**
     * Safely extracts ZIP entries into [targetDir], rejecting any Zip-Slip path traversal entry.
     */
    fun unpackZipSafely(inputStream: InputStream, targetDir: File): List<String> {
        if (!targetDir.exists()) targetDir.mkdirs()
        val canonicalTarget = targetDir.canonicalFile
        val extracted = ArrayList<String>()
        val buffer = ByteArray(16 * 1024)
        ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val rawName = entry.name.replace('\\', '/')
                if (rawName.isBlank() || rawName.startsWith("/") || rawName.contains("..")) {
                    zis.closeEntry()
                    throw SecurityException("检测到不安全的备份路径：$rawName")
                }
                val outFile = File(canonicalTarget, rawName).canonicalFile
                if (!outFile.path.startsWith(canonicalTarget.path + File.separator)) {
                    zis.closeEntry()
                    throw SecurityException("备份条目越界：$rawName")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                        }
                    }
                    extracted.add(rawName)
                }
                zis.closeEntry()
            }
        }
        return extracted
    }
}

/**
 * Exports/imports user data across signing-key transitions (including legacy debug -> release key).
 * Copies audio files from `FluentDownloads` rather than moving them so the source install remains intact.
 */
object DataMigrationBackupManager {
    private const val MIGRATION_FLAG_FILE = "migration_state.flag"
    private const val ENTRY_MANIFEST = "manifest.json"
    private const val ENTRY_SESSION = "ncm_session.json"
    private const val ENTRY_LOCAL_ACCOUNT = "local_account.json"
    private const val ENTRY_DOWNLOADS_INDEX = "downloaded_songs.json"
    private const val ENTRY_LISTENING_STATS = "listening_stats.json"
    private const val ENTRY_PLAYBACK_QUEUE = "last_playback_state.json"
    private const val ENTRY_DOWNLOADS_PREFIX = "downloads/"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun downloadsDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        return File(base, "FluentDownloads").apply { if (!exists()) mkdirs() }
    }

    private fun migrationFlagFile(context: Context): File = File(context.filesDir, MIGRATION_FLAG_FILE)

    fun shouldShowFirstLaunchPrompt(context: Context, ncmClient: NcmClient): Boolean {
        if (migrationFlagFile(context).exists()) return false
        val hasExistingData = ncmClient.hasLoginCookie() ||
            File(context.filesDir, ENTRY_LOCAL_ACCOUNT).exists() ||
            File(context.filesDir, ENTRY_LISTENING_STATS).exists() ||
            File(context.filesDir, ENTRY_PLAYBACK_QUEUE).exists() ||
            File(context.filesDir, ENTRY_DOWNLOADS_INDEX).exists()
        return !hasExistingData
    }

    fun markFirstLaunchPromptHandled(context: Context) {
        runCatching {
            migrationFlagFile(context).writeText("handled:${System.currentTimeMillis()}", Charsets.UTF_8)
        }
    }

    suspend fun exportBackupZip(context: Context, ncmClient: NcmClient): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
                backupDir.listFiles()?.forEach { old ->
                    if (old.isFile && old.name.endsWith(".zip")) runCatching { old.delete() }
                }
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                val zipFile = File(backupDir, "FluentLyric-backup-$stamp.zip")
                val stagingDir = File(backupDir, "staging-$stamp").apply { mkdirs() }

                try {
                    val entries = ArrayList<Pair<String, File>>()
                    val session = ncmClient.exportSessionSnapshot()
                    val sessionFile = File(stagingDir, ENTRY_SESSION)
                    val sessionJson = buildJsonObject {
                        put("cookie", session.cookie)
                        put("vipCookie", session.vipCookie)
                        put("anonymousToken", session.anonymousToken)
                        put("sharedVipMode", session.sharedVipMode)
                        put("useExternalServer", session.useExternalServer)
                        put("serverBaseUrl", session.serverBaseUrl)
                        put("trustLanServer", session.trustLanServer)
                    }
                    sessionFile.writeText(sessionJson.toString(), Charsets.UTF_8)
                    entries.add(ENTRY_SESSION to sessionFile)

                    val directFiles = listOf(
                        ENTRY_LOCAL_ACCOUNT,
                        ENTRY_DOWNLOADS_INDEX,
                        ENTRY_LISTENING_STATS,
                        ENTRY_PLAYBACK_QUEUE,
                    )
                    for (name in directFiles) {
                        val src = File(context.filesDir, name)
                        if (src.exists() && src.isFile) {
                            entries.add(name to src)
                        }
                    }

                    // Copy audio files from FluentDownloads (never move/delete originals)
                    val dlDir = downloadsDir(context)
                    var copiedAudioCount = 0
                    dlDir.listFiles()?.forEach { audioFile ->
                        if (audioFile.isFile && !audioFile.name.endsWith(".part") && audioFile.length() > 0L) {
                            entries.add("$ENTRY_DOWNLOADS_PREFIX${audioFile.name}" to audioFile)
                            copiedAudioCount++
                        }
                    }

                    val manifestFile = File(stagingDir, ENTRY_MANIFEST)
                    val manifestJson = buildJsonObject {
                        put("formatVersion", 1)
                        put("exportedAtMs", System.currentTimeMillis())
                        put("packageName", context.packageName)
                        put("audioCount", copiedAudioCount)
                    }
                    manifestFile.writeText(manifestJson.toString(), Charsets.UTF_8)
                    entries.add(0, ENTRY_MANIFEST to manifestFile)

                    FileOutputStream(zipFile).use { fos ->
                        MigrationBackupCodec.packEntriesToZip(entries, fos)
                    }
                    zipFile
                } finally {
                    runCatching { stagingDir.deleteRecursively() }
                }
            }
        }

    suspend fun copyFileToUri(context: Context, source: File, destUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val out = context.contentResolver.openOutputStream(destUri)
                    ?: throw IllegalStateException("无法打开目标文件进行写入")
                out.use { output ->
                    FileInputStream(source).use { input ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                Unit
            }
        }

    suspend fun importBackupFromUri(
        context: Context,
        uri: Uri,
        ncmClient: NcmClient,
    ): Result<MigrationImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val staging = File(context.cacheDir, "backups/import-${System.currentTimeMillis()}").apply {
                mkdirs()
            }
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("无法读取所选备份文件")
                input.use { MigrationBackupCodec.unpackZipSafely(it, staging) }

                var restoredSession = false
                val sessionFile = File(staging, ENTRY_SESSION)
                if (sessionFile.exists()) {
                    val obj = json.parseToJsonElement(sessionFile.readText(Charsets.UTF_8)).jsonObject
                    ncmClient.importSessionSnapshot(
                        NcmClient.SessionSnapshot(
                            cookie = obj.str("cookie"),
                            vipCookie = obj.str("vipCookie"),
                            anonymousToken = obj.str("anonymousToken"),
                            sharedVipMode = obj.bool("sharedVipMode"),
                            useExternalServer = obj.bool("useExternalServer"),
                            serverBaseUrl = obj.str("serverBaseUrl"),
                            trustLanServer = obj.bool("trustLanServer"),
                        ),
                    )
                    restoredSession = true
                }

                val restoredAccount = copyIfExists(File(staging, ENTRY_LOCAL_ACCOUNT), File(context.filesDir, ENTRY_LOCAL_ACCOUNT))
                val restoredStats = copyIfExists(File(staging, ENTRY_LISTENING_STATS), File(context.filesDir, ENTRY_LISTENING_STATS))
                val restoredQueue = copyIfExists(File(staging, ENTRY_PLAYBACK_QUEUE), File(context.filesDir, ENTRY_PLAYBACK_QUEUE))

                val targetDlDir = downloadsDir(context)
                var copiedAudio = 0
                val stagedDlDir = File(staging, ENTRY_DOWNLOADS_PREFIX.trimEnd('/'))
                if (stagedDlDir.exists() && stagedDlDir.isDirectory) {
                    stagedDlDir.listFiles()?.forEach { audio ->
                        if (audio.isFile && audio.length() > 0L) {
                            val dst = File(targetDlDir, audio.name)
                            audio.copyTo(dst, overwrite = true)
                            copiedAudio++
                        }
                    }
                }

                val stagedIndex = File(staging, ENTRY_DOWNLOADS_INDEX)
                if (stagedIndex.exists()) {
                    val rewritten = MigrationBackupCodec.rewriteDownloadedRecordsForDir(
                        rawJson = stagedIndex.readText(Charsets.UTF_8),
                        targetDownloadsDir = targetDlDir,
                    )
                    File(context.filesDir, ENTRY_DOWNLOADS_INDEX).writeText(rewritten, Charsets.UTF_8)
                }

                markFirstLaunchPromptHandled(context)
                MigrationImportSummary(
                    restoredSession = restoredSession,
                    restoredLocalAccount = restoredAccount,
                    restoredStats = restoredStats,
                    restoredQueue = restoredQueue,
                    copiedAudioFiles = copiedAudio,
                )
            } finally {
                runCatching { staging.deleteRecursively() }
            }
        }
    }

    private fun copyIfExists(src: File, dst: File): Boolean {
        if (!src.exists() || !src.isFile) return false
        src.copyTo(dst, overwrite = true)
        return true
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.bool(key: String): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: false
}
