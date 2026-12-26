package io.github.zennmn.fluentplayer

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import io.github.zennmn.fluentplayer.ui.components.MorphRect
import io.github.zennmn.fluentplayer.ui.components.MotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.computeHeroTitleHandoff
import io.github.zennmn.fluentplayer.ui.components.computeXProfileHeaderMetrics
import io.github.zennmn.fluentplayer.ui.components.fluentDrillTransition
import io.github.zennmn.fluentplayer.ui.components.fluentTabSlideTransition
import io.github.zennmn.fluentplayer.ui.components.lerpMorphRect
import io.github.zennmn.fluentplayer.ui.components.normalizeRootRectToLocal
import io.github.zennmn.fluentplayer.ui.components.profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerMotionAnimationTest {

    @Test
    fun lerpMorphRectInterpolatesEndpointsAndMidpoint() {
        val start = MorphRect(left = 20f, top = 800f, width = 42f, height = 42f, cornerDp = 6f)
        val end = MorphRect(left = 100f, top = 200f, width = 300f, height = 300f, cornerDp = 14f)

        val at0 = lerpMorphRect(start, end, 0f)
        assertEquals(20f, at0.left, 1e-4f)
        assertEquals(800f, at0.top, 1e-4f)
        assertEquals(42f, at0.width, 1e-4f)
        assertEquals(6f, at0.cornerDp, 1e-4f)

        val atMid = lerpMorphRect(start, end, 0.5f)
        assertEquals(60f, atMid.left, 1e-4f)
        assertEquals(500f, atMid.top, 1e-4f)
        assertEquals(171f, atMid.width, 1e-4f)
        assertEquals(10f, atMid.cornerDp, 1e-4f)

        val at1 = lerpMorphRect(start, end, 1f)
        assertEquals(100f, at1.left, 1e-4f)
        assertEquals(200f, at1.top, 1e-4f)
        assertEquals(300f, at1.width, 1e-4f)
        assertEquals(14f, at1.cornerDp, 1e-4f)
    }

    @Test
    fun lerpMorphRectAllowsSpringOvershootAndClampsDegenerateSizes() {
        val start = MorphRect(left = 0f, top = 0f, width = 100f, height = 100f, cornerDp = 12f)
        val end = MorphRect(left = 100f, top = 200f, width = 40f, height = 40f, cornerDp = 6f)

        val overshoot = lerpMorphRect(start, end, 1.06f)
        assertTrue(overshoot.left > 100f)
        assertTrue(overshoot.top > 200f)
        assertTrue(overshoot.width < 40f && overshoot.width >= 1f)
        assertTrue(overshoot.cornerDp < 6f && overshoot.cornerDp >= 0f)

        val extremeNeg = lerpMorphRect(end, start, -2.5f)
        assertEquals(1f, extremeNeg.width, 1e-4f)
        assertEquals(1f, extremeNeg.height, 1e-4f)
        assertEquals(0f, extremeNeg.cornerDp, 1e-4f)
    }

    @Test
    fun briskSpringPresetUsesUnderdampedPhysicsSpecsAndBuildsTransitions() {
        val brisk = MotionCurvePreset.CURVE_DEMO_SPRING.profile()
        val fluent = MotionCurvePreset.FLUENT_2.profile()

        val briskSpatial = brisk.spatialSpring<Float>()
        val briskBounce = brisk.bounceSpring<Float>()
        val briskDetent = brisk.detentSpring<Float>()
        assertTrue(briskSpatial is SpringSpec<Float>)
        assertTrue(briskBounce is SpringSpec<Float>)
        assertTrue(briskDetent is SpringSpec<Float>)
        assertTrue((briskSpatial as SpringSpec<Float>).dampingRatio < 0.7f)
        assertTrue((briskBounce as SpringSpec<Float>).dampingRatio < 0.65f)
        assertTrue((briskDetent as SpringSpec<Float>).dampingRatio < 0.75f)
        assertTrue(fluent.spatialSpring<Float>() is TweenSpec<Float>)

        assertNotNull(fluentTabSlideTransition(forward = true, preset = MotionCurvePreset.CURVE_DEMO_SPRING))
        assertNotNull(fluentTabSlideTransition(forward = false, preset = MotionCurvePreset.FLUENT_2))
        assertNotNull(fluentDrillTransition(drillingIn = true, preset = MotionCurvePreset.CURVE_DEMO_SPRING))
        assertNotNull(fluentDrillTransition(drillingIn = false, preset = MotionCurvePreset.CURVE_DEMO_POWER))
    }

    @Test
    fun xProfileHeaderMetricsHandlesPullScrollStickyAndReversibleHandoff() {
        val baseBanner = 200f
        val stickyBar = 80f // collapseRange = 120f

        // 1. Pull-down overscroll stretches banner, scales > 1, blurs linearly, triggers spinner past threshold
        val pulled = computeXProfileHeaderMetrics(
            scrollOffsetPx = 0f,
            pullOffsetPx = 80f,
            baseBannerHeightPx = baseBanner,
            stickyBarHeightPx = stickyBar,
            maxPullPx = 160f,
            refreshThresholdPx = 68f,
            postStickyBlurRangePx = 120f,
            titleHandoffStartPx = 160f,
            titleHandoffEndPx = 200f,
            stickyTitleSlidePx = 26f,
        )
        assertEquals(280f, pulled.bannerHeightPx, 1e-4f)
        assertEquals(0f, pulled.bannerOffsetYPx, 1e-4f)
        assertTrue(pulled.bannerScale > 1.15f)
        assertTrue(pulled.bannerBlurDp > 9f)
        assertEquals(false, pulled.isBannerOnTop)
        assertEquals(1f, pulled.pullIndicatorAlpha, 1e-4f)
        assertTrue(pulled.pullIndicatorSpinning)

        // 2. Scroll-up before sticky: avatar shrinks 1.0 -> 0.65, banner still below avatar
        val midScroll = computeXProfileHeaderMetrics(
            scrollOffsetPx = 60f,
            pullOffsetPx = 0f,
            baseBannerHeightPx = baseBanner,
            stickyBarHeightPx = stickyBar,
            maxPullPx = 160f,
            refreshThresholdPx = 68f,
            postStickyBlurRangePx = 120f,
            titleHandoffStartPx = 160f,
            titleHandoffEndPx = 200f,
            stickyTitleSlidePx = 26f,
        )
        assertEquals(-60f, midScroll.bannerOffsetYPx, 1e-4f)
        assertEquals(0.825f, midScroll.avatarScale, 1e-4f)
        assertEquals(false, midScroll.isBannerOnTop)
        assertEquals(0f, midScroll.titleHandoffProgress, 1e-4f)

        // 3. Exact sticky boundary: banner flips on top, avatar reaches 0.65
        val stickyEdge = computeXProfileHeaderMetrics(
            scrollOffsetPx = 120f,
            pullOffsetPx = 0f,
            baseBannerHeightPx = baseBanner,
            stickyBarHeightPx = stickyBar,
            maxPullPx = 160f,
            refreshThresholdPx = 68f,
            postStickyBlurRangePx = 120f,
            titleHandoffStartPx = 160f,
            titleHandoffEndPx = 200f,
            stickyTitleSlidePx = 26f,
        )
        assertEquals(-120f, stickyEdge.bannerOffsetYPx, 1e-4f)
        assertEquals(0.65f, stickyEdge.avatarScale, 1e-4f)
        assertTrue(stickyEdge.isBannerOnTop)

        // 4. Post-sticky blur/scrim & title handoff slide up and reverse cleanly
        val midHandoff = computeXProfileHeaderMetrics(
            scrollOffsetPx = 180f,
            pullOffsetPx = 0f,
            baseBannerHeightPx = baseBanner,
            stickyBarHeightPx = stickyBar,
            maxPullPx = 160f,
            refreshThresholdPx = 68f,
            postStickyBlurRangePx = 120f,
            titleHandoffStartPx = 160f,
            titleHandoffEndPx = 200f,
            stickyTitleSlidePx = 26f,
        )
        assertTrue(midHandoff.bannerBlurDp > 8f)
        assertTrue(midHandoff.bannerScrimAlpha > stickyEdge.bannerScrimAlpha)
        assertEquals(0.5f, midHandoff.titleHandoffProgress, 1e-4f)
        assertEquals(13f, midHandoff.stickyTitleTranslationYPx, 1e-4f)

        val fullHandoff = computeXProfileHeaderMetrics(
            scrollOffsetPx = 240f,
            pullOffsetPx = 0f,
            baseBannerHeightPx = baseBanner,
            stickyBarHeightPx = stickyBar,
            maxPullPx = 160f,
            refreshThresholdPx = 68f,
            postStickyBlurRangePx = 120f,
            titleHandoffStartPx = 160f,
            titleHandoffEndPx = 200f,
            stickyTitleSlidePx = 26f,
        )
        assertEquals(1f, fullHandoff.titleHandoffProgress, 1e-4f)
        assertEquals(0f, fullHandoff.stickyTitleTranslationYPx, 1e-4f)
    }

    @Test
    fun heroTitleHandoffAndRootNormalizationAreAccurate() {
        assertEquals(0f, computeHeroTitleHandoff(0f), 1e-4f)
        assertEquals(0f, computeHeroTitleHandoff(0.5f), 1e-4f)
        assertEquals(0.5f, computeHeroTitleHandoff(0.76f), 1e-4f)
        assertEquals(1f, computeHeroTitleHandoff(1f), 1e-4f)

        val local = normalizeRootRectToLocal(
            left = 40f,
            top = 900f,
            right = 124f,
            bottom = 984f,
            containerOriginX = 10f,
            containerOriginY = 100f,
            cornerDp = 6f,
        )
        assertEquals(30f, local.left, 1e-4f)
        assertEquals(800f, local.top, 1e-4f)
        assertEquals(84f, local.width, 1e-4f)
        assertEquals(84f, local.height, 1e-4f)
        assertEquals(6f, local.cornerDp, 1e-4f)
    }
}
