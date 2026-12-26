package io.github.zennmn.fluentplayer.core

import io.github.zennmn.lyrickt.LyricBlendMode
import io.github.zennmn.lyrickt.argbWithAlpha
import io.github.zennmn.lyrickt.computeLyricBlendColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricColorBlendTest {
    private val sampleSeed = 0xFF9E2B6E.toInt()

    @Test
    fun fromId_fallsBackToMeiloxPlus() {
        assertEquals(LyricBlendMode.MEILOX_PLUS, LyricBlendMode.fromId(null))
        assertEquals(LyricBlendMode.MEILOX_PLUS, LyricBlendMode.fromId("unknown"))
        assertEquals(LyricBlendMode.OFF, LyricBlendMode.fromId("off"))
        assertEquals(LyricBlendMode.SCREEN_SOFT, LyricBlendMode.fromId("screen"))
        assertEquals(LyricBlendMode.COVER_TINT, LyricBlendMode.fromId("tint"))
    }

    @Test
    fun offMode_usesPureWhiteWithoutOpticalBlend() {
        val c = computeLyricBlendColors(LyricBlendMode.OFF, sampleSeed, 0.35f)
        assertFalse(c.useOpticalLayerBlend)
        assertEquals(0xFFFFFFFF.toInt(), c.activeRgb)
        assertEquals(0xFFFFFFFF.toInt(), c.inactiveRgb)
        assertEquals(0xFFFFFFFF.toInt(), c.annotationRgb)
        assertEquals(0xFFFFFFFF.toInt(), c.glowRgb)
        assertEquals(1f, c.activeAlphaScale, 0.0001f)
        assertEquals(1f, c.inactiveAlphaScale, 0.0001f)
    }

    @Test
    fun meiloxPlusAndScreen_enableOpticalLayerAndAdaptOpacity() {
        val darkPlus = computeLyricBlendColors(LyricBlendMode.MEILOX_PLUS, sampleSeed, 0.12f)
        val brightPlus = computeLyricBlendColors(LyricBlendMode.MEILOX_PLUS, sampleSeed, 0.85f)
        assertTrue(darkPlus.useOpticalLayerBlend)
        assertTrue(brightPlus.useOpticalLayerBlend)
        assertTrue(darkPlus.activeAlphaScale > brightPlus.activeAlphaScale)
        assertTrue(darkPlus.inactiveAlphaScale > brightPlus.inactiveAlphaScale)
        // Highlight should be brighter than inactive tint
        val activeR = (darkPlus.activeRgb ushr 16) and 0xFF
        val inactiveR = (darkPlus.inactiveRgb ushr 16) and 0xFF
        assertTrue(activeR > inactiveR)

        val screen = computeLyricBlendColors(LyricBlendMode.SCREEN_SOFT, sampleSeed, 0.3f)
        assertTrue(screen.useOpticalLayerBlend)
    }

    @Test
    fun coverTint_keepsStandardCompositingWithStrongerSeedColor() {
        val tint = computeLyricBlendColors(LyricBlendMode.COVER_TINT, sampleSeed, 0.25f)
        assertFalse(tint.useOpticalLayerBlend)
        val activeB = tint.activeRgb and 0xFF
        val inactiveB = tint.inactiveRgb and 0xFF
        // Seed is purplish (B=0x6E < 0xFF), so stronger tint has lower B than softer inactive tint
        assertTrue(activeB < inactiveB)
        assertEquals(0x809E2B6E.toInt(), argbWithAlpha(sampleSeed, 0x80))
    }
}
