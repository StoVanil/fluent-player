package io.github.zennmn.fluentplayer.core

import io.github.zennmn.fluentplayer.ui.components.buildMiuixFlowPreset
import io.github.zennmn.fluentplayer.ui.components.shouldAnimateSliderRewind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiuixFlowAndTransitionTest {
    @Test
    fun buildMiuixFlowPreset_producesValidBoundedChannels() {
        val configs = listOf(
            buildMiuixFlowPreset(isDark = false, isWide = false, followCoverColor = false, seedColorArgb = null),
            buildMiuixFlowPreset(isDark = true, isWide = false, followCoverColor = false, seedColorArgb = null),
            buildMiuixFlowPreset(isDark = false, isWide = true, followCoverColor = false, seedColorArgb = null),
            buildMiuixFlowPreset(isDark = true, isWide = true, followCoverColor = false, seedColorArgb = null),
            buildMiuixFlowPreset(isDark = false, isWide = false, followCoverColor = true, seedColorArgb = 0xFFE91E63.toInt()),
            buildMiuixFlowPreset(isDark = true, isWide = false, followCoverColor = true, seedColorArgb = 0xFF00BCD4.toInt()),
        )
        for (p in configs) {
            assertEquals(12, p.points.size)
            assertEquals(16, p.colors1.size)
            assertEquals(16, p.colors2.size)
            assertEquals(16, p.colors3.size)
            assertTrue(p.colors1.all { it in 0f..1f })
            assertTrue(p.colors2.all { it in 0f..1f })
            assertTrue(p.colors3.all { it in 0f..1f })
        }
    }

    @Test
    fun buildMiuixFlowPreset_followCoverGeneratesDistinctPalettes() {
        val warm = buildMiuixFlowPreset(isDark = true, isWide = false, followCoverColor = true, seedColorArgb = 0xFFFF5722.toInt())
        val cool = buildMiuixFlowPreset(isDark = true, isWide = false, followCoverColor = true, seedColorArgb = 0xFF2196F3.toInt())
        val diff = warm.colors1.indices.sumOf { kotlin.math.abs((warm.colors1[it] - cool.colors1[it]).toDouble()) }
        assertTrue(diff > 0.5)
    }

    @Test
    fun shouldAnimateSliderRewind_detectsTrackSwitchAndReplayOnly() {
        assertTrue(shouldAnimateSliderRewind(previousFraction = 0.65f, targetFraction = 0.0f, trackChanged = true))
        assertTrue(shouldAnimateSliderRewind(previousFraction = 0.05f, targetFraction = 0.0f, trackChanged = true))
        assertTrue(shouldAnimateSliderRewind(previousFraction = 0.92f, targetFraction = 0.01f, trackChanged = false))
        assertFalse(shouldAnimateSliderRewind(previousFraction = 0.30f, targetFraction = 0.31f, trackChanged = false))
        assertFalse(shouldAnimateSliderRewind(previousFraction = 0.50f, targetFraction = 0.48f, trackChanged = false))
        assertFalse(shouldAnimateSliderRewind(previousFraction = 0.01f, targetFraction = 0.0f, trackChanged = true))
    }
}
