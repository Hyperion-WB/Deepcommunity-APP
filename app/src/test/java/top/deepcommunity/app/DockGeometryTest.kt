package top.deepcommunity.app

import top.deepcommunity.app.core.designsystem.component.followPagerRelease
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
import top.deepcommunity.app.core.designsystem.component.dockZoom
import top.deepcommunity.app.core.designsystem.component.dockContentWidth
import top.deepcommunity.app.core.designsystem.component.lensBounds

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

    private fun raisedDock(rtl: Boolean = false) =
        DockDrag(36f, 27f, 360, 54, 8f, 5, rtl, excluded = 2, keepHorizontalCapture = true)

    @Test fun horizontalCaptureSurvivesThumbArcsAndReentryButNotCancellation() {
        val drag = raisedDock()
        drag.move(90f, 28f)
        assertEquals(1, drag.release(0))
        for (x in 91..306) {
            drag.move(x.toFloat(), -34f)
            assertEquals(DockDrag.Phase.Drag, drag.phase)
            assertEquals(x.toFloat(), (drag.position!! + .5f) * 72f, .0001f)
            assertNull(drag.release(0))
        }
        drag.move(257f, 88f)
        assertNull(drag.release(0))
        drag.move(255f, 26f)
        assertEquals(3, drag.release(0))
        drag.move(39f, 28f, interrupted = true)
        assertNull(drag.position)
        drag.move(267f, 28f)
        assertEquals(DockDrag.Phase.Canceled, drag.phase)
        assertNull(drag.release(0))
        val vertical = raisedDock()
        vertical.move(37f, -10f)
        vertical.move(255f, 25f)
        assertNull(vertical.release(0))
    }

    @Test fun raisedLensTracksEveryReversalEvenAtEdgesAndAcrossCreateInRtlAndLtr() {
        for (rtl in listOf(false, true)) {
            val drag = raisedDock(rtl)
            for (x in (40..360) + (359 downTo 0) + (1..359)) {
                drag.move(x.toFloat(), 27f)
                val target = scrubSlot(x.toFloat(), 360, 5, rtl, excluded = 2)
                assertEquals(target, drag.target)
                if (x in 144..215) assertNull(drag.release(0))
                for (step in 0..10) {
                    val zoom = dockZoom(step / 10f)
                    val lens = lensBounds(drag.position!!, 5, rtl, 360f, 54f, 5f, 1f, zoom)
                    val centre = 180f + (lens.x + lens.width / 2 - 180f) * zoom
                    if (x in 36..324) assertEquals(x.toFloat(), centre, .0001f)
                    assertTrue(centre in 32f..328f)
                    assertTrue(centre - lens.width * zoom / 2 >= -17f)
                    assertTrue(centre + lens.width * zoom / 2 <= 377f)
                    // Even at maximum lift + zoom the 18dp headroom clears the lens.
                    assertTrue(27f + (lens.y - 27f) * zoom - 4f >= -23f)
                }
            }
            fun centre(x: Float): Float {
                drag.move(x, 27f)
                val bounds = lensBounds(drag.position!!, 5, rtl, 360f, 54f, 5f, 1f, dockZoom(1f))
                return bounds.x + bounds.width / 2
            }
            assertTrue(centre(359f) > centre(358f))
            assertTrue(centre(0f) < centre(1f))
        }
    }

    @Test fun compactDockRetainsAllFiveHitSlotsThroughoutTheMorph() {
        for (density in 1..4) for (screen in listOf(288, 320, 360, 390, 412, 462)) {
            val width = (screen - 34) * density
            val inset = 5 * density
            val slot = 48 * density
            var prior = width - 2 * inset
            for (step in 0..100) {
                val inner = dockContentWidth(width, inset, slot, step / 100f)
                assertTrue(inner <= prior && inner >= slot * 5)
                for (i in 0..4) {
                    val centre = (i + .5f) * inner / 5
                    val target = i.takeUnless { it == 2 }
                    assertEquals(target, scrubSlot(centre, inner, 5, false, 2))
                    assertEquals(target, scrubSlot(inner - centre, inner, 5, true, 2))
                }
                prior = inner
            }
            assertTrue(prior < width - 2 * inset)
            assertEquals(width - 2 * inset, dockContentWidth(width, inset, slot, 0f))
        }
        assertEquals(210, dockContentWidth(220, 5, 48, 1f)) // narrow split view: use all space
    }

    @Test fun springStretchIsSymmetricBoundedAndRecoversAtRest() {
        for (rtl in listOf(false, true)) for (compact in listOf(0f, .5f, 1f)) {
            val width = dockContentWidth(350, 5, 48, compact).toFloat()
            for (i in 0..40) {
                fun bounds(v: Float) = lensBounds(i / 10f, 5, rtl, width, 54f, 5f,
                    lift = 0f, velocity = v, compact = compact)
                val rest = bounds(0f)
                assertEquals(54f - compact * 10f, rest.height, .0001f)
                for (v in listOf(1f, 10f, 40f, 320f)) {
                    val motion = bounds(v)
                    assertEquals(motion, bounds(-v))
                    assertEquals(rest.x + rest.width / 2, motion.x + motion.width / 2, .0001f)
                    assertEquals(27f, motion.y + motion.height / 2, .0001f)
                    assertTrue(motion.x >= -.0001f && motion.x + motion.width <= width + .0001f)
                    assertTrue(motion.height in 35f..rest.height)
                    assertTrue(motion.width <= rest.width * 1.48f)
                    if (i in 1..39) assertTrue(motion.width > rest.width)
                }
                assertEquals(rest, bounds(0f))
            }
        }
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

    @Test fun pressLiftsLensOutOfRailWithinOuterMarginAndMaintainsFingerAlignment() {
        for (slots in 2..5) for (rtl in listOf(false, true)) {
            val padding = if (slots == 5) 5f else 4f
            val height = if (slots == 5) 54f else 40f
            for (step in 0..((slots - 1) * 20)) {
                val pos = step / 20f
                val rest = lensBounds(pos, slots, rtl, 320f, height, padding, 0f)
                val down = lensBounds(pos, slots, rtl, 320f, height, padding, 1f)
                assertTrue(down.width > rest.width && down.height > rest.height)
                assertEquals(rest.x + rest.width / 2, down.x + down.width / 2, 0.0001f)
                assertEquals(height / 2 - padding * .85f, down.y + down.height / 2, 0.0001f)
                assertTrue(down.x >= -padding - 3f && down.x + down.width <= 320f + padding + 3f)
                assertTrue(down.y < -padding)
                assertTrue(down.y >= -padding - 8f && down.y + down.height <= height + padding)
                if (step == 0) assertTrue(if (rtl) down.x + down.width > 320f + padding else down.x < -padding)
                for (fraction in 0..10) {
                    val lens = lensBounds(pos, slots, rtl, 320f, height, padding, fraction / 10f)
                    assertEquals(rest.x + rest.width / 2, lens.x + lens.width / 2, 0.0001f)
                    assertTrue(lens.y in down.y..rest.y)
                }
                assertEquals(rest, lensBounds(pos, slots, rtl, 320f, height, padding, -0.5f))
                assertEquals(down, lensBounds(pos, slots, rtl, 320f, height, padding, 1.5f))
            }
        }
    }

    @Test fun binarySwitchAndThreeWaySegmentsUseTheSameImmediateDrag() {
        for (slots in 2..3) {
            val drag = DockDrag(30f, 24f, 180, 48, 8f, slots, false, -1)
            drag.move(34f, 24f)
            assertEquals(DockDrag.Phase.Drag, drag.phase)
            drag.move(94f, 22f)
            assertEquals(1, drag.release(0))
            drag.move(151f, 25f)
            assertEquals(slots - 1, drag.release(0))
            drag.move(25f, 26f)
            assertNull(drag.release(0))
            drag.move(145f, 24f, interrupted = true)
            assertNull(drag.release(0))
        }
    }

    @Test fun verticalGestureCannotToggleASwitchEvenIfItEndsOverTheOtherState() {
        val drag = DockDrag(14f, 24f, 54, 48, 8f, 2, false, -1)
        drag.move(17f, 14f)
        drag.move(42f, 15f)
        assertEquals(DockDrag.Phase.Canceled, drag.phase)
        assertNull(drag.release(0))
    }

    @Test fun pagerOwnsTheClockAfterAReleaseInEitherDirection() {
        for (target in 0..1) {
            val origin = if (target == 1) 0.14f else 0.93f
            val released = if (target == 1) 0.63f else 0.37f
            for (step in 0..100) {
                val progress = step / 100f
                val page = origin + (target - origin) * progress
                val expected = released + (target - released) * progress
                assertEquals(expected, followPagerRelease(released, origin, target, page), 0.00001f)
            }
        }
        assertEquals(1f, followPagerRelease(0.88f, 1f, 1, 1f), 0f)
        assertEquals(0f, followPagerRelease(0.3f, 1f, 0, -0.01f), 0f)
    }
}
