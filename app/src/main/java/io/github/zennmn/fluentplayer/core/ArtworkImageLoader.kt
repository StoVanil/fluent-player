package io.github.zennmn.fluentplayer.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import io.github.zennmn.fluentplayer.core.ncm.NcmClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Two-tier artwork image cache supporting low-res thumbnails during fast list scrolling
 * and crisp full thumbnails once scrolling settles.
 */
object ArtworkImageLoader {
    private const val MAX_DISK_BYTES = 64L * 1024L * 1024L

    private val lowResCache = object : LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private val highResCache = object : LruCache<String, Bitmap>(18 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, "artwork_cache").apply { if (!exists()) mkdirs() }

    private fun keyFor(url: String, sizePx: Int): String {
        val raw = "$sizePx:$url"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun getCached(rawUrl: String, lowRes: Boolean): Bitmap? {
        if (rawUrl.isBlank()) return null
        return if (lowRes) {
            lowResCache.get(rawUrl) ?: highResCache.get(rawUrl)
        } else {
            highResCache.get(rawUrl) ?: lowResCache.get(rawUrl)
        }
    }

    fun hasHighRes(rawUrl: String): Boolean =
        rawUrl.isNotBlank() && highResCache.get(rawUrl) != null

    suspend fun load(context: Context, rawUrl: String, lowRes: Boolean): Bitmap? = withContext(Dispatchers.IO) {
        if (rawUrl.isBlank()) return@withContext null
        val targetPx = if (lowRes) 96 else 320
        val memCache = if (lowRes) lowResCache else highResCache
        memCache.get(rawUrl)?.let { return@withContext it }

        val dir = cacheDir(context)
        val diskFile = File(dir, "${keyFor(rawUrl, targetPx)}.jpg")
        if (diskFile.exists() && diskFile.length() > 0L) {
            val fromDisk = decodeSampledFile(diskFile, targetPx)
            if (fromDisk != null) {
                memCache.put(rawUrl, fromDisk)
                return@withContext fromDisk
            }
        }

        val normalizedUrl = NcmClient.normalizeImageUrl(rawUrl, sizePx = targetPx)
        val bytes = fetchBytes(normalizedUrl) ?: return@withContext null
        val bitmap = decodeSampledBytes(bytes, targetPx) ?: return@withContext null
        memCache.put(rawUrl, bitmap)

        runCatching {
            FileOutputStream(diskFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, if (lowRes) 68 else 86, out)
                out.flush()
            }
            pruneDiskIfNeeded(dir)
        }
        bitmap
    }

    fun diskCacheBytes(context: Context): Long {
        val dir = File(context.cacheDir, "artwork_cache")
        if (!dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { if (it.isFile) total += it.length() }
        return total
    }

    fun clearDiskAndMemory(context: Context) {
        lowResCache.evictAll()
        highResCache.evictAll()
        runCatching { File(context.cacheDir, "artwork_cache").deleteRecursively() }
    }

    private fun pruneDiskIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_DISK_BYTES) return
        files.sortedBy { it.lastModified() }.forEach { f ->
            if (total <= MAX_DISK_BYTES * 0.75) return
            total -= f.length()
            runCatching { f.delete() }
        }
    }

    private fun fetchBytes(urlString: String): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { it.readBytes() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun decodeSampledBytes(bytes: ByteArray, reqSize: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, reqSize)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.RGB_565
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }.getOrNull()
    }

    private fun decodeSampledFile(file: File, reqSize: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, reqSize)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.RGB_565
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var sample = 1
        if (height > reqSize || width > reqSize) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / sample) >= reqSize && (halfW / sample) >= reqSize) {
                sample *= 2
            }
        }
        return sample.coerceAtLeast(1)
    }
}
