package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.dockOrbExposure
import top.deepcommunity.app.core.designsystem.component.dockSurface

class DockOrbOpticsTest {
    @Test fun compactCorrectionIsContinuousReversibleAndNeverChangesExpandedRail() {
        assertEquals(0f, dockOrbExposure(0f), 0f)
        assertEquals(0f, dockOrbExposure(.50f), 0f)
        assertEquals(.50f, dockOrbExposure(.75f), .0001f)
        assertEquals(1f, dockOrbExposure(1f), 0f)
        assertEquals(1f, dockOrbExposure(1.04f), 0f)
        assertEquals(0f, dockOrbExposure(Float.NaN), 0f)
        val frames = (0..100).map { dockOrbExposure(it / 100f) }
        assertTrue(frames.zipWithNext().all { (a, b) -> b >= a && b - a < .032f })
    }

    @Test fun compactRimCanUseTheSharedUnscaledMaskAndNotTheOriginalRailWidth() {
        for (height in listOf(56f, 65f, 78f)) {
            val lens = dockSurface(width = 360f, height = height, diameter = 56f, compact = 1f)
            assertEquals(height, lens.clipRight, .0001f)
            assertEquals(56f, lens.clipRight * lens.scale, .0001f)
        }
    }
}
