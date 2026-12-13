package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.ScrollPolicy
import top.deepcommunity.app.core.common.mergeUnique
import top.deepcommunity.app.core.common.messageIndex

class ScrollPolicyTest {
    @Test fun fastAndSlowDragsHideAtTheSameDistance() {
        fun trace(steps: Int): Boolean {
            val bar = ScrollPolicy(36f)
            var visible = true
            repeat(steps) { visible = bar.afterScroll(-36f / steps, 0f, visible) }
            return visible
        }
        assertFalse(trace(1))
        assertFalse(trace(18))
        assertFalse(trace(36))
    }

    @Test fun reversalNeedsIntentAndAnEdgeRestoresTheBar() {
        val bar = ScrollPolicy(36f)
        assertFalse(bar.afterScroll(-50f, 0f, true))
        assertFalse(bar.afterScroll(2f, 0f, false))
        assertFalse(bar.afterScroll(-2f, 0f, false))
        assertTrue(bar.afterScroll(18f, 0f, false))
        assertFalse(bar.afterScroll(-40f, 0f, true))
        assertTrue(bar.afterScroll(0f, -1f, false))
        assertTrue(bar.afterScroll(0f, 0f, true))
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
