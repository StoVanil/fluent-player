package io.github.zennmn.fluentplayer.ui

import io.github.zennmn.fluentplayer.ui.theme.FluentLayoutClass
import io.github.zennmn.fluentplayer.ui.theme.resolveFluentWindowInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FluentAdaptiveTest {
    @Test
    fun compactPortrait_usesBottomNavAndSingleColumn() {
        val info = resolveFluentWindowInfo(widthDp = 390f, heightDp = 844f)
        assertEquals(FluentLayoutClass.COMPACT_PORTRAIT, info.layoutClass)
        assertFalse(info.isWide)
        assertFalse(info.isShortHeight)
        assertFalse(info.useSideNavigation)
        assertFalse(info.expandSideNavByDefault)
        assertEquals(1, info.libraryColumns)
        assertFalse(info.twoColumnSettings)
        assertFalse(info.useSplitNowPlaying)
        assertFalse(info.useDesktopTransportBar)
    }

    @Test
    fun phoneLandscape_usesCompactSideRailAndSplitNowPlaying() {
        val info = resolveFluentWindowInfo(widthDp = 844f, heightDp = 390f)
        assertEquals(FluentLayoutClass.PHONE_LANDSCAPE, info.layoutClass)
        assertTrue(info.isWide)
        assertTrue(info.isShortHeight)
        assertTrue(info.useSideNavigation)
        assertFalse(info.expandSideNavByDefault)
        assertEquals(2, info.libraryColumns)
        assertTrue(info.twoColumnSettings)
        assertTrue(info.useSplitNowPlaying)
        assertFalse(info.useDesktopTransportBar)
    }

    @Test
    fun tabletPortrait_usesSideNavAndDesktopTransportBar() {
        val info = resolveFluentWindowInfo(widthDp = 768f, heightDp = 1024f)
        assertEquals(FluentLayoutClass.TABLET_PORTRAIT, info.layoutClass)
        assertTrue(info.isWide)
        assertFalse(info.isShortHeight)
        assertTrue(info.useSideNavigation)
        assertFalse(info.expandSideNavByDefault)
        assertEquals(2, info.libraryColumns)
        assertTrue(info.twoColumnSettings)
        assertTrue(info.useSplitNowPlaying)
        assertTrue(info.useDesktopTransportBar)
    }

    @Test
    fun tabletLandscape_expandsSideNavByDefault() {
        val info = resolveFluentWindowInfo(widthDp = 1280f, heightDp = 800f)
        assertEquals(FluentLayoutClass.TABLET_LANDSCAPE, info.layoutClass)
        assertTrue(info.isWide)
        assertFalse(info.isShortHeight)
        assertTrue(info.useSideNavigation)
        assertTrue(info.expandSideNavByDefault)
        assertEquals(2, info.libraryColumns)
        assertTrue(info.twoColumnSettings)
        assertTrue(info.useSplitNowPlaying)
        assertTrue(info.useDesktopTransportBar)
    }
}
