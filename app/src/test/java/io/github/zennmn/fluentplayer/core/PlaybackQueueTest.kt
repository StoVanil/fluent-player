package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackQueueTest {

    private fun track(id: String, title: String, artist: String = "Artist", album: String = "Album"): TrackItem =
        TrackItem(
            id = id,
            uriString = "content://media/$id",
            metadata = AudioMetadata(title = title, artist = artist, album = album, fileName = "$title.flac"),
        )

    @Test
    fun addsUniqueTracksAndSelectsFirstWhenEmpty() {
        val state = PlaybackQueueState()
            .addTracks(listOf(track("1", "A"), track("2", "B"), track("1", "A dup")))
        assertEquals(2, state.items.size)
        assertEquals(0, state.currentIndex)
        assertEquals("1", state.currentTrack?.id)
    }

    @Test
    fun removesTracksWhileMaintainingCurrentIndex() {
        val initial = PlaybackQueueState()
            .addTracks(listOf(track("1", "A"), track("2", "B"), track("3", "C")))
            .selectTrack("2")

        val afterRemoveBefore = initial.removeTrack("1")
        assertEquals(0, afterRemoveBefore.currentIndex)
        assertEquals("2", afterRemoveBefore.currentTrack?.id)

        val afterRemoveCurrent = afterRemoveBefore.removeTrack("2")
        assertEquals(0, afterRemoveCurrent.currentIndex)
        assertEquals("3", afterRemoveCurrent.currentTrack?.id)

        val afterRemoveLast = afterRemoveCurrent.removeTrack("3")
        assertEquals(-1, afterRemoveLast.currentIndex)
        assertNull(afterRemoveLast.currentTrack)
    }

    @Test
    fun handlesRepeatAndShuffleNavigation() {
        val list = PlaybackQueueState()
            .addTracks(listOf(track("1", "A"), track("2", "B"), track("3", "C")))
            .selectTrack("3")
        assertEquals(0, list.nextIndex(autoAdvance = true))
        assertEquals(1, list.previousIndex())

        val repeatOne = list.cycleRepeatMode()
        assertEquals(RepeatMode.ONE, repeatOne.repeatMode)
        assertEquals(2, repeatOne.nextIndex(autoAdvance = true))
        assertEquals(0, repeatOne.nextIndex(autoAdvance = false))

        val shuffle = repeatOne.cycleRepeatMode()
        assertEquals(RepeatMode.SHUFFLE, shuffle.repeatMode)
        val picked = shuffle.nextIndex(autoAdvance = true, randomInt = { 0 })
        assertNotEquals(2, picked)
    }

    @Test
    fun filtersByTitleArtistAndAlbumCaseInsensitive() {
        val state = PlaybackQueueState().addTracks(
            listOf(
                track("1", "Morning Light", "Zenn", "Daybreak"),
                track("2", "Night Breeze", "Yukonga", "HyperOS"),
            ),
        )
        assertEquals(1, state.filter("breeze").size)
        assertEquals("2", state.filter("yukonga").first().id)
        assertEquals("1", state.filter("DAYBREAK").first().id)
        assertEquals(2, state.filter("   ").size)
    }
}
