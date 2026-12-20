package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueAndStatsTest {

    private fun track(id: String, artist: String = "Artist", ncmId: Long? = null): TrackItem =
        TrackItem(
            id = id,
            uriString = "content://$id",
            ncmSongId = ncmId,
            metadata = AudioMetadata(title = "Title $id", artist = artist),
        )

    @Test
    fun queueEditing_preservesCurrentTrackDuringMoves() {
        val base = PlaybackQueueState(
            items = listOf(track("a"), track("b"), track("c"), track("d")),
            currentIndex = 1, // "b"
        )
        // Move "d" (3) -> index 0; "b" shifts from 1 -> 2
        val moved = base.moveTrack(3, 0)
        assertEquals(listOf("d", "a", "b", "c"), moved.items.map { it.id })
        assertEquals("b", moved.currentTrack?.id)
        assertEquals(2, moved.currentIndex)

        // Move "d" to next after "b"
        val toNext = moved.moveTrackToNext("d")
        assertEquals(listOf("a", "b", "d", "c"), toNext.items.map { it.id })
        assertEquals("b", toNext.currentTrack?.id)

        // Insert new track "e" next after "b"
        val inserted = toNext.insertNext(track("e"))
        assertEquals(listOf("a", "b", "e", "d", "c"), inserted.items.map { it.id })
        assertEquals("b", inserted.currentTrack?.id)

        // Shuffle upcoming keeps prefix 0..currentIndex untouched
        val shuffled = inserted.shuffleUpcoming(Random(42))
        assertEquals(listOf("a", "b"), shuffled.items.take(2).map { it.id })
        assertEquals(setOf("e", "d", "c"), shuffled.items.drop(2).map { it.id }.toSet())
        assertEquals("b", shuffled.currentTrack?.id)

        // Clear except current leaves only "b"
        val cleared = shuffled.clearExceptCurrent()
        assertEquals(listOf("b"), cleared.items.map { it.id })
        assertEquals(0, cleared.currentIndex)
    }

    @Test
    fun customActions_titleRightNormalizesAndCapsAtThree() {
        val res = PlayerCustomActions.normalizeTitleRightActions(
            listOf(
                PlayerActionButton.FAVORITE,
                PlayerActionButton.FAVORITE,
                PlayerActionButton.COMMENTS,
                PlayerActionButton.SONG_WIKI,
                PlayerActionButton.DOWNLOAD,
            ),
        )
        assertEquals(
            listOf(PlayerActionButton.FAVORITE, PlayerActionButton.COMMENTS, PlayerActionButton.SONG_WIKI),
            res,
        )
        assertTrue(PlayerCustomActions.normalizeTitleRightActions(emptyList()).isEmpty())
    }

    @Test
    fun listeningStatsAggregator_aggregatesAndRoundTripsJson() {
        val agg = ListeningStatsAggregator()
        val t1 = track("1", artist = "Aimer / EGOIST", ncmId = 1001L)
        val t2 = track("2", artist = "Yorushika", ncmId = 1002L)
        agg.recordTrackPlayStart(t1, nowMs = 1_760_000_000_000L)
        agg.recordListenTick(t1, deltaMs = 5_000L, nowMs = 1_760_000_005_000L)
        agg.recordListenTick(t1, deltaMs = 10_000L, nowMs = 1_760_000_015_000L)
        agg.recordTrackPlayStart(t2, nowMs = 1_760_000_020_000L)
        agg.recordListenTick(t2, deltaMs = 3_000L, nowMs = 1_760_000_023_000L)

        val encoded = agg.toJsonString()
        val restored = ListeningStatsAggregator()
        restored.loadFromJsonString(encoded)
        val snap = restored.snapshot()

        assertEquals(2, snap.totalPlayCount)
        assertEquals(18_000L, snap.totalDurationMs)
        assertEquals("Title 1", snap.topTracks.first().title)
        assertEquals("Aimer", snap.topArtists.first().artist)
        assertEquals(1, snap.dailyStats.size)
    }
}
