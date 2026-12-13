package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.DockTrack
import top.deepcommunity.app.core.designsystem.component.dockTrack

class DockGeometryTest {
    @Test fun steadySelectionMatchesTheHitSlotInBothDirections() {
        for (index in 0..4) {
            val slot = index.toFloat()
            assertEquals(DockTrack(slot, 1f), dockTrack(slot, slot, 5, false))
            assertEquals(DockTrack(4f - slot, 1f), dockTrack(slot, slot, 5, true))
        }
    }

    @Test fun springOvershootAndRapidReversalsStayInsideTheDock() {
        for (head in -3..43) for (tail in -3..43) {
            val ltr = dockTrack(head / 10f, tail / 10f, 5, false)
            val rtl = dockTrack(head / 10f, tail / 10f, 5, true)
            assertTrue(ltr.width in 1f..1.28f)
            assertEquals(ltr.width, rtl.width, 0f)
            assertTrue(ltr.start >= 0f && rtl.start >= 0f)
            assertEquals(5f, ltr.start + rtl.start + ltr.width, 0.00001f)
        }
    }
}
