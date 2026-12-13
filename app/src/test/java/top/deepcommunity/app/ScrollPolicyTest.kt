package top.deepcommunity.app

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
        assertEquals(DockSample(180, 32), DockSample.fit(360, 64))
        assertEquals(DockSample(440, 80), DockSample.fit(1760, 320))
        assertEquals(DockSample(1, 1), DockSample.fit(1, 1))
        val tall = DockSample.fit(1200, 400)
        assertEquals(DockSample(300, 100), tall)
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
}
