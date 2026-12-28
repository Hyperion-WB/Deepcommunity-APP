package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.opticalSample
import top.deepcommunity.app.core.common.supportsBackdrop
import top.deepcommunity.app.core.designsystem.component.dockOrbExposure
import top.deepcommunity.app.core.designsystem.component.dockSurface

class DockOrbOpticsTest {
    @Test fun orbAndPortraitRailRespectRendererLimits() {
        for (detailed in listOf(true, false)) {
            val orb = opticalSample(224, 224, detailed)
            val rail = opticalSample(376, 2560, detailed)
            val dock = opticalSample(2560, 376, detailed)
            assertEquals(orb.width, orb.height)
            assertTrue(orb.width <= if (detailed) 96 else 72)
            assertEquals(dock.width, rail.height)
            assertEquals(dock.height, rail.width)
            assertTrue(rail.width * rail.height <= if (detailed) 46080 else 25920)
        }
        assertTrue(!supportsBackdrop(30, true, false, false))
        assertTrue(!supportsBackdrop(35, true, true, false))
        assertTrue(!supportsBackdrop(35, true, false, true))
        assertTrue(!supportsBackdrop(35, false, false, false))
    }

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
