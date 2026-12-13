package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import top.deepcommunity.app.core.designsystem.component.DockTravel
import top.deepcommunity.app.core.designsystem.component.scrubSlot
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

    @Test fun scrubbingFindsLogicalSlotsButNeverLaunchesTheComposer() {
        for (i in 0..4) {
            val x = 36f + 72f * i
            val expected = i.takeUnless { it == 2 }
            assertEquals(expected, scrubSlot(x, 360, 5, false, 2))
            assertEquals(expected, scrubSlot(360f - x, 360, 5, true, 2))
        }
        assertEquals(1, scrubSlot(150f, 300, 2, false, -1))
        assertNull(scrubSlot(-1f, 360, 5, false, 2))
        assertNull(scrubSlot(360f, 360, 5, true, 2))
        assertNull(scrubSlot(0f, 0, 5, false, 2))
    }

    @Test fun dockHasDifferentHideAndRevealThresholds() {
        val dock = DockTravel()
        dock.update(-29f, 0, true)
        assertFalse(dock.hidden)
        dock.update(-1f, 10, true)
        assertTrue(dock.hidden)
        dock.update(11f, 20, true)
        assertTrue(dock.hidden)
        dock.update(1f, 30, true)
        assertFalse(dock.hidden)
    }

    @Test fun pausedDragsJitterAndAnchorChangesDoNotHideTheDock() {
        val dock = DockTravel()
        dock.update(-20f, 10, true)
        dock.update(-20f, 500, true)
        dock.update(-500f, 505, false)
        repeat(100) {
            dock.update(1f, 510L + it * 2, true)
            dock.update(-1f, 511L + it * 2, true)
        }
        assertFalse(dock.hidden)
        dock.update(-40f, 750, true)
        dock.update(80f, 760, false)
        assertTrue(dock.hidden)
        dock.update(-40f, 775, true, pinned = true)
        assertFalse(dock.hidden)
    }
}
