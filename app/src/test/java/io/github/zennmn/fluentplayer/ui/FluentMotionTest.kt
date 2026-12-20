package io.github.zennmn.fluentplayer.ui

import io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin
import io.github.zennmn.fluentplayer.ui.components.CurveDemoEasing
import io.github.zennmn.fluentplayer.ui.components.FluentEasing
import io.github.zennmn.fluentplayer.ui.components.MotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.computeCardRevealDelayMs
import io.github.zennmn.fluentplayer.ui.components.computeCardRevealIntensity
import io.github.zennmn.fluentplayer.ui.components.computeImmersiveWhitePalette
import io.github.zennmn.fluentplayer.ui.components.computeVelocityRevealStartOffsetDp
import io.github.zennmn.fluentplayer.ui.components.profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FluentMotionTest {
    @Test
    fun topDown_cascadesByRowAndCaps() {
        assertEquals(0, computeCardRevealDelayMs(0, columns = 1, origin = CardRevealOrigin.TOP_DOWN))
        assertEquals(34, computeCardRevealDelayMs(1, columns = 1, origin = CardRevealOrigin.TOP_DOWN))
        assertEquals(340, computeCardRevealDelayMs(25, columns = 1, origin = CardRevealOrigin.TOP_DOWN))
        // Two-column TOP_DOWN animates same row together
        assertEquals(
            computeCardRevealDelayMs(0, columns = 2, origin = CardRevealOrigin.TOP_DOWN),
            computeCardRevealDelayMs(1, columns = 2, origin = CardRevealOrigin.TOP_DOWN),
        )
    }

    @Test
    fun topLeftAndTopRight_cascadeDiagonally() {
        val leftFirst = computeCardRevealDelayMs(0, columns = 2, origin = CardRevealOrigin.TOP_LEFT)
        val rightFirst = computeCardRevealDelayMs(1, columns = 2, origin = CardRevealOrigin.TOP_LEFT)
        assertEquals(0, leftFirst)
        assertTrue(rightFirst > leftFirst)

        val topRightAnchor = computeCardRevealDelayMs(1, columns = 2, origin = CardRevealOrigin.TOP_RIGHT)
        val topLeftDelayed = computeCardRevealDelayMs(0, columns = 2, origin = CardRevealOrigin.TOP_RIGHT)
        assertEquals(0, topRightAnchor)
        assertTrue(topLeftDelayed > topRightAnchor)

        assertEquals(380, computeCardRevealDelayMs(40, columns = 2, origin = CardRevealOrigin.TOP_LEFT))
        assertEquals(380, computeCardRevealDelayMs(40, columns = 2, origin = CardRevealOrigin.TOP_RIGHT))
    }

    @Test
    fun immersiveWhitePalette_scalesMonotonicallyWithLuminance() {
        val dark = computeImmersiveWhitePalette(0.05f)
        val mid = computeImmersiveWhitePalette(0.46f)
        val bright = computeImmersiveWhitePalette(0.95f)

        assertTrue(dark.primaryAlpha < mid.primaryAlpha && mid.primaryAlpha < bright.primaryAlpha)
        assertTrue(dark.secondaryAlpha < mid.secondaryAlpha && mid.secondaryAlpha < bright.secondaryAlpha)
        assertTrue(dark.trackAlpha < mid.trackAlpha && mid.trackAlpha < bright.trackAlpha)
        assertTrue(dark.pillAlpha < mid.pillAlpha && mid.pillAlpha < bright.pillAlpha)
        assertTrue(dark.gradientStartAlpha < mid.gradientStartAlpha && mid.gradientStartAlpha < bright.gradientStartAlpha)
        assertTrue(dark.gradientEndAlpha < mid.gradientEndAlpha && mid.gradientEndAlpha < bright.gradientEndAlpha)
        assertTrue(dark.contrastScrimAlpha < bright.contrastScrimAlpha)
        assertTrue(dark.primaryAlpha in 0.85f..1f && bright.primaryAlpha in 0.85f..1f)
        assertTrue(dark.gradientEndAlpha in 0.80f..1f && bright.gradientEndAlpha in 0.80f..1f)
    }

    @Test
    fun fluentEasing_matchesCharacteristicCurves() {
        assertEquals(0f, FluentEasing.Decelerate.transform(0f), 0.001f)
        assertEquals(1f, FluentEasing.Decelerate.transform(1f), 0.001f)
        assertEquals(0f, FluentEasing.Standard.transform(0f), 0.001f)
        assertEquals(1f, FluentEasing.Standard.transform(1f), 0.001f)
        assertEquals(0f, FluentEasing.Accelerate.transform(0f), 0.001f)
        assertEquals(1f, FluentEasing.Accelerate.transform(1f), 0.001f)

        // Decelerate starts fast (> linear), Accelerate starts slow (< linear)
        assertTrue(FluentEasing.Decelerate.transform(0.25f) > 0.25f)
        assertTrue(FluentEasing.Accelerate.transform(0.25f) < 0.25f)
    }

    @Test
    fun curveDemoSpring_matchesDampingRegimes() {
        val brisk = CurveDemoEasing.spring(dampingRatio = 0.82f, durationSeconds = 1.1f)
        assertEquals(0f, brisk.transform(0f), 0.001f)
        assertEquals(1f, brisk.transform(1f), 0.001f)
        val peak = (1..100).maxOf { brisk.transform(it / 100f) }
        assertTrue("Underdamped ζ=0.82 should slightly overshoot >1.0 (was $peak)", peak > 1.005f)

        val critical = CurveDemoEasing.spring(dampingRatio = 1.0f, durationSeconds = 0.7f)
        assertEquals(0f, critical.transform(0f), 0.001f)
        assertEquals(1f, critical.transform(1f), 0.001f)
        var prev = 0f
        for (i in 1..100) {
            val v = critical.transform(i / 100f)
            assertTrue("Critical damping must be monotonic", v >= prev - 1e-4f)
            assertTrue("Critical damping must not overshoot", v <= 1.001f)
            prev = v
        }

        val overdamped = CurveDemoEasing.spring(dampingRatio = 1.4f, durationSeconds = 1.0f)
        assertEquals(0f, overdamped.transform(0f), 0.001f)
        assertEquals(1f, overdamped.transform(1f), 0.001f)
        assertTrue(overdamped.transform(0.5f) in 0f..1f)
    }

    @Test
    fun curveDemoEasings_andPresets_stayValid() {
        val p55 = CurveDemoEasing.powerEaseOut(5.5f)
        assertEquals(0f, p55.transform(0f), 0.001f)
        assertEquals(1f, p55.transform(1f), 0.001f)
        assertTrue(p55.transform(0.2f) > FluentEasing.Decelerate.transform(0.2f) - 0.15f)

        val back = CurveDemoEasing.backEaseOut(0.15f)
        assertEquals(0f, back.transform(0f), 0.001f)
        assertEquals(1f, back.transform(1f), 0.001f)
        val backPeak = (1..100).maxOf { back.transform(it / 100f) }
        assertTrue("BackEase should overshoot >1.0 (was $backPeak)", backPeak > 1.0f)

        MotionCurvePreset.entries.forEach { preset ->
            val profile = preset.profile()
            for (i in 0..20) {
                val op = profile.enterOpacity.transform(i / 20f)
                assertTrue("${preset.id} enterOpacity out of 0..1: $op", op in 0f..1f)
            }
        }
    }

    @Test
    fun cardRevealIntensity_tapersDownAndDisablesOnFastScroll() {
        assertEquals(1f, computeCardRevealIntensity(0, columns = 1, skipAnimation = false), 0.001f)
        assertTrue(computeCardRevealIntensity(3, columns = 1, skipAnimation = false) in 0.4f..0.6f)
        assertEquals(0f, computeCardRevealIntensity(6, columns = 1, skipAnimation = false), 0.001f)
        assertEquals(0f, computeCardRevealIntensity(20, columns = 2, skipAnimation = false), 0.001f)
        assertEquals(0f, computeCardRevealIntensity(0, columns = 1, skipAnimation = true), 0.001f)
    }

    @Test
    fun velocityRevealStartOffset_extendsDownwardOnFastScroll() {
        val slow = computeVelocityRevealStartOffsetDp(100f)
        val mid = computeVelocityRevealStartOffsetDp(1200f)
        val fast = computeVelocityRevealStartOffsetDp(2600f)
        assertEquals(20f, slow, 0.01f)
        assertTrue("Mid scroll offset should be between slow and fast (was $mid)", mid > slow && mid < fast)
        assertEquals(156f, fast, 0.01f)
    }
}
