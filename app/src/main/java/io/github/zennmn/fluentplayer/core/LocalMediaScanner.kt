package io.github.zennmn.fluentplayer.core

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import java.io.File

data class LocalAudioFolder(
    val path: String,
    val name: String,
    val tracks: List<TrackItem>,
)

/**
 * Pure JVM helpers for grouping local tracks by folder, syncing MediaStore additions/deletions
 * while preserving manual SAF imports, and resolving sidecar `.ttml/.lrc/.yrc/.qrc` lyrics.
 */
object LocalMediaScanner {
    private val SIDECAR_EXTENSIONS = listOf("ttml", "lrc", "yrc", "qrc")

    fun groupTracksByFolder(tracks: List<TrackItem>): List<LocalAudioFolder> {
        val grouped = LinkedHashMap<String, MutableList<TrackItem>>()
        for (track in tracks) {
            val path = track.folderPath.ifBlank {
                track.localFilePath?.let { File(it).parent }.orEmpty().ifBlank { "未知目录" }
            }
            grouped.getOrPut(path) { ArrayList() }.add(track)
        }
        return grouped.entries.map { (path, items) ->
            val name = items.firstOrNull()?.folderName?.takeIf { it.isNotBlank() }
                ?: path.replace('\\', '/').trimEnd('/').substringAfterLast('/').ifBlank { "根目录" }
            LocalAudioFolder(path = path, name = name, tracks = items)
        }.sortedBy { it.name.lowercase() }
    }

    /**
     * Synchronizes MediaStore-backed entries (`sourceId == "mediastore"`) with the latest scan:
     * - Removes deleted MediaStore items;
     * - Adds newly discovered files;
     * - Preserves demo & manually imported SAF tracks untouched.
     */
    fun syncScannedLibrary(
        existing: List<TrackItem>,
        scanned: List<TrackItem>,
    ): List<TrackItem> {
        val manual = existing.filter { it.sourceId != "mediastore" }
        val existingByUri = existing.filter { it.sourceId == "mediastore" }.associateBy { it.uriString }
        val mergedScanned = scanned.map { item ->
            val prev = existingByUri[item.uriString]
            if (prev != null && prev.metadata.artworkBytes != null && item.metadata.artworkBytes == null) {
                item.copy(id = prev.id, metadata = item.metadata.copy(artworkBytes = prev.metadata.artworkBytes))
            } else if (prev != null) {
                item.copy(id = prev.id)
            } else {
                item
            }
        }
        val manualUris = manual.mapTo(HashSet()) { it.uriString }
        return manual + mergedScanned.filter { it.uriString !in manualUris }
    }

    fun findSidecarLyricFile(audioFilePath: String?): File? {
        if (audioFilePath.isNullOrBlank()) return null
        val audioFile = File(audioFilePath)
        val parent = audioFile.parentFile ?: return null
        if (!parent.exists() || !parent.isDirectory) return null
        val baseName = audioFile.nameWithoutExtension
        if (baseName.isBlank()) return null
        for (ext in SIDECAR_EXTENSIONS) {
            val candidate = File(parent, "$baseName.$ext")
            if (candidate.exists() && candidate.isFile && candidate.length() > 0L) {
                return candidate
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    fun scanMediaStoreAudio(context: Context, minDurationMs: Long = 5_000L): List<TrackItem> {
        val results = ArrayList<TrackItem>()
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.toString())
        val sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    val fileName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol).orEmpty() else ""
                    val durationMs = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty() else ""
                    val folderPath = dataPath?.let { File(it).parent }
                        ?: relPath.trimEnd('/').ifBlank { "Music" }
                    val folderName = folderPath.replace('\\', '/').trimEnd('/').substringAfterLast('/').ifBlank { "Music" }

                    val repairedTitle = LegacyTagTextRepair.repairLatin1DecodedGbkText(rawTitle)
                        .ifBlank { fileName.substringBeforeLast('.') }
                    val repairedArtist = LegacyTagTextRepair.repairLatin1DecodedGbkText(rawArtist)
                        .takeIf { it != "<unknown>" }.orEmpty()
                    val repairedAlbum = LegacyTagTextRepair.repairLatin1DecodedGbkText(rawAlbum)
                        .takeIf { it != "<unknown>" }.orEmpty()

                    results.add(
                        TrackItem(
                            id = "ms:$id",
                            uriString = contentUri.toString(),
                            folderPath = folderPath,
                            folderName = folderName,
                            localFilePath = dataPath,
                            sourceId = "mediastore",
                            metadata = AudioMetadata(
                                fileName = fileName,
                                containerFormat = fileName.substringAfterLast('.', "AUDIO").uppercase(),
                                title = repairedTitle,
                                artist = repairedArtist,
                                album = repairedAlbum,
                                durationMs = durationMs,
                            ),
                        ),
                    )
                }
            }
        }
        return results
    }
}
