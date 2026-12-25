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
import top.deepcommunity.app.core.designsystem.component.dockSurface
import top.deepcommunity.app.core.designsystem.component.dockScrollDelta
import top.deepcommunity.app.core.designsystem.component.dockMorph
import top.deepcommunity.app.core.designsystem.component.dockLeft
import top.deepcommunity.app.core.designsystem.component.dockTabsEnabled
import top.deepcommunity.app.core.designsystem.component.dockContentPose
import top.deepcommunity.app.core.designsystem.component.dockGlyphTravel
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

    @Test fun morphFromEveryTabEndsOnOnePhysicalLeftBallEvenInRtlAndOnTablet() {
        for (screen in listOf(220, 320, 390, 460, 700, 1090)) for (height in listOf(64f, 85f)) {
            val width = minOf(screen - 34f, 428f)
            val margin = (screen - 34f - width) / 2f
            for (rtl in listOf(false, true)) for (i in listOf(0, 1, 3, 4)) {
                val centre = 5f + ((if (rtl) 4 - i else i) + .5f) * (width - 10f) / 5f
                var previous = width
                for (step in 0..100) {
                    val t = step / 100f
                    val glass = dockSurface(width, height, 56f, t)
                    val lens = lensBounds(i.toFloat(), 5, rtl, width - 10f, height - 10f,
                        5f, 0f, compact = t, ballDiameter = 56f)
                    val left = 17f + dockLeft(margin, t)
                    val icon = dockMorph(centre, 28f, t)
                    assertEquals(icon, 5f + lens.x + lens.width / 2f, .0001f)
                    assertEquals(height * .5f, 5f + lens.y + lens.height / 2f, .0001f)
                    assertTrue(glass.width in 56f..previous)
                    assertTrue(glass.height in 56f..height)
                    assertEquals(glass.width, glass.scale * glass.clipRight, .0001f)
                    assertTrue(lens.x >= -.0001f && 10f + lens.x + lens.width <= glass.width + .0001f)
                    if (step == 0) assertEquals(screen * .5f, left + glass.width / 2f, .0001f)
                    if (step == 100) {
                        assertEquals(56f, glass.height, 0f)
                        assertEquals(glass.height, glass.width, 0f)
                        assertEquals(17f, left, 0f)
                        assertEquals(45f, left + icon, 0f)
                    }
                    previous = glass.width
                }
            }
        }
    }

    @Test fun dockContentMorphUsesContinuousStagedExposureInBothDirections() {
        val expanded = dockContentPose(0f)
        val ball = dockContentPose(1f)
        assertEquals(1f, expanded.labelAlpha, 0f)
        assertEquals(1f, expanded.inactiveAlpha, 0f)
        assertEquals(1f, expanded.inactiveScale, 0f)
        assertEquals(1f, expanded.lensOpacity, 0f)
        assertEquals(0f, expanded.glyphLift, 0f)
        assertEquals(0f, ball.labelAlpha, 0f)
        assertEquals(0f, ball.inactiveAlpha, 0f)
        assertEquals(0f, ball.lensOpacity, 0f)
        assertEquals(1f, ball.glyphLift, 0f)
        assertTrue(ball.selectedScale in 1f..1.06f)
        var previous = expanded
        for (step in 1..200) {
            val phase = step / 200f
            val pose = dockContentPose(phase)
            assertTrue(pose.labelAlpha <= previous.labelAlpha + .00001f)
            assertTrue(pose.inactiveAlpha <= previous.inactiveAlpha + .00001f)
            assertTrue(pose.inactiveAlpha + .00001f >= pose.labelAlpha)
            assertTrue(pose.lensOpacity <= previous.lensOpacity + .00001f)
            assertTrue(pose.glyphLift >= previous.glyphLift - .00001f)
            assertTrue(previous.labelAlpha - pose.labelAlpha < .02f)
            assertTrue(previous.inactiveAlpha - pose.inactiveAlpha < .02f)
            assertTrue(pose.glyphLift - previous.glyphLift < .02f)
            previous = pose
        }
        // At the old cut-off (roughly 1/3), other symbols are still visibly
        // travelling. A genuine reversal follows the exact same phase.
        assertTrue(dockContentPose(.34f).inactiveAlpha > .7f)
        assertTrue(dockContentPose(.34f).labelAlpha > .45f)
        assertEquals(expanded, dockContentPose(-.05f))
        assertEquals(ball, dockContentPose(1.05f))
        assertEquals(expanded, dockContentPose(Float.NaN))
    }

    @Test fun measuredGlyphCentresPreciselyForLargeFontsAndTallRails() {
        for (height in listOf(46, 54, 76, 88, 112)) {
            for (glyph in listOf(24, 30, 36)) {
                val top = (height - glyph - 17).coerceAtLeast(0) / 2
                val travel = dockGlyphTravel(height, glyph, top)
                assertEquals(height * .5f, top + glyph * .5f + travel, 0f)
            }
        }
    }

    @Test fun compactAndMovingDockNeverRefreshesHomeOrActivatesHiddenButtons() {
        assertTrue(dockTabsEnabled(false, 0f))
        for (step in 0..100) {
            val t = step / 100f
            assertFalse(dockTabsEnabled(true, t))
            if (step > 0) assertFalse(dockTabsEnabled(false, t))
        }
        assertEquals(dockSurface(370f, 64f, 56f, 1f), dockSurface(370f, 64f, 56f, 1.04f))
        assertEquals(dockSurface(370f, 64f, 56f, 0f), dockSurface(370f, 64f, 56f, -.02f))
    }

    @Test fun reverseSwipeAtListTopCanExpandBallButOverscrollCannotCollapseIt() {
        val travel = DockTravel()
        fun delta(consumed: Float, remainder: Float, time: Long, user: Boolean = true) {
            travel.update(dockScrollDelta(consumed, remainder, travel.hidden), time, user)
        }
        delta(0f, -60f, 10L)
        assertFalse(travel.hidden)
        delta(-31f, 0f, 15L)
        assertTrue(travel.hidden)
        delta(0f, 60f, 19L, user = false)
        assertTrue(travel.hidden)
        delta(3f, 8f, 22L)
        assertTrue(travel.hidden)
        delta(0f, 1f, 25L)
        assertFalse(travel.hidden)
        delta(-35f, 0f, 32L)
        assertTrue(travel.hidden)
        travel.show() // tap on the left ball
        assertFalse(travel.hidden)
        delta(-29f, 0f, 35L)
        assertFalse(travel.hidden)
        assertEquals(4f, dockScrollDelta(4f, 50f, false), 0f) // composer unaffected
    }

    @Test fun springStretchIsSymmetricBoundedAndRecoversAtRest() {
        for (rtl in listOf(false, true)) for (width in listOf(246f, 340f, 418f)) {
            for (i in 0..40) {
                fun bounds(v: Float) = lensBounds(i / 10f, 5, rtl, width, 54f, 5f,
                    lift = 0f, velocity = v)
                val rest = bounds(0f)
                assertEquals(54f, rest.height, .0001f)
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
