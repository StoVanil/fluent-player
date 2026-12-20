package io.github.zennmn.fluentplayer.core

import io.github.zennmn.lyrickt.computeLyricEdgeBlurDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricEdgeBlurTest {
    @Test
    fun centeredRowHasZeroEdgeBlur() {
        val blur = computeLyricEdgeBlurDp(
            childTop = 300f,
            childBottom = 360f,
            visibleTop = 100f,
            topFadeEnd = 180f,
            bottomFadeStart = 700f,
            visibleBottom = 800f,
        )
        assertEquals(0f, blur, 1e-4f)
    }

    @Test
    fun topEdgeBlurIncreasesMonotonicallyTowardVisibleTop() {
        val outside = computeLyricEdgeBlurDp(185f, 235f, 100f, 180f, 700f, 800f)
        val shallow = computeLyricEdgeBlurDp(150f, 200f, 100f, 180f, 700f, 800f)
        val deep = computeLyricEdgeBlurDp(110f, 160f, 100f, 180f, 700f, 800f)
        val pastEdge = computeLyricEdgeBlurDp(40f, 90f, 100f, 180f, 700f, 800f, maxEdgeBlurDp = 5.5f)

        assertEquals(0f, outside, 1e-4f)
        assertTrue(shallow > 0f)
        assertTrue(deep > shallow)
        assertEquals(5.5f, pastEdge, 1e-4f)
    }

    @Test
    fun bottomEdgeBlurIncreasesMonotonicallyTowardVisibleBottom() {
        val outside = computeLyricEdgeBlurDp(640f, 695f, 100f, 180f, 700f, 800f)
        val shallow = computeLyricEdgeBlurDp(680f, 730f, 100f, 180f, 700f, 800f)
        val deep = computeLyricEdgeBlurDp(730f, 780f, 100f, 180f, 700f, 800f)
        val pastEdge = computeLyricEdgeBlurDp(810f, 870f, 100f, 180f, 700f, 800f, maxEdgeBlurDp = 5.5f)

        assertEquals(0f, outside, 1e-4f)
        assertTrue(shallow > 0f)
        assertTrue(deep > shallow)
        assertEquals(5.5f, pastEdge, 1e-4f)
    }

    @Test
    fun degenerateViewportReturnsZero() {
        val blur = computeLyricEdgeBlurDp(
            childTop = 100f,
            childBottom = 150f,
            visibleTop = 400f,
            topFadeEnd = 450f,
            bottomFadeStart = 350f,
            visibleBottom = 400f,
        )
        assertEquals(0f, blur, 1e-4f)
    }
}
