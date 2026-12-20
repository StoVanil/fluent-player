package io.github.zennmn.fluentplayer.core

import android.content.Context
import android.os.Environment
import io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

data class DownloadedSongRecord(
    val songId: Long,
    val name: String,
    val artists: String,
    val album: String,
    val artworkUrl: String,
    val durationMs: Long,
    val qualityLevel: String,
    val qualityLabel: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val downloadedAtMs: Long,
)

data class ActiveDownloadTask(
    val song: NcmSong,
    val quality: NcmAudioQuality,
    val status: DownloadStatus,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null,
)

data class StorageUsageSummary(
    val downloadsBytes: Long = 0L,
    val downloadsCount: Int = 0,
    val audioCacheBytes: Long = 0L,
    val imageCacheBytes: Long = 0L,
    val lyricCacheBytes: Long = 0L,
    val lyricCacheCount: Int = 0,
) {
    val totalBytes: Long get() = downloadsBytes + audioCacheBytes + imageCacheBytes + lyricCacheBytes
}

class DownloadManagerStore(private val context: Context) {
    private val indexFile = File(context.filesDir, "downloaded_songs.json")
    private val downloadsDir: File
        get() {
            val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
            return File(base, "FluentDownloads").apply { if (!exists()) mkdirs() }
        }
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun loadCompleted(): List<DownloadedSongRecord> {
        if (!indexFile.exists()) return emptyList()
        val raw = runCatching { indexFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        val arr = runCatching { json.parseToJsonElement(raw).jsonArray }.getOrNull() ?: return emptyList()
        val valid = ArrayList<DownloadedSongRecord>()
        var changed = false
        for (elem in arr) {
            val o = elem as? JsonObject ?: continue
            val path = o.str("filePath")
            val f = File(path)
            if (!f.exists() || f.length() <= 0L) {
                changed = true
                continue
            }
            valid.add(
                DownloadedSongRecord(
                    songId = o.longVal("songId"),
                    name = o.str("name"),
                    artists = o.str("artists"),
                    album = o.str("album"),
                    artworkUrl = o.str("artworkUrl"),
                    durationMs = o.longVal("durationMs"),
                    qualityLevel = o.str("qualityLevel"),
                    qualityLabel = o.str("qualityLabel"),
                    filePath = path,
                    fileSizeBytes = f.length(),
                    downloadedAtMs = o.longVal("downloadedAtMs"),
                ),
            )
        }
        if (changed) saveList(valid)
        return valid.sortedByDescending { it.downloadedAtMs }
    }

    fun findLocalFile(songId: Long): File? {
        val rec = loadCompleted().firstOrNull { it.songId == songId } ?: return null
        val file = File(rec.filePath)
        return if (file.exists() && file.length() > 0L) file else null
    }

    suspend fun downloadSong(
        song: NcmSong,
        quality: NcmAudioQuality,
        resolvedUrl: String,
        extHint: String = "mp3",
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): Result<DownloadedSongRecord> = withContext(Dispatchers.IO) {
        val safeName = "${song.id}_${song.name}_${song.artists}"
            .replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
            .take(64)
        val ext = extHint.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "mp3" }
        val finalFile = File(downloadsDir, "${safeName}_${quality.level}.$ext")
        val partFile = File(downloadsDir, "${safeName}_${quality.level}.$ext.part")

        var conn: HttpURLConnection? = null
        try {
            var currentUrl = resolvedUrl.trim()
            repeat(5) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "Mozilla/5.0 FluentPlayer")
                }
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    if (loc.isNullOrBlank()) throw IllegalStateException("音频重定向为空")
                    currentUrl = URL(URL(currentUrl), loc).toString()
                } else {
                    conn = c
                    return@repeat
                }
            }
            val activeConn = conn ?: return@withContext Result.failure(IllegalStateException("重定向次数过多"))
            val code = activeConn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("下载失败（HTTP $code）"))
            }

            val total = activeConn.contentLengthLong.coerceAtLeast(0L)
            var downloaded = 0L
            var lastNotify = 0L
            val buffer = ByteArray(16 * 1024)
            activeConn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastNotify >= 120L) {
                            lastNotify = now
                            onProgress(downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(downloaded, if (total > 0L) total else downloaded)

            if (partFile.length() < 16L * 1024L) {
                runCatching { partFile.delete() }
                return@withContext Result.failure(IllegalStateException("音频文件过小或无版权"))
            }

            // Replace any prior downloaded file for the same songId
            loadCompleted().firstOrNull { it.songId == song.id }?.let { old ->
                if (old.filePath != finalFile.absolutePath) {
                    runCatching { File(old.filePath).delete() }
                }
            }
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            val record = DownloadedSongRecord(
                songId = song.id,
                name = song.name,
                artists = song.artists,
                album = song.album,
                artworkUrl = song.artworkUrl,
                durationMs = song.durationMs,
                qualityLevel = quality.level,
                qualityLabel = quality.label,
                filePath = finalFile.absolutePath,
                fileSizeBytes = finalFile.length(),
                downloadedAtMs = System.currentTimeMillis(),
            )
            synchronized(this@DownloadManagerStore) {
                val updated = loadCompleted().filterNot { it.songId == song.id } + record
                saveList(updated)
            }
            Result.success(record)
        } catch (e: kotlinx.coroutines.CancellationException) {
            runCatching { partFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            Result.failure(IllegalStateException("下载失败：${e.message ?: "网络异常"}", e))
        } finally {
            conn?.disconnect()
        }
    }

    @Synchronized
    fun deleteDownload(songId: Long) {
        val current = loadCompleted()
        val target = current.firstOrNull { it.songId == songId }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
        }
        saveList(current.filterNot { it.songId == songId })
    }

    @Synchronized
    fun clearAllDownloads() {
        downloadsDir.listFiles()?.forEach { runCatching { it.delete() } }
        runCatching { if (indexFile.exists()) indexFile.delete() }
    }

    fun computeStorageUsage(lyricCacheDir: File, lyricCacheCount: Int): StorageUsageSummary {
        val completed = loadCompleted()
        val downloadsBytes = completed.sumOf { it.fileSizeBytes }
        val imgBytes = ArtworkImageLoader.diskCacheBytes(context)
        val lyricBytes = dirSizeBytes(lyricCacheDir)
        val audioCacheBytes = (dirSizeBytes(context.cacheDir) - imgBytes - lyricBytes -
            dirSizeBytes(File(context.cacheDir, "updates"))).coerceAtLeast(0L)
        return StorageUsageSummary(
            downloadsBytes = downloadsBytes,
            downloadsCount = completed.size,
            audioCacheBytes = audioCacheBytes,
            imageCacheBytes = imgBytes,
            lyricCacheBytes = lyricBytes,
            lyricCacheCount = lyricCacheCount,
        )
    }

    fun clearAudioAndTempCache() {
        val preserve = setOf("artwork_cache", "online_lyrics", "updates")
        context.cacheDir.listFiles()?.forEach { entry ->
            if (entry.name !in preserve) {
                runCatching { entry.deleteRecursively() }
            }
        }
    }

    fun clearImageDiskCache() {
        ArtworkImageLoader.clearDiskAndMemory(context)
    }

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }

    private fun saveList(items: List<DownloadedSongRecord>) {
        runCatching {
            val payload = buildJsonArray {
                items.forEach { rec ->
                    add(buildJsonObject {
                        put("songId", rec.songId)
                        put("name", rec.name)
                        put("artists", rec.artists)
                        put("album", rec.album)
                        put("artworkUrl", rec.artworkUrl)
                        put("durationMs", rec.durationMs)
                        put("qualityLevel", rec.qualityLevel)
                        put("qualityLabel", rec.qualityLabel)
                        put("filePath", rec.filePath)
                        put("fileSizeBytes", rec.fileSizeBytes)
                        put("downloadedAtMs", rec.downloadedAtMs)
                    })
                }
            }.toString()
            val tmp = File(indexFile.parentFile, "${indexFile.name}.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            if (indexFile.exists()) indexFile.delete()
            tmp.renameTo(indexFile)
        }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()

    private fun JsonObject.longVal(key: String): Long =
        (this[key] as? JsonPrimitive)?.longOrNull ?: 0L
}
