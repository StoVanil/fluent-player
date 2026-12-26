package io.github.zennmn.fluentplayer.core.source

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSourceAndScriptTest {

    @Test
    fun registry_filtersCapabilitiesAndFallsBackPastTrialClip() = runBlocking {
        val trialSource = object : MusicSource {
            override val id = "trial"
            override val displayName = "TrialSource"
            override val capabilities = setOf(SourceCapability.PLAYBACK_RESOLVE)
            override suspend fun resolvePlaybackUrl(track: SourceTrack, qualityLevel: String) =
                Result.success(
                    ResolvedAudioStream(
                        url = "https://cdn.example.com/trial.mp3",
                        sourceId = id,
                        durationMs = 30_000L, // VIP 30s preview clip
                    ),
                )
        }
        val fullSource = object : MusicSource {
            override val id = "full"
            override val displayName = "FullSource"
            override val capabilities = setOf(SourceCapability.PLAYBACK_RESOLVE, SourceCapability.LYRICS)
            override suspend fun resolvePlaybackUrl(track: SourceTrack, qualityLevel: String) =
                Result.success(
                    ResolvedAudioStream(
                        url = "https://cdn.example.com/full.mp3",
                        sourceId = id,
                        durationMs = 210_000L,
                    ),
                )
        }
        val registry = MusicSourceRegistry(listOf(trialSource, fullSource))
        assertFalse(registry.supports("trial", SourceCapability.SEARCH))
        assertTrue(registry.supports("full", SourceCapability.LYRICS))

        val track = SourceTrack(
            sourceId = "trial",
            remoteId = "1001",
            title = "Test",
            artist = "Artist",
            durationMs = 210_000L,
        )
        val res = registry.resolvePlaybackWithFallback(track, "exhigh", expectedDurationMs = 210_000L)
        assertTrue(res.isSuccess)
        assertEquals("full", res.getOrThrow().sourceId)
        assertEquals("https://cdn.example.com/full.mp3", res.getOrThrow().url)
    }

    @Test
    fun validateResolvedAudioDuration_rejectsShortPreviewAndMismatch() {
        assertFalse(validateResolvedAudioDuration(30_000L, 200_000L))
        assertFalse(validateResolvedAudioDuration(100_000L, 220_000L))
        assertTrue(validateResolvedAudioDuration(205_000L, 210_000L))
        assertTrue(validateResolvedAudioDuration(0L, 210_000L))
    }

    @Test
    fun scriptSecurity_validatesSha256FormatAndDomainWhitelist() {
        val code = """
            module.exports = {
                async getMediaSource(song, q) {
                    return { url: "https://api.music.example.com/play" };
                }
            };
        """.trimIndent()
        val sha = ScriptSourceSecurity.computeSha256(code)
        val record = ScriptSourceRecord(
            id = "s1",
            name = "Demo",
            format = ScriptSourceSecurity.detectFormat(code),
            code = code,
            sha256 = sha,
            allowedDomains = ScriptSourceSecurity.extractDeclaredDomains(code),
        )
        assertEquals(ScriptSourceFormat.MUSICFREE_CJS, record.format)
        assertTrue(ScriptSourceSecurity.verifyScriptIntegrity(record))
        assertFalse(ScriptSourceSecurity.verifyScriptIntegrity(record.copy(code = code + "\n// tampered")))
        assertEquals(listOf("api.music.example.com"), record.allowedDomains)

        assertTrue(ScriptSourceSecurity.validateScriptRequestUrl("https://api.music.example.com/v1", record.allowedDomains).isSuccess)
        assertTrue(ScriptSourceSecurity.validateScriptRequestUrl("https://sub.api.music.example.com/v1", record.allowedDomains).isSuccess)
        assertTrue(ScriptSourceSecurity.validateScriptRequestUrl("http://api.music.example.com/v1", record.allowedDomains).isFailure)
        assertTrue(ScriptSourceSecurity.validateScriptRequestUrl("https://192.168.1.1/v1", record.allowedDomains).isFailure)
        assertTrue(ScriptSourceSecurity.validateScriptRequestUrl("https://evil.example.org/v1", record.allowedDomains).isFailure)
    }
}
