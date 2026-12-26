package io.github.zennmn.fluentplayer

import io.github.zennmn.fluentplayer.core.MigrationBackupCodec
import io.github.zennmn.fluentplayer.core.TypedPrefValue
import io.github.zennmn.fluentplayer.core.update.GitHubReleaseAsset
import io.github.zennmn.fluentplayer.core.update.GitHubUpdateManager
import io.github.zennmn.fluentplayer.core.update.shouldBlockForSignatureMismatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun signatureMismatchCheckSkipsDifferentPackageName() {
        assertFalse(
            shouldBlockForSignatureMismatch(
                installedPackageName = "io.github.zennmn.fluentplayer",
                archivePackageName = "github.StoVanil.FluentLyric",
                installedDigests = setOf("aaaa"),
                archiveDigests = setOf("bbbb"),
            ),
        )
    }

    @Test
    fun signatureMismatchCheckEnforcesSameOrUnknownPackageName() {
        assertTrue(
            shouldBlockForSignatureMismatch(
                installedPackageName = "github.StoVanil.FluentLyric",
                archivePackageName = "github.StoVanil.FluentLyric",
                installedDigests = setOf("aaaa"),
                archiveDigests = setOf("bbbb"),
            ),
        )
        assertTrue(
            shouldBlockForSignatureMismatch(
                installedPackageName = "github.StoVanil.FluentLyric",
                archivePackageName = null,
                installedDigests = setOf("aaaa"),
                archiveDigests = setOf("bbbb"),
            ),
        )
        assertFalse(
            shouldBlockForSignatureMismatch(
                installedPackageName = "github.StoVanil.FluentLyric",
                archivePackageName = "github.StoVanil.FluentLyric",
                installedDigests = setOf("aabb"),
                archiveDigests = setOf("AABB"),
            ),
        )
    }

    @Test
    fun extractExpectedSha256MatchesMainApkNotExporterInV2Notes() {
        val sampleNotes = """
            > ⚠️ **旧版升级与数据迁移必读（包名已变更为 `github.StoVanil.FluentLyric`）**
            > 安装 `FluentLyric-v2.0.0.apk` 会与旧包名 `io.github.zennmn.fluentplayer` 并存运行。

            ## 校验信息（Release Verified）

            ### 1. 主应用：`FluentLyric-v2.0.0.apk`
            - SHA-256: `490d1038baf0b422da1e00fa6820efb004e1ed85ba1bafe6a4b643d1109e91df`

            ### 2. 旧版数据导出器：`FluentLyric-DataExporter-LegacyDebug.apk`
            - SHA-256: `aca9ece29cc66f401f8ef99a2538c164b35b4061c91d59f15523b1ebd0077773`
        """.trimIndent()
        val matched = GitHubUpdateManager.extractExpectedSha256(
            releaseBody = sampleNotes,
            assetName = "FluentLyric-v2.0.0.apk",
        )
        assertEquals("490d1038baf0b422da1e00fa6820efb004e1ed85ba1bafe6a4b643d1109e91df", matched)
    }
}
