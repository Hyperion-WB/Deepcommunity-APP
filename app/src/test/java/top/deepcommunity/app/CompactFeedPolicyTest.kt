package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.home.CompactFeedPolicy
import top.deepcommunity.app.ui.home.FeedReflow

class CompactFeedPolicyTest {
    @Test fun gridMediaSlotUsesOneHeightAtAnyCardWidth() {
        for (density in listOf(1f, 1.5f, 2f, 3.125f, 4f)) {
            for (width in 90..420 step 7) {
                val frame = FeedReflow.photo(width * density, compact = true, rtl = false, dp = density)
                assertEquals(CompactFeedPolicy.MEDIA_DP * density, frame.height, 0.001f)
                assertTrue(frame.width > 0f)
            }
        }
    }

    @Test fun bodyBudgetGrowsForLargeTextRatherThanClippingOptionalLines() {
        var previous = CompactFeedPolicy.bodyHeightDp(1f)
        for (fontScale in listOf(1.15f, 1.4f, 2f, 2.8f, 3.2f)) {
            val height = CompactFeedPolicy.bodyHeightDp(fontScale)
            assertTrue(height > previous)
            assertTrue(height >= (20f + 17f + 44f + 36f + 20f) * fontScale + 33f)
            previous = height
        }
    }

    @Test fun soundDefaultHeightWinsIfScaleIsTooSmallOrInvalid() {
        for (fontScale in listOf(Float.NaN, Float.POSITIVE_INFINITY, -.5f, 0f, .8f)) {
            assertEquals(CompactFeedPolicy.bodyHeightDp(1f), CompactFeedPolicy.bodyHeightDp(fontScale), 0f)
        }
    }

    @Test fun pressUsesABoundedOpticalLayerAndNeverChangesTheLayoutBudget() {
        assertTrue(CompactFeedPolicy.PRESS_SCALE in .95f..1f)
        assertEquals(0f, CompactFeedPolicy.sheen(1f), 0f)
        assertEquals(0f, CompactFeedPolicy.sheen(1.013f), 0f)
        assertEquals(.095f, CompactFeedPolicy.sheen(.925f), 0.001f)
        assertTrue(CompactFeedPolicy.sheen(.99f) in 0f..0.09f)
        assertTrue(CompactFeedPolicy.bodyHeightDp(1f) > 0f)
    }
}
