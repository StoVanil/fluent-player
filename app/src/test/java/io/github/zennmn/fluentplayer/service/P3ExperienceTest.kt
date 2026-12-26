package io.github.zennmn.fluentplayer.service

import io.github.zennmn.fluentplayer.core.AudioMetadata
import io.github.zennmn.fluentplayer.core.TrackItem
import io.github.zennmn.fluentplayer.core.dsp.ViperDspConfig
import io.github.zennmn.fluentplayer.core.dsp.ViperPcmProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class P3ExperienceTest {

    @Test
    fun statusBarLyricBridge_buildsExpectedProtocolPayloadsAndDeduplicates() {
        val dedup = LyricDispatchDeduplicator()
        assertTrue(dedup.shouldDispatch("Hello world", true))
        assertFalse(dedup.shouldDispatch("Hello world", true))
        assertTrue(dedup.shouldDispatch("Hello world", false))
        dedup.reset()
        assertTrue(dedup.shouldDispatch("Hello world", false))

        val colorOs = StatusBarLyricBridge.buildColorOsExtras("io.github.zennmn.fluentplayer", "Line", "译文", true)
        assertEquals("Line", colorOs["lyric"])
        assertEquals("译文", colorOs["translation"])
        assertEquals(true, colorOs["is_playing"])

        val superLyric = StatusBarLyricBridge.buildSuperLyricExtras("io.github.zennmn.fluentplayer", "Line", 120L, false)
        assertEquals("", superLyric["lyric"])
        assertEquals(true, superLyric["isStop"])
        assertEquals(120L, superLyric["delay"])

        val lyricon = StatusBarLyricBridge.buildLyriconExtras("io.github.zennmn.fluentplayer", "Line", "Trans", 5000L, 180000L, true)
        assertEquals("Line", lyricon["lyric_text"])
        assertEquals("Trans", lyricon["translation"])
        assertEquals(5000L, lyricon["position_ms"])
        assertEquals(180000L, lyricon["duration_ms"])
    }

    @Test
    fun automotiveBrowseTree_exposesFoldersAndResolvesTracks() {
        val qTrack = TrackItem(id = "q1", uriString = "content://q/1", metadata = AudioMetadata(title = "Queue Song", artist = "QA"))
        val lTrack = TrackItem(id = "l1", uriString = "content://l/1", metadata = AudioMetadata(title = "Local Song", artist = "LA"))
        val fTrack = TrackItem(id = "f1", uriString = "content://f/1", metadata = AudioMetadata(title = "Fav Song", artist = "FA"))

        val rootChildren = AutomotiveBrowseTree.childrenOf(
            AutomotiveBrowseTree.ROOT_ID,
            listOf(qTrack),
            listOf(lTrack),
            listOf(fTrack),
        )
        assertEquals(3, rootChildren.size)
        assertEquals(
            listOf(AutomotiveBrowseTree.NODE_QUEUE, AutomotiveBrowseTree.NODE_LOCAL, AutomotiveBrowseTree.NODE_FAVORITES),
            rootChildren.map { it.mediaId },
        )
        assertTrue(rootChildren.all { it.isBrowsable && !it.isPlayable })

        val favItems = AutomotiveBrowseTree.childrenOf(
            AutomotiveBrowseTree.NODE_FAVORITES,
            listOf(qTrack),
            listOf(lTrack),
            listOf(fTrack),
        )
        assertEquals(1, favItems.size)
        assertEquals("Fav Song", favItems.first().title)
        assertTrue(favItems.first().isPlayable)

        assertNotNull(AutomotiveBrowseTree.findItem("l1", listOf(qTrack), listOf(lTrack), listOf(fTrack)))
        assertNull(AutomotiveBrowseTree.findItem("missing", listOf(qTrack), listOf(lTrack), listOf(fTrack)))
    }

    @Test
    fun viperPcmProcessor_handlesExtremeEdgeInputsSafely() {
        val dsp = ViperPcmProcessor()
        dsp.configure(48_000, 1)
        dsp.updateConfig(
            ViperDspConfig(
                masterEnabled = true,
                eqEnabled = true,
                eqBandsDb = List(10) { 12f },
                bassEnabled = true,
                bassGainDb = 18f,
                clarityEnabled = true,
                clarityGainDb = 14f,
                outputGainDb = 6f,
                limiterEnabled = false,
            ),
        )
        val l = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 10.0f, -10.0f, 0f)
        val r = l.copyOf()
        // Zero-frame no-op must never throw
        dsp.processStereoBlock(l, r, 0)
        // Extreme values must stay finite and bounded
        dsp.processStereoBlock(l, r, l.size)
        for (i in l.indices) {
            assertTrue("Left[$i] not finite: ${l[i]}", l[i].isFinite())
            assertTrue("Left[$i] out of bounds: ${l[i]}", kotlin.math.abs(l[i]) <= 1.0f)
            assertTrue("Right[$i] not finite: ${r[i]}", r[i].isFinite())
            assertTrue("Right[$i] out of bounds: ${r[i]}", kotlin.math.abs(r[i]) <= 1.0f)
        }
    }
}
