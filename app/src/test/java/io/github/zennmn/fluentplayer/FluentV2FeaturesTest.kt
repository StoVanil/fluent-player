package io.github.zennmn.fluentplayer

import io.github.zennmn.fluentplayer.core.OnlineLyricSource
import io.github.zennmn.fluentplayer.core.PlaybackQueueState
import io.github.zennmn.fluentplayer.core.RepeatMode
import io.github.zennmn.fluentplayer.core.TrackItem
import io.github.zennmn.fluentplayer.core.deserializeLyricSourcePriority
import io.github.zennmn.fluentplayer.core.normalizeLyricSourcePriority
import io.github.zennmn.fluentplayer.core.serializeLyricSourcePriority
import io.github.zennmn.fluentplayer.ui.components.CurveDemoEasing
import io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundConfig
import io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundMode
import io.github.zennmn.fluentplayer.ui.components.parsePlayerBackgroundMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FluentV2FeaturesTest {

    private fun sampleQueue(count: Int): PlaybackQueueState {
        val items = (0 until count).map { i ->
            TrackItem(id = "t$i", uriString = "content://song/$i")
        }
        return PlaybackQueueState(items = items, currentIndex = 0, repeatMode = RepeatMode.LIST)
    }

    @Test
    fun shufflePeekMatchesAdvanceAndRetreatDeterministically() {
        var q = sampleQueue(10).cycleRepeatMode(Random(42)) // LIST -> ONE
        q = q.cycleRepeatMode(Random(42)) // ONE -> SHUFFLE
        assertEquals(RepeatMode.SHUFFLE, q.repeatMode)
        assertEquals(10, q.shuffleOrder.toSet().size)
        assertEquals(0, q.shuffleOrder[q.shufflePos])

        val visited = mutableListOf(q.currentIndex)
        repeat(9) {
            val expectedNext = q.peekNextIndex(autoAdvance = false)
            val expectedNext2 = q.peekNextIndex(autoAdvance = false)
            assertEquals("peekNextIndex must be stable", expectedNext, expectedNext2)
            q = q.advanceToNext(autoAdvance = false)
            assertEquals("advanceToNext must match peekNextIndex", expectedNext, q.currentIndex)
            visited.add(q.currentIndex)
        }
        assertEquals("all tracks visited once before wrapping", 10, visited.toSet().size)

        val expectedPrev = q.peekPreviousIndex()
        q = q.retreatToPrevious()
        assertEquals("retreatToPrevious must match peekPreviousIndex", expectedPrev, q.currentIndex)
    }

    @Test
    fun shuffleOrderStaysValidAfterMutations() {
        var q = sampleQueue(5).cycleRepeatMode(Random(7)).cycleRepeatMode(Random(7))
        q = q.removeTrack("t2")
        assertEquals(4, q.items.size)
        assertEquals(4, q.shuffleOrder.toSet().size)
        assertTrue(q.shuffleOrder.all { it in q.items.indices })

        val next = q.peekNextIndex(autoAdvance = false)
        q = q.advanceToNext(autoAdvance = false)
        assertEquals(next, q.currentIndex)

        q = q.insertNext(TrackItem(id = "t99", uriString = "content://song/99"))
        assertEquals("t99", q.items[q.peekNextIndex(autoAdvance = false)].id)
    }

    @Test
    fun briskSpringEasingHasVisibleEndOvershoot() {
        var maxVal = 0f
        for (step in 0..100) {
            val f = step / 100f
            val v = CurveDemoEasing.SpringBrisk.transform(f)
            if (v > maxVal) maxVal = v
        }
        assertTrue("SpringBrisk should overshoot > 1.03, got $maxVal", maxVal > 1.03f)
        assertEquals(0f, CurveDemoEasing.SpringBrisk.transform(0f), 1e-4f)
        assertEquals(1f, CurveDemoEasing.SpringBrisk.transform(1f), 1e-4f)
    }

    @Test
    fun playerBackgroundModesParseCleanly() {
        assertEquals(PlayerBackgroundMode.HYPER_FLUID, parsePlayerBackgroundMode(null))
        assertEquals(PlayerBackgroundMode.HYPER_FLUID, parsePlayerBackgroundMode("unknown"))
        assertEquals(PlayerBackgroundMode.COVER_BLUR, parsePlayerBackgroundMode("cover_blur"))
        assertEquals(PlayerBackgroundMode.APPLE_MESH, parsePlayerBackgroundMode("apple_mesh"))

        val def = PlayerBackgroundConfig()
        assertEquals(PlayerBackgroundMode.HYPER_FLUID, def.mode)
        assertTrue(def.appleMeshSubdivision in 2..12)
    }

    @Test
    fun lyricPriorityOrderRoundTripsCustomRanking() {
        val custom = listOf(OnlineLyricSource.QQ, OnlineLyricSource.LRCLIB, OnlineLyricSource.NETEASE, OnlineLyricSource.AMLL)
        val serialized = serializeLyricSourcePriority(custom)
        val restored = deserializeLyricSourcePriority(serialized)
        assertEquals(custom, restored)
        assertEquals(4, normalizeLyricSourcePriority(listOf(OnlineLyricSource.AUTO, OnlineLyricSource.QQ)).size)
        assertEquals(OnlineLyricSource.QQ, normalizeLyricSourcePriority(listOf(OnlineLyricSource.AUTO, OnlineLyricSource.QQ)).first())
    }
}
