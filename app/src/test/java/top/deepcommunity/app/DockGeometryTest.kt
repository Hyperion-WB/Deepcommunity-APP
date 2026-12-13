package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import top.deepcommunity.app.core.designsystem.component.DockDrag
import top.deepcommunity.app.core.designsystem.component.DockTravel
import top.deepcommunity.app.core.designsystem.component.scrubSlot
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.DockTrack
import top.deepcommunity.app.core.designsystem.component.dockTrack

class DockGeometryTest {
    @Test fun steadySelectionMatchesTheHitSlotInBothDirections() {
        for (index in 0..4) {
            val slot = index.toFloat()
            assertEquals(DockTrack(slot, 1f), dockTrack(slot, 1f, 5, false))
            assertEquals(DockTrack(4f - slot, 1f), dockTrack(slot, 1f, 5, true))
        }
    }

    @Test fun lensStaysCentredAndInBoundsWhileChangingShapeOrDirection() {
        for (head in -3..43) for (percent in 50..100) {
            val pos = head / 10f
            val ltr = dockTrack(pos, percent / 100f, 5, false)
            val rtl = dockTrack(pos, percent / 100f, 5, true)
            assertEquals(pos.coerceIn(0f, 4f) + 0.5f, ltr.start + ltr.width / 2, 0.00001f)
            assertEquals(ltr.width, rtl.width, 0f)
            assertTrue(ltr.start >= 0f && rtl.start >= 0f)
            assertEquals(5f, ltr.start + rtl.start + ltr.width, 0.00001f)
        }
    }

    private fun drag(start: Float = 36f, rtl: Boolean = false) =
        DockDrag(start, 27f, 360, 54, 8f, 5, rtl, excluded = 2)

    @Test fun aTapStillReachesTheUnderlyingActionIncludingCompose() {
        for (x in listOf(36f, 108f, 180f, 252f, 324f)) {
            val drag = drag(x)
            drag.move(x + 2f, 29f)
            assertEquals(DockDrag.Phase.Tap, drag.phase)
            assertNull(drag.position)
            assertNull(drag.release(0))
        }
    }

    @Test fun firstHorizontalMotionFollowsEveryPixelAcrossTheComposeSlot() {
        val drag = drag()
        for (x in 40..324) {
            drag.move(x.toFloat(), 27f)
            assertEquals(DockDrag.Phase.Drag, drag.phase)
            assertEquals(x.toFloat(), (drag.position!! + 0.5f) * 72f, 0.0001f)
            if (x in 144..215) assertNull(drag.release(0))
        }
        assertEquals(4, drag.release(0))
        drag.move(36f, 27f)
        assertNull(drag.release(0)) // do not refresh Home after a scrub
    }

    @Test fun dragCanStartOnAnotherTabAndReversesInRtl() {
        val drag = drag(180f, rtl = true)
        drag.move(250f, 24f)
        assertEquals(1, drag.release(4))
        drag.move(-2f, 25f)
        assertNull(drag.release(4))
    }

    @Test fun verticalMovementMultitouchAndCancellationCannotCommitOrHide() {
        val dock = DockTravel()
        for (mode in 0..2) {
            val drag = drag()
            if (mode == 0) drag.move(39f, 42f)
            else {
                drag.move(101f, 29f)
                drag.move(109f, if (mode == 1) 100f else 29f, interrupted = mode == 2)
            }
            drag.move(324f, 27f)
            assertEquals(DockDrag.Phase.Canceled, drag.phase)
            assertNull(drag.release(0))
            dock.update(-50f, 10L, true, pinned = true)
            assertFalse(dock.hidden)
        }
        dock.update(-50f, 30L, true)
        assertTrue(dock.hidden)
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
