package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.glassControlHueWeight

class GlassControlHueTest {
    @Test fun tintNeverReachesBackgroundGlassPlanes() {
        for (plane in GlassPlane.entries - setOf(GlassPlane.Action, GlassPlane.Tool)) {
            for (dark in listOf(false, true)) for (pressure in listOf(0f, .5f, 1f)) {
                assertEquals(0f, glassControlHueWeight(plane, dark, pressure), 0f)
            }
        }
    }

    @Test fun localizedGlowRespondsWithoutBecomingOpaque() {
        for (plane in listOf(GlassPlane.Action, GlassPlane.Tool)) for (dark in listOf(false, true)) {
            val idle = glassControlHueWeight(plane, dark, 0f)
            val pressed = glassControlHueWeight(plane, dark, 1f)
            assertTrue(idle > 0f && idle < pressed && pressed < .40f)
            assertEquals(pressed, glassControlHueWeight(plane, dark, 5f), .0001f)
        }
    }
}
