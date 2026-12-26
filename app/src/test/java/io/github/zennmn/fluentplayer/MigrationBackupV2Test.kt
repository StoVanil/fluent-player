package io.github.zennmn.fluentplayer

import io.github.zennmn.fluentplayer.core.MigrationBackupCodec
import io.github.zennmn.fluentplayer.core.TypedPrefValue
import io.github.zennmn.fluentplayer.core.update.GitHubReleaseAsset
import io.github.zennmn.fluentplayer.core.update.GitHubUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MigrationBackupV2Test {

    @Test
    fun prefsCodecRoundTripsAllSupportedTypes() {
        val input: Map<String, Any> = linkedMapOf(
            "flag" to true,
            "count" to 42,
            "stamp" to 1798293428965L,
            "ratio" to 0.75f,
            "name" to "FluentLyric",
            "tags" to setOf("101", "202"),
        )
        val encoded = MigrationBackupCodec.encodePrefsMap(input)
        val decoded = MigrationBackupCodec.decodePrefsEntries(encoded)

        assertEquals(TypedPrefValue.BoolVal(true), decoded["flag"])
        assertEquals(TypedPrefValue.IntVal(42), decoded["count"])
        assertEquals(TypedPrefValue.LongVal(1798293428965L), decoded["stamp"])
        val floatVal = decoded["ratio"] as TypedPrefValue.FloatVal
        assertEquals(0.75f, floatVal.value, 1e-5f)
        assertEquals(TypedPrefValue.StringVal("FluentLyric"), decoded["name"])
        assertEquals(TypedPrefValue.StringSetVal(setOf("101", "202")), decoded["tags"])
    }

    @Test
    fun updaterExcludesExporterApkAndPrefersFluentLyric() {
        val assets = listOf(
            GitHubReleaseAsset(
                name = "FluentLyric-DataExporter-LegacyDebug.apk",
                downloadUrl = "https://github.com/StoVanil/FluentLyric/releases/download/v2.0.0/FluentLyric-DataExporter-LegacyDebug.apk",
                sizeBytes = 25_000_000L,
            ),
            GitHubReleaseAsset(
                name = "FluentLyric-v2.0.0.apk",
                downloadUrl = "https://github.com/StoVanil/FluentLyric/releases/download/v2.0.0/FluentLyric-v2.0.0.apk",
                sizeBytes = 9_900_000L,
            ),
            GitHubReleaseAsset(
                name = "FluentPlayer-v2.0.0.apk",
                downloadUrl = "https://github.com/StoVanil/FluentLyric/releases/download/v2.0.0/FluentPlayer-v2.0.0.apk",
                sizeBytes = 9_800_000L,
            ),
        )
        val picked = GitHubUpdateManager.selectBestApkAsset(assets)
        assertNotNull(picked)
        assertEquals("FluentLyric-v2.0.0.apk", picked?.name)
        assertTrue(!picked!!.name.contains("Exporter"))
    }
}
