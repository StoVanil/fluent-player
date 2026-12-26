package io.github.zennmn.fluentplayer.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateManagerTest {

    @Test
    fun normalizeGitHubRepo_handlesCommonFormats() {
        assertEquals("StoVanil/fluent-player", GitHubUpdateManager.normalizeGitHubRepo("StoVanil/fluent-player"))
        assertEquals("StoVanil/fluent-player", GitHubUpdateManager.normalizeGitHubRepo("  https://github.com/StoVanil/fluent-player/  "))
        assertEquals("StoVanil/fluent-player", GitHubUpdateManager.normalizeGitHubRepo("https://github.com/StoVanil/fluent-player.git"))
        assertEquals("StoVanil/fluent-player", GitHubUpdateManager.normalizeGitHubRepo("github.com/StoVanil/fluent-player/releases"))
        assertEquals("StoVanil/fluent-player", GitHubUpdateManager.normalizeGitHubRepo("git@github.com:StoVanil/fluent-player.git"))
        assertNull(GitHubUpdateManager.normalizeGitHubRepo("invalid"))
        assertNull(GitHubUpdateManager.normalizeGitHubRepo(""))
        assertNull(GitHubUpdateManager.normalizeGitHubRepo("https://github.com/onlyowner"))
    }

    @Test
    fun compareSemVer_comparesCoreAndPrereleaseCorrectly() {
        assertTrue(GitHubUpdateManager.compareSemVer("v1.8.1", "1.8.0") > 0)
        assertTrue(GitHubUpdateManager.compareSemVer("2.0", "1.9.9") > 0)
        assertEquals(0, GitHubUpdateManager.compareSemVer("v1.8.0", "1.8.0"))
        assertEquals(0, GitHubUpdateManager.compareSemVer("1.8", "1.8.0"))
        assertTrue(GitHubUpdateManager.compareSemVer("1.7.9", "1.8.0") < 0)
        assertTrue(GitHubUpdateManager.compareSemVer("1.8.0", "1.8.0-beta.1") > 0)
        assertTrue(GitHubUpdateManager.compareSemVer("1.8.0-beta.1", "1.8.0") < 0)
        assertTrue(GitHubUpdateManager.compareSemVer("1.8.0-beta.2", "1.8.0-beta.1") > 0)
        assertTrue(GitHubUpdateManager.compareSemVer("1.8.0-beta.10", "1.8.0-beta.2") > 0)
        assertTrue(GitHubUpdateManager.compareSemVer("1.8.0+build.5", "1.8.0+build.1") == 0)
    }

    @Test
    fun selectBestApkAsset_excludesTestsAndPrefersReleaseOrFluentPlayer() {
        val assets = listOf(
            GitHubReleaseAsset("FluentPlayer-v1.8.0-androidTest.apk", "https://example.com/test.apk", 5_000_000L),
            GitHubReleaseAsset("checksums.txt", "https://example.com/checksums.txt", 1_000L),
            GitHubReleaseAsset("app-debug.apk", "https://example.com/debug.apk", 22_000_000L),
            GitHubReleaseAsset("FluentPlayer-v1.8.0.apk", "https://example.com/fp.apk", 21_500_000L),
        )
        val best = GitHubUpdateManager.selectBestApkAsset(assets)
        assertNotNull(best)
        assertEquals("FluentPlayer-v1.8.0.apk", best?.name)

        val withRelease = assets + GitHubReleaseAsset("app-release.apk", "https://example.com/rel.apk", 18_000_000L)
        assertEquals("app-release.apk", GitHubUpdateManager.selectBestApkAsset(withRelease)?.name)
        assertNull(GitHubUpdateManager.selectBestApkAsset(listOf(assets[0], assets[1])))
    }

    @Test
    fun parseGitHubReleaseJson_parsesFieldsAndBestApk() {
        val raw = """
            {
              "tag_name": "v1.9.0",
              "name": "Fluent 音乐 v1.9.0",
              "body": "新增功能说明",
              "html_url": "https://github.com/StoVanil/fluent-player/releases/tag/v1.9.0",
              "published_at": "2026-12-20T06:00:00Z",
              "prerelease": false,
              "draft": false,
              "assets": [
                {
                  "name": "FluentPlayer-v1.9.0.apk",
                  "browser_download_url": "https://github.com/StoVanil/fluent-player/releases/download/v1.9.0/FluentPlayer-v1.9.0.apk",
                  "size": 21800000
                }
              ]
            }
        """.trimIndent()
        val info = GitHubUpdateManager.parseGitHubReleaseJson(raw)
        assertNotNull(info)
        assertEquals("v1.9.0", info?.tagName)
        assertEquals("1.9.0", info?.versionName)
        assertEquals("Fluent 音乐 v1.9.0", info?.releaseName)
        assertEquals("新增功能说明", info?.body)
        assertEquals("FluentPlayer-v1.9.0.apk", info?.apkName)
        assertEquals(21_800_000L, info?.apkSizeBytes)
        assertEquals(false, info?.isPrerelease)
    }

    @Test
    fun parseGitHubReleaseListJson_skipsDrafts() {
        val raw = """
            [
              {
                "tag_name": "v2.0.0-draft",
                "draft": true,
                "prerelease": true,
                "assets": []
              },
              {
                "tag_name": "v1.9.0-beta.1",
                "name": "Beta 1",
                "draft": false,
                "prerelease": true,
                "assets": []
              }
            ]
        """.trimIndent()
        val info = GitHubUpdateManager.parseGitHubReleaseListJson(raw)
        assertNotNull(info)
        assertEquals("v1.9.0-beta.1", info?.tagName)
        assertEquals("1.9.0-beta.1", info?.versionName)
        assertEquals(true, info?.isPrerelease)
    }

    @Test
    fun buildDownloadUrl_appliesMirrorPrefixCorrectly() {
        val url = "https://github.com/StoVanil/fluent-player/releases/download/v1.8.0/FluentPlayer-v1.8.0.apk"
        assertEquals(url, GitHubUpdateManager.buildDownloadUrl(url, GitHubMirrorPreset.DIRECT, ""))
        assertEquals(
            "https://ghfast.top/$url",
            GitHubUpdateManager.buildDownloadUrl(url, GitHubMirrorPreset.GH_FAST, ""),
        )
        assertEquals(
            "https://ghproxy.net/$url",
            GitHubUpdateManager.buildDownloadUrl(url, GitHubMirrorPreset.GH_PROXY_NET, ""),
        )
        assertEquals(
            "https://mirror.example.com/$url",
            GitHubUpdateManager.buildDownloadUrl(url, GitHubMirrorPreset.CUSTOM, "https://mirror.example.com"),
        )
        val nonGithub = "https://cdn.example.com/app.apk"
        assertEquals(nonGithub, GitHubUpdateManager.buildDownloadUrl(nonGithub, GitHubMirrorPreset.GH_FAST, ""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildDownloadUrl_rejectsHttpCustomMirror() {
        val url = "https://github.com/StoVanil/fluent-player/releases/download/v1.12.0/FluentPlayer-v1.12.0.apk"
        GitHubUpdateManager.buildDownloadUrl(url, GitHubMirrorPreset.CUSTOM, "http://insecure.mirror.example.com")
    }

    @Test
    fun validateUpdateUrl_enforcesHttpsAndWhitelist() {
        assertTrue(GitHubUpdateManager.validateUpdateUrl("https://github.com/StoVanil/fluent-player/releases").isSuccess)
        assertTrue(GitHubUpdateManager.validateUpdateUrl("https://objects.githubusercontent.com/file.apk").isSuccess)
        assertTrue(GitHubUpdateManager.validateUpdateUrl("http://github.com/file.apk").isFailure)
        assertTrue(GitHubUpdateManager.validateUpdateUrl("https://evil.example.com/file.apk").isFailure)
        assertTrue(
            GitHubUpdateManager.validateUpdateUrl(
                "https://custom-mirror.example.com/file.apk",
                extraAllowedHosts = setOf("custom-mirror.example.com"),
            ).isSuccess,
        )
    }

    @Test
    fun extractExpectedSha256_parsesReleaseBodyFormats() {
        val hash = "280b9e5fd23f3814d49f58178e68819f9c994fbc629becc3795da7b6d3da350b"
        val body1 = "## Checksum\n- SHA-256: `$hash`\n"
        assertEquals(hash, GitHubUpdateManager.extractExpectedSha256(body1, "FluentPlayer-v1.12.0.apk"))

        val body2 = "SHA256: ${hash.uppercase()}"
        assertEquals(hash, GitHubUpdateManager.extractExpectedSha256(body2))

        val body3 = "$hash  FluentPlayer-v1.12.0.apk"
        assertEquals(hash, GitHubUpdateManager.extractExpectedSha256(body3, "FluentPlayer-v1.12.0.apk"))

        assertNull(GitHubUpdateManager.extractExpectedSha256("no checksum here"))
    }
}
