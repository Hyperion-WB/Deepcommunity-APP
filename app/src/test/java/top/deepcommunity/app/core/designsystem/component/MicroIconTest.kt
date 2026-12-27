package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MicroIconTest {
    @Test fun contourStartsBeforePigmentAndDetail() {
        val early = GlyphStages.at(.1f)
        assertTrue(early.contour > 0f)
        assertEquals(0f, early.pigment, 0f)
        assertEquals(0f, early.detail, 0f)
        val middle = GlyphStages.at(.4f)
        assertTrue(middle.pigment > 0f)
        assertEquals(0f, middle.detail, 0f)
        assertEquals(GlyphStages(1f, 1f, 1f), GlyphStages.at(1f))
    }

    @Test fun selectionCanReverseAtAnyStageWithoutOvershoot() {
        assertEquals(GlyphStages(0f, 0f, 0f), GlyphStages.at(-.4f))
        assertEquals(GlyphStages(1f, 1f, 1f), GlyphStages.at(1.3f))
        val forward = (0..100).map { GlyphStages.at(it / 100f) }
        assertTrue(forward.zipWithNext().all { (a, b) ->
            b.contour >= a.contour && b.pigment >= a.pigment && b.detail >= a.detail
        })
        assertEquals(6f, glyphMix(5f, 7f, .5f), .0001f)
    }

    @Test fun emphasisHasOneVisibleMiddleAndNoPulseAtEitherRestFrame() {
        assertEquals(0f, glyphAccent(0f), 0f)
        assertEquals(1f, glyphAccent(.5f), 0f)
        assertEquals(0f, glyphAccent(1f), 0f)
        assertEquals(0f, glyphPulse(.1f, .2f, .4f, .7f), 0f)
        assertEquals(1f, glyphPulse(.4f, .2f, .4f, .7f), 0f)
        assertEquals(0f, glyphPulse(.92f, .2f, .4f, .7f), 0f)
        assertTrue(GlyphSelectionMs > GlyphReturnMs)
    }

    @Test fun outlineDrawsOnlyDuringAnEnabledGestureOrSelection() {
        assertEquals(1f, actionStrokeFraction(.28f, .30f, false), 0f)
        assertEquals(1f, actionStrokeFraction(0f, 0f, true), 0f)
        assertTrue(actionStrokeFraction(.28f, 0f, true) < .62f)
        assertTrue(actionStrokeFraction(0f, .30f, true) < .62f)
        assertEquals(1f, actionStrokeFraction(1.3f, 1f, true), 0f)
    }

    @Test fun releaseSettlesWithoutReplayingThePathBackward() {
        assertEquals(0f, glyphTouchBloom(0f), 0f)
        assertEquals(1f, glyphTouchBloom(1f), 0f)
        assertTrue(glyphTouchBloom(1.2f) > glyphTouchBloom(1.4f))
        assertEquals(0f, glyphTouchBloom(1.6f), 0f)
        assertTrue((100..160).all { actionStrokeFraction(it / 100f, 0f, true) == 1f })
    }

    @Test fun dockAccentWorksWithSelectionOrTouchAndSettlesBackToZero() {
        assertEquals(0f, dockGlyphEnergy(.5f, .6f, false), 0f)
        assertEquals(0f, dockGlyphEnergy(1f, 0f, true), 0f)
        assertEquals(1f, dockGlyphEnergy(.5f, 0f, true), 0f)
        assertTrue(dockGlyphEnergy(0f, .6f, true) > .78f)
        assertEquals(0f, dockGlyphEnergy(1f, 1.6f, true), 0f)
    }

    @Test fun sendFoldsThenTravelsWithTrailingInkBeforeFading() {
        assertEquals(SendGlyphFrame(0f, 0f, 0f, 0f), sendGlyphFrame(0f))
        val prepare = sendGlyphFrame(.25f)
        assertTrue(prepare.fold >= .99f && prepare.flight < .1f && prepare.fade == 0f)
        val departing = sendGlyphFrame(.54f)
        assertTrue(departing.flight > .5f && departing.trail > .85f && departing.fade == 0f)
        assertEquals(SendGlyphFrame(0f, 1f, 1f, 0f), sendGlyphFrame(1f))
    }

    @Test fun rapidSendsCoalesceOnlyTheAlreadyRunningOpticalFlight() {
        val gate = SendGlyphCoalescer(initialSequence = 9)
        assertTrue(!gate.begin(9)) // restoring a composed session never replays a launch
        assertTrue(gate.begin(10))
        gate.settle(13) // three real sends arrived during the same visual flight
        assertTrue(!gate.begin(13))
        assertTrue(gate.begin(14))
        gate.settle(14)
        assertTrue(!gate.begin(14))
        val reenabled = SendGlyphCoalescer(20)
        assertTrue(!reenabled.begin(20)) // opting in cannot replay sends made while motion was off
    }

    @Test fun activityWaveIsContinuousAtLoopWithStaggeredPeaks() {
        for (dot in 0..2) {
            assertEquals(activityDotWave(0f, dot), activityDotWave(1f, dot), .0001f)
            assertEquals(1f, activityDotWave(dot * .19f, dot), .0001f)
        }
        assertTrue(activityDotWave(0f, 0) > activityDotWave(0f, 1))
        assertTrue(activityDotWave(.19f, 1) > activityDotWave(.19f, 2))
    }
}
