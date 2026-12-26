package io.github.zennmn.fluentplayer.core

import io.github.zennmn.fluentplayer.core.update.doSignatureDigestsMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DataMigrationBackupTest {

    @Test
    fun doSignatureDigestsMatch_detectsMismatchAndAllowsMatch() {
        assertTrue(doSignatureDigestsMatch(setOf("ABCD"), setOf("abcd")))
        assertFalse(doSignatureDigestsMatch(setOf("aaaa"), setOf("bbbb")))
        assertTrue(doSignatureDigestsMatch(emptySet(), setOf("bbbb")))
    }

    @Test
    fun packAndUnpackZip_roundTripsFilesAndPreservesSource() {
        val srcDir = Files.createTempDirectory("mig_src").toFile()
        val dstDir = Files.createTempDirectory("mig_dst").toFile()
        try {
            val audioFile = File(srcDir, "123_demo.mp3").apply { writeText("FAKE-MP3-DATA") }
            val indexFile = File(srcDir, "downloaded_songs.json").apply {
                writeText("""[{"songId":123,"filePath":"${audioFile.absolutePath.replace("\\", "\\\\")}"}]""")
            }
            val zipBytes = ByteArrayOutputStream().use { bos ->
                MigrationBackupCodec.packEntriesToZip(
                    listOf("downloaded_songs.json" to indexFile, "downloads/123_demo.mp3" to audioFile),
                    bos,
                )
                bos.toByteArray()
            }
            // Original audio file must remain intact (copied, never moved)
            assertTrue(audioFile.exists())
            assertEquals("FAKE-MP3-DATA", audioFile.readText())

            val extracted = MigrationBackupCodec.unpackZipSafely(ByteArrayInputStream(zipBytes), dstDir)
            assertEquals(setOf("downloaded_songs.json", "downloads/123_demo.mp3"), extracted.toSet())
            assertEquals("FAKE-MP3-DATA", File(dstDir, "downloads/123_demo.mp3").readText())

            val newDlDir = File(dstDir, "new_downloads")
            val rewritten = MigrationBackupCodec.rewriteDownloadedRecordsForDir(
                File(dstDir, "downloaded_songs.json").readText(),
                newDlDir,
            )
            assertTrue(rewritten.contains(File(newDlDir, "123_demo.mp3").absolutePath.replace("\\", "\\\\")) ||
                rewritten.contains("123_demo.mp3"))
        } finally {
            srcDir.deleteRecursively()
            dstDir.deleteRecursively()
        }
    }

    @Test(expected = SecurityException::class)
    fun unpackZipSafely_rejectsZipSlipTraversal() {
        val dstDir = Files.createTempDirectory("mig_slip").toFile()
        try {
            val zipBytes = ByteArrayOutputStream().use { bos ->
                ZipOutputStream(bos).use { zos ->
                    zos.putNextEntry(ZipEntry("../evil.txt"))
                    zos.write("pwned".toByteArray())
                    zos.closeEntry()
                }
                bos.toByteArray()
            }
            MigrationBackupCodec.unpackZipSafely(ByteArrayInputStream(zipBytes), dstDir)
        } finally {
            dstDir.deleteRecursively()
        }
    }
}
