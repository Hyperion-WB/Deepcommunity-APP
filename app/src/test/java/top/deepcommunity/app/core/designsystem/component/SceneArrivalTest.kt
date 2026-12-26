package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.navigation.TabletDividerDp
import top.deepcommunity.app.ui.navigation.tabletPaneLimits
import top.deepcommunity.app.ui.navigation.tabletReaderFinalWidth

class SceneArrivalTest {
    @Test fun progressHasNoOvershootOrInvalidTransform() {
        assertEquals(1f, sceneRemaining(-1f), 0f)
        assertEquals(.5f, sceneRemaining(.5f), 0f)
        assertEquals(0f, sceneRemaining(1.5f), 0f)
        assertEquals(0f, sceneRemaining(Float.NaN), 0f)
    }
    @Test fun readerMeasuresFinalWidthAcrossExpandedAndCollapsedScenes() {
        for (width in listOf(780f, 840f, 1024f, 1440f)) {
            for (scale in listOf(1f, 1.3f, 1.6f)) {
                val limits = tabletPaneLimits(width, scale, compactLandscape = width == 780f)
                val master = limits.clamp(width * .35f)
                assertEquals(width, tabletReaderFinalWidth(width, master, false), .01f)
                val expanded = tabletReaderFinalWidth(width, master, true)
                assertEquals(width - master - TabletDividerDp, expanded, .01f)
                assertTrue(expanded > 0f)
            }
        }
    }
}
