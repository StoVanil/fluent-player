package io.github.zennmn.fluentplayer.core.ncm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NcmPlaylistAndPrefetchTest {
    @Test
    fun chunkTrackIdsForDetail_splits1250TracksPreservingOrder() {
        val ids = (1L..1250L).toList()
        val chunks = chunkTrackIdsForDetail(ids, firstChunkSize = 200, batchSize = 400)
        assertEquals(listOf(200, 400, 400, 250), chunks.map { it.size })
        assertEquals(ids, chunks.flatten())
    }

    @Test
    fun chunkTrackIdsForDetail_deduplicatesAndHandlesSmallLists() {
        val ids = listOf(10L, 20L, 10L, 30L, 20L, 40L)
        val chunks = chunkTrackIdsForDetail(ids, firstChunkSize = 200, batchSize = 400)
        assertEquals(1, chunks.size)
        assertEquals(listOf(10L, 20L, 30L, 40L), chunks.first())
        assertEquals(emptyList<List<Long>>(), chunkTrackIdsForDetail(emptyList()))
    }

    @Test
    fun urlPrefetchCache_respectsTtlScopeQualityAndInvalidation() {
        val cache = NcmUrlPrefetchCache(maxEntries = 2, defaultTtlMs = 10_000L)
        val url = NcmSongUrl(url = "https://example.com/1.mp3", bitrateBps = 320_000L, type = "MP3")

        cache.put(1L, NcmAudioQuality.EXHIGH, "primary:100", url, nowMs = 1_000L)
        assertNotNull(cache.getValid(1L, NcmAudioQuality.EXHIGH, "primary:100", nowMs = 5_000L))
        // Different quality or account scope must miss
        assertNull(cache.getValid(1L, NcmAudioQuality.LOSSLESS, "primary:100", nowMs = 5_000L))
        assertNull(cache.getValid(1L, NcmAudioQuality.EXHIGH, "vip:200", nowMs = 5_000L))
        // Expired entry must miss
        assertNull(cache.getValid(1L, NcmAudioQuality.EXHIGH, "primary:100", nowMs = 12_000L))

        // Invalidation clears matching songId across scopes
        cache.put(2L, NcmAudioQuality.EXHIGH, "anon", url, nowMs = 20_000L)
        assertNotNull(cache.getValid(2L, NcmAudioQuality.EXHIGH, "anon", nowMs = 21_000L))
        cache.invalidate(2L)
        assertNull(cache.getValid(2L, NcmAudioQuality.EXHIGH, "anon", nowMs = 21_000L))

        // Bounded LRU eviction
        cache.put(10L, NcmAudioQuality.STANDARD, "anon", url, nowMs = 30_000L)
        cache.put(11L, NcmAudioQuality.STANDARD, "anon", url, nowMs = 30_000L)
        cache.put(12L, NcmAudioQuality.STANDARD, "anon", url, nowMs = 30_000L)
        assertNull(cache.getValid(10L, NcmAudioQuality.STANDARD, "anon", nowMs = 30_500L))
        assertNotNull(cache.getValid(11L, NcmAudioQuality.STANDARD, "anon", nowMs = 30_500L))
        assertNotNull(cache.getValid(12L, NcmAudioQuality.STANDARD, "anon", nowMs = 30_500L))
    }
}
