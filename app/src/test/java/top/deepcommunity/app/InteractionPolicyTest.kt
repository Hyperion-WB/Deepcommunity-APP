package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.FrameVotes
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.PulseGate
import top.deepcommunity.app.core.common.GestureThresholdLatch
import top.deepcommunity.app.core.common.dispatchPulse
import top.deepcommunity.app.core.common.entryRefreshDue

class InteractionPolicyTest {
    @Test fun multipleMotionSourcesShareOneHintUntilTheLastFinishes() {
        val changes = mutableListOf<Boolean>()
        val votes = FrameVotes { changes += it }
        votes.begin() // page
        votes.begin() // lens
        votes.end()
        votes.begin() // another swipe interrupts the page
        votes.end()
        assertEquals(listOf(true), changes)
        votes.end()
        assertEquals(listOf(true, false), changes)
        votes.begin()
        votes.end()
        assertEquals(listOf(true, false, true, false), changes)
    }

    @Test fun boundaryTicksAreDistinctButReleaseDoesNotDoubleBuzz() {
        val gate = PulseGate()
        assertTrue(gate.take(Pulse.Tick, 0L))
        assertFalse(gate.take(Pulse.Tick, 10L))
        assertTrue(gate.take(Pulse.Tick, 34L))
        assertFalse(gate.take(Pulse.Selection, 48L))
        assertTrue(gate.take(Pulse.Selection, 79L))
        assertFalse(gate.take(Pulse.ToggleOn, 95L))
        assertTrue(gate.take(Pulse.ToggleOff, 124L))
        assertFalse(gate.take(Pulse.Click, 178L))
        assertTrue(gate.take(Pulse.Click, 179L))
    }

    @Test fun aMutationReceiptDoesNotStackOnAnImmediateDetentOrAnotherReceipt() {
        val gate = PulseGate()
        assertTrue(gate.take(Pulse.Tick, 100L))
        assertFalse(gate.take(Pulse.Confirm, 130L))
        assertTrue(gate.take(Pulse.Confirm, 155L))
        assertFalse(gate.take(Pulse.Reject, 170L))
        assertTrue(gate.take(Pulse.Reject, 210L))
    }

    @Test fun aDeliberateClickUsesOnlyOneSuccessfulTouchChannel() {
        for (sdk in 26..36) for (pulse in Pulse.entries) {
            val attempts = mutableListOf<String>()
            dispatchPulse(sdk, pulse, { attempts += "view"; true }, { attempts += "touch"; true })
            val custom = pulse != Pulse.Hold && pulse != Pulse.Tick && pulse != Pulse.Reject && pulse != Pulse.Threshold
            val preferTouch = sdk >= 33 && pulse == Pulse.Click
            assertEquals(listOf(if (preferTouch) "touch" else "view"), attempts)
            attempts.clear()
            dispatchPulse(sdk, pulse, { attempts += "view"; false }, { attempts += "touch"; false })
            val expected = when {
                sdk < 29 || !custom -> listOf("view")
                preferTouch -> listOf("touch", "view")
                else -> listOf("view", "touch")
            }
            assertEquals(expected, attempts)
        }
    }

    @Test fun crossingRefreshThresholdRearmsOnlyAfterAnIntentionalRelease() {
        val latch = GestureThresholdLatch()
        assertFalse(latch.cross(.92f))
        assertTrue(latch.cross(1.03f))
        assertFalse(latch.cross(.96f))
        assertFalse(latch.cross(1.08f))
        assertFalse(latch.cross(.76f))
        assertTrue(latch.cross(1f))
        assertFalse(latch.cross(Float.NaN))
    }

    @Test fun rapidReentrySkipsAutoRefreshWithoutSuppressingStaleIdleEntries() {
        val created = 100L
        assertFalse(entryRefreshDue(120L, created, false))
        assertFalse(entryRefreshDue(8099L, created, false))
        assertTrue(entryRefreshDue(8100L, created, false))
        assertFalse(entryRefreshDue(8200L, 8100L, false))
        assertFalse(entryRefreshDue(99_000L, created, true))
        assertTrue(entryRefreshDue(50L, created, false)) // restored across a reboot
    }
}
