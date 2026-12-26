package top.deepcommunity.app.ui.navigation

import org.junit.Assert.*
import org.junit.Test

class TabletWindowProfileTest {
    @Test fun phoneAndSplitWindowKeepPhoneNavigation() {
        for (width in listOf(320f, 390f, 480f, 599f)) {
            val p = TabletWindowProfile(width)
            assertFalse(p.medium)
            assertFalse(p.split)
            assertFalse(p.rail)
            assertFalse(p.gameWorkspace)
        }
    }

    @Test fun portraitTabletUsesDensityBeforeSplitting() {
        assertTrue(TabletWindowProfile(600f).medium)
        assertFalse(TabletWindowProfile(600f).split)
        val p = TabletWindowProfile(720f)
        assertTrue(p.split)
        assertFalse(p.rail)
        assertTrue(p.widthDp - p.masterWidth >= 400f)
    }

    @Test fun expandedTabletKeepsUsefulDetailWidth() {
        for (width in listOf(840f, 960f, 1280f, 1600f)) {
            val p = TabletWindowProfile(width)
            assertTrue(p.rail)
            assertTrue(p.split)
            assertTrue(p.gameWorkspace)
            assertTrue(p.masterWidth in 306f..420f)
            assertTrue(width - 94f - p.masterWidth >= 400f)
        }
    }

    @Test fun accessibilityAvoidsCrampedDualPanes() {
        assertFalse(TabletWindowProfile(800f, 1.6f).split)
        assertFalse(TabletWindowProfile(840f, 1.6f).rail)
        assertTrue(TabletWindowProfile(1100f, 1.6f).split)
        assertTrue(TabletWindowProfile(1100f, 1.6f).rail)
        assertFalse(TabletWindowProfile(Float.NaN).split)
    }

    @Test fun shortLandscapePhonesDoNotInheritTabletSplitOrTallRail() {
        for (width in listOf(640f, 720f, 840f, 960f)) {
            val p = TabletWindowProfile(width, heightDp = 360f, smallestWidthDp = 390f)
            assertTrue(p.compactLandscape)
            assertTrue(p.sideNavigation)
            assertEquals(60f, p.sideNavigationWidth, 0f)
            assertFalse(p.medium)
            assertFalse(p.split)
            assertFalse(p.rail)
            assertFalse(p.gameWorkspace)
            assertTrue(p.landscapeGameWorkspace)
        }
    }

    @Test fun compactLandscapeOnlySplitsWhenUsefulDetailWidthRemains() {
        val normal = TabletWindowProfile(760f, heightDp = 365f, smallestWidthDp = 390f)
        assertFalse(normal.detailSplit)
        val wide = TabletWindowProfile(900f, heightDp = 365f, smallestWidthDp = 390f)
        assertTrue(wide.landscapeDetailSplit)
        assertTrue(wide.detailSplit)
        assertFalse(wide.split)
        val limits = tabletPaneLimits(wide.widthDp, 1f, compactLandscape = true)
        assertTrue(limits.clamp(wide.masterWidth) in 210f..340f)
        assertTrue(wide.widthDp - limits.clamp(wide.masterWidth) - TabletDividerDp >= 420f)
        assertFalse(TabletWindowProfile(900f, 1.6f, 365f, 390f).detailSplit)
    }

    @Test fun landscapeTabletKeepsItsDistinctWorkspaceAndPortraitImeDoesNotChangeMode() {
        val tablet = TabletWindowProfile(1280f, heightDp = 800f, smallestWidthDp = 800f)
        assertFalse(tablet.compactLandscape)
        assertTrue(tablet.split)
        assertTrue(tablet.rail)
        val portrait = TabletWindowProfile(800f, heightDp = 330f, smallestWidthDp = 800f, landscapeWindow = false)
        assertFalse(portrait.compactLandscape)
        assertTrue(portrait.split)
        assertFalse(TabletWindowProfile(390f, heightDp = 180f, smallestWidthDp = 390f, landscapeWindow = false).sideNavigation)
    }
}
