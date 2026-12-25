package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.*

class AdaptiveContentPolicyTest {
    @Test fun measuredCardsDoNotShrinkAccessibilityText() {
        assertEquals(1, adaptiveCardColumns(284f, 1f))
        assertEquals(2, adaptiveCardColumns(354f, 1f))
        assertEquals(1, adaptiveCardColumns(354f, 1.3f))
        assertEquals(1, adaptiveCardColumns(354f, 1.6f))
        assertEquals(2, adaptiveCardColumns(600f, 1.6f))
    }

    @Test fun chromeAndTextAreBudgetedSeparately() {
        assertTrue(adaptiveInlineFits(270f, 1f, 244f, 24f))
        assertFalse(adaptiveInlineFits(270f, 1.3f, 244f, 24f))
        assertFalse(adaptiveInlineFits(354f, 1.6f, 244f, 24f))
    }

    @Test fun keyboardReservesOneScrollableDialog() {
        assertEquals(AdaptiveDialogSpacing(12f, 14f), adaptiveDialogSpacing(320f, 1f))
        assertEquals(AdaptiveDialogSpacing(12f, 14f), adaptiveDialogSpacing(390f, 1.6f))
        assertEquals(AdaptiveDialogSpacing(24f, 20f), adaptiveDialogSpacing(390f, 1f))
        assertTrue(adaptiveDialogScrollAll(410f, 1.6f))
        assertFalse(adaptiveDialogScrollAll(630f, 1.6f))
    }

    @Test fun compactNoticesReserveMoreLinesWithoutRelayout() {
        assertEquals(3, adaptiveNoticeLines(320f, 1f))
        assertEquals(2, adaptiveNoticeLines(390f, 1f))
        assertEquals(3, adaptiveNoticeLines(390f, 1.6f))
    }
}
