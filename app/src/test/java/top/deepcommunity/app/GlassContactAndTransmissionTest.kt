package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.glassBackingOpacity
import top.deepcommunity.app.core.designsystem.component.glassContactAxis
import top.deepcommunity.app.core.designsystem.component.glassContactStrength
import top.deepcommunity.app.core.designsystem.component.glassOpticProfile

class GlassContactAndTransmissionTest {
    @Test fun actualBackdropIncreasesTransmissionWithoutMakingOtherPanelsTransparent() {
        for (dark in listOf(false, true)) for (plane in GlassPlane.entries) {
            val normal = glassOpticProfile(plane, dark).bodyOpacity
            val fallback = glassBackingOpacity(plane, dark, hasBackdrop = false)
            val sampled = glassBackingOpacity(plane, dark, hasBackdrop = true)
            assertEquals(normal, fallback, .0001f)
            if (plane in listOf(GlassPlane.Dock, GlassPlane.Composer, GlassPlane.Search)) {
                assertTrue(sampled < normal)
                assertTrue(sampled >= if (dark) .63f else .539f)
                if (!dark) assertTrue(normal - sampled >= .06f)
            } else assertEquals(normal, sampled, .0001f)
        }
    }

    @Test fun contactTracksTheBackingButNeverEscapesItsHitSlop() {
        assertEquals(16f, glassContactAxis(21f, 5f, 38f), .0001f)
        assertEquals(0f, glassContactAxis(2f, 5f, 38f), .0001f)
        assertEquals(38f, glassContactAxis(48f, 5f, 38f), .0001f)
        assertEquals(19f, glassContactAxis(Float.NaN, 5f, 38f), .0001f)
        assertEquals(0f, glassContactAxis(16f, 0f, 0f), .0001f)
    }

    @Test fun contactLightIsOffAtIdleAndBuildsMonotonically() {
        assertEquals(0f, glassContactStrength(-.08f), .0001f)
        assertEquals(0f, glassContactStrength(0f), .0001f)
        assertEquals(0f, glassContactStrength(Float.NaN), .0001f)
        assertEquals(1f, glassContactStrength(1.1f), .0001f)
        val samples = (0..20).map { glassContactStrength(it / 20f) }
        assertTrue(samples.zipWithNext().all { (a, b) -> a < b })
        assertTrue(glassContactStrength(.5f) < .5f)
    }
}
