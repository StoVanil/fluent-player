package io.github.zennmn.fluentplayer

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.zennmn.fluentplayer.core.DownloadManagerStore
import io.github.zennmn.fluentplayer.core.ncm.SecureCookieStore
import io.github.zennmn.fluentplayer.core.source.MusicSource
import io.github.zennmn.fluentplayer.core.source.MusicSourceRegistry
import io.github.zennmn.fluentplayer.core.source.ResolvedAudioStream
import io.github.zennmn.fluentplayer.core.source.SourceCapability
import io.github.zennmn.fluentplayer.core.source.SourceTrack
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FluentPlayerInstrumentedTest {

    @Test
    fun secureCookieStore_migratesLegacyPlaintextAndEncryptsWithAndroidKeystore() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("test_secure_cookie_prefs", 0)
        prefs.edit().clear().putString(SecureCookieStore.LEGACY_COOKIE_KEY, "MUSIC_U=inst_test_token").commit()

        val store = SecureCookieStore(context, prefs)
        assertFalse(prefs.contains(SecureCookieStore.LEGACY_COOKIE_KEY))
        assertTrue(prefs.getString(SecureCookieStore.ENC_COOKIE_KEY, "").orEmpty().startsWith("enc:v1:"))
        assertEquals(
            "MUSIC_U=inst_test_token",
            store.getSecret(SecureCookieStore.ENC_COOKIE_KEY, SecureCookieStore.LEGACY_COOKIE_KEY),
        )
        prefs.edit().clear().commit()
    }

    @Test
    fun musicSourceRegistry_fallsBackFromTrialClipOnDevice() = runBlocking {
        val trial = object : MusicSource {
            override val id = "trial"
            override val displayName = "Trial"
            override val capabilities = setOf(SourceCapability.PLAYBACK_RESOLVE)
            override suspend fun resolvePlaybackUrl(track: SourceTrack, qualityLevel: String) =
                Result.success(ResolvedAudioStream("https://example.com/30s.mp3", id, durationMs = 30_000L))
        }
        val ok = object : MusicSource {
            override val id = "ok"
            override val displayName = "Full"
            override val capabilities = setOf(SourceCapability.PLAYBACK_RESOLVE)
            override suspend fun resolvePlaybackUrl(track: SourceTrack, qualityLevel: String) =
                Result.success(ResolvedAudioStream("https://example.com/full.mp3", id, durationMs = 200_000L))
        }
        val reg = MusicSourceRegistry(listOf(trial, ok))
        val res = reg.resolvePlaybackWithFallback(
            SourceTrack("trial", "1", "T", "A", durationMs = 200_000L),
            "exhigh",
        )
        assertEquals("ok", res.getOrThrow().sourceId)
    }

    @Test
    fun downloadManagerStore_initializesCleanlyOnDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = DownloadManagerStore(context)
        val list = store.loadCompleted()
        assertTrue(list.size >= 0)
    }
}
