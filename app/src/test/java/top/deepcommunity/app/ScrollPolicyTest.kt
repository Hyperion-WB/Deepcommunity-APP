package top.deepcommunity.app

import top.deepcommunity.app.core.common.networkFraction
import top.deepcommunity.app.core.common.waitingSweep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.DockSample
import top.deepcommunity.app.core.common.supportsBackdrop
import top.deepcommunity.app.core.common.mergeUnique
import top.deepcommunity.app.core.common.messageIndex

class ScrollPolicyTest {
    @Test fun glassSampleOnlyUsesDockPixelsAndCapsLargeScreens() {
        assertEquals(DockSample(144, 25), DockSample.fit(360, 64))
        assertEquals(DockSample(360, 65), DockSample.fit(1760, 320))
        assertEquals(DockSample(1, 1), DockSample.fit(1, 1))
        val tall = DockSample.fit(1200, 400)
        assertEquals(DockSample(216, 72), tall)
    }

    @Test fun backdropIsDisabledOnLegacyLowMemoryAndPowerSavingDevices() {
        assertTrue(supportsBackdrop(31, true, false, false))
        assertFalse(supportsBackdrop(30, true, false, false))
        assertFalse(supportsBackdrop(34, false, false, false))
        assertFalse(supportsBackdrop(34, true, true, false))
        assertFalse(supportsBackdrop(34, true, false, true))
    }

    @Test fun overlappingPagesPreserveOptimisticRowsAndUniqueKeys() {
        val local = "a" to 3
        val merged = mergeUnique(listOf(local), listOf("a" to 2, "b" to 1, "b" to 1)) { it.first }
        assertSame(local, merged.first())
        assertEquals(listOf("a", "b"), merged.map { it.first })
        assertEquals(merged, mergeUnique(merged, merged) { it.first })
    }

    @Test fun messageIndexesAccountForOptionalHistoryControl() {
        assertEquals(0, messageIndex(0, false))
        assertEquals(1, messageIndex(0, true))
        assertEquals(50, messageIndex(49, true))
    }

    @Test fun unknownTransfersNeverAppearAsRealPercentages() {
        assertEquals(null, networkFraction(null))
        assertEquals(null, networkFraction(-1f))
        assertEquals(null, networkFraction(Float.NaN))
        assertEquals(null, networkFraction(Float.POSITIVE_INFINITY))
        assertEquals(0f, networkFraction(0f))
        assertEquals(0.371f, networkFraction(0.371f))
        assertEquals(1f, networkFraction(1.1f))
    }

    @Test fun waitingSweepDoesNotJumpAndStaysInsideTheRail() {
        assertEquals(0f..0f, waitingSweep(0f))
        assertEquals(1f..1f, waitingSweep(1f))
        for (step in 0..100) {
            val sweep = waitingSweep(step / 100f)
            assertTrue(sweep.start in 0f..sweep.endInclusive && sweep.endInclusive <= 1f)
        }
        val middle = waitingSweep(.5f)
        assertTrue(middle.endInclusive - middle.start > .2f)
    }

    @Test fun samplingBudgetHoldsAcrossDensitiesAndAspectRatios() {
        for (w in 50..3200 step 23) for (h in 24..720 step 11) {
            val sample = DockSample.fit(w, h)
            assertTrue(sample.width in 1..360 && sample.height in 1..72)
            assertTrue(sample.width * sample.height <= 25920)
        }
    }
}
