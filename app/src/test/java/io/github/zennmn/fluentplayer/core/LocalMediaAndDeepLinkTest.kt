package io.github.zennmn.fluentplayer.core

import io.github.zennmn.fluentplayer.core.ncm.NcmDeviceFingerprint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LocalMediaAndDeepLinkTest {

    @Test
    fun groupTracksByFolder_andSyncPreservesManualImports() {
        val manual = TrackItem(id = "u1", uriString = "content://saf/1", folderPath = "/Music/SAF", folderName = "SAF", sourceId = "local")
        val oldMs = TrackItem(id = "ms:1", uriString = "content://media/1", folderPath = "/Music/Pop", folderName = "Pop", sourceId = "mediastore")
        val deletedMs = TrackItem(id = "ms:2", uriString = "content://media/2", folderPath = "/Music/Pop", folderName = "Pop", sourceId = "mediastore")
        val newMs = TrackItem(id = "ms:3", uriString = "content://media/3", folderPath = "/Music/Rock", folderName = "Rock", sourceId = "mediastore")

        val synced = LocalMediaScanner.syncScannedLibrary(
            existing = listOf(manual, oldMs, deletedMs),
            scanned = listOf(oldMs, newMs),
        )
        assertEquals(listOf("u1", "ms:1", "ms:3"), synced.map { it.id })

        val folders = LocalMediaScanner.groupTracksByFolder(synced)
        assertEquals(listOf("Pop", "Rock", "SAF"), folders.map { it.name })
    }

    @Test
    fun findSidecarLyricFile_prefersTtmlOverLrc() {
        val dir = Files.createTempDirectory("sidecar_test").toFile()
        try {
            val audio = File(dir, "song.flac").apply { writeText("audio") }
            assertNull(LocalMediaScanner.findSidecarLyricFile(audio.absolutePath))

            val lrc = File(dir, "song.lrc").apply { writeText("[00:01.00]hello") }
            assertEquals(lrc.absolutePath, LocalMediaScanner.findSidecarLyricFile(audio.absolutePath)?.absolutePath)

            val ttml = File(dir, "song.ttml").apply { writeText("<tt></tt>") }
            assertEquals(ttml.absolutePath, LocalMediaScanner.findSidecarLyricFile(audio.absolutePath)?.absolutePath)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun parseNeteaseDeepLink_handlesDesktopHashAndMobilePaths() {
        assertEquals(
            NeteaseDeepLink.Song(186016L),
            parseNeteaseDeepLink("https://music.163.com/#/song?id=186016"),
        )
        assertEquals(
            NeteaseDeepLink.Playlist(3778678L),
            parseNeteaseDeepLink("https://y.music.163.com/m/playlist?id=3778678&userid=1"),
        )
        assertEquals(
            NeteaseDeepLink.Album(18915L),
            parseNeteaseDeepLink("https://music.163.com/album?id=18915"),
        )
        assertEquals(
            NeteaseDeepLink.Artist(6452L),
            parseNeteaseDeepLink("https://music.163.com/#/artist?id=6452"),
        )
        assertNull(parseNeteaseDeepLink("https://example.com/song?id=123"))
        assertNull(parseNeteaseDeepLink("https://music.163.com/#/discover"))
    }

    @Test
    fun deviceFingerprint_isConsistentAndroidMobile() {
        val fp = NcmDeviceFingerprint(deviceId = "0123456789abcdef0123456789abcdef")
        assertEquals("android", fp.os)
        assertTrue(fp.resolution != "1920x1080")
        assertTrue(fp.deviceId == fp.deviceId.lowercase())
        assertTrue(fp.userAgent.contains("Android"))
        assertNotNull(fp.cookieSuffix)
    }
}
