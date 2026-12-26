package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackStateStoreTest {
    private fun track(i: Int) = TrackItem(
        id = "t-$i",
        uriString = "ncm://$i",
        ncmSongId = i.toLong(),
        metadata = AudioMetadata(title = "Song $i", artist = "Artist"),
    )

    @Test
    fun trimQueueForPersistence_preservesSmallQueue() {
        val items = (0 until 25).map { track(it) }
        val q = PlaybackQueueState(items = items, currentIndex = 12)
        val (trimmed, newIdx) = trimQueueForPersistence(q, maxTracks = 200)
        assertEquals(25, trimmed.size)
        assertEquals(12, newIdx)
        assertEquals("t-12", trimmed[newIdx].id)
    }

    @Test
    fun trimQueueForPersistence_centersAroundActiveTrackForLargeQueue() {
        val items = (0 until 500).map { track(it) }
        val q = PlaybackQueueState(items = items, currentIndex = 310)
        val (trimmed, newIdx) = trimQueueForPersistence(q, maxTracks = 200)
        assertEquals(200, trimmed.size)
        assertEquals("t-310", trimmed[newIdx].id)

        val endQ = PlaybackQueueState(items = items, currentIndex = 495)
        val (endTrimmed, endIdx) = trimQueueForPersistence(endQ, maxTracks = 200)
        assertEquals(200, endTrimmed.size)
        assertEquals("t-495", endTrimmed[endIdx].id)
    }

    @Test
    fun trimQueueForPersistence_preservesThousandTrackPlaylistByDefault() {
        val items = (0 until 1200).map { track(it) }
        val q = PlaybackQueueState(items = items, currentIndex = 845)
        val (trimmed, newIdx) = trimQueueForPersistence(q)
        assertEquals(1200, trimmed.size)
        assertEquals(845, newIdx)
        assertEquals("t-845", trimmed[newIdx].id)
    }
}
