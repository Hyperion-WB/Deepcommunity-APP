package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.glassDepth
import top.deepcommunity.app.ui.post.articleRailFit

class GlassDepthAndCompactRailTest {
    @Test fun fullWidthKeepsFourActionsButLargeTextMovesExtrasToOverflow() {
        assertEquals(4, articleRailFit(296f, 1f).inlineSlots)
        assertEquals(3, articleRailFit(296f, 1.35f).inlineSlots)
        assertEquals(3, articleRailFit(232f, 1f).inlineSlots)
        assertEquals(2, articleRailFit(180f, 1.5f).inlineSlots)
    }

    @Test fun supportedWidthsDoNotTradeAwayWriteOrActionTargets() {
        for (w in listOf(180f, 199f, 200f, 247f, 248f, 296f, 360f, 600f)) {
            for (text in listOf(1f, 1.3f, 2f)) {
                val fit = articleRailFit(w, text)
                assertTrue(w - fit.actionsDp - 8f >= 48f)
                assertTrue(fit.actionsDp / fit.inlineSlots >= 48f)
            }
        }
    }

    @Test fun syntheticGlassRetainsItsRimWithoutCompensatingWithAnOpaqueFill() {
        for (dark in listOf(false, true)) {
            val sample = glassDepth(dark, refracted = true)
            val fallback = glassDepth(dark, refracted = false)
            assertTrue(fallback.litEdge >= .5f)
            assertTrue(sample.litEdge > fallback.litEdge)
            assertTrue(sample.innerBounce in 0.20f..0.34f)
        }
    }
}
