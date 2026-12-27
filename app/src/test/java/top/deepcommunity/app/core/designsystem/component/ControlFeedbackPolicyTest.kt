package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlFeedbackPolicyTest {
    @Test fun allRolesRetainTheirFaceAtRestAndRespectReducedMotion() {
        for (style in ControlFaceStyle.entries) {
            for (progress in listOf(-4f, 0f, .45f, 1f, 9f, Float.NaN)) {
                assertEquals(1f, style.scaleX(progress, motionAllowed = false), 0f)
                assertEquals(1f, style.scaleY(progress, motionAllowed = false), 0f)
            }
            assertEquals(1f, style.scaleX(0f), 0f)
            assertEquals(1f, style.scaleY(0f), 0f)
            assertEquals(1f, style.scaleX(Float.NaN), 0f)
        }
    }

    @Test fun pressIsBoundedAndReleaseCanSettleWithoutAnExcessiveBounce() {
        for (style in ControlFaceStyle.entries) {
            assertTrue(style.scaleX(1f) in .93f..1f)
            assertTrue(style.scaleY(1f) in .93f..1f)
            assertTrue(style.scaleX(.45f) > style.scaleX(1f))
            assertEquals(style.scaleX(1f), style.scaleX(50f), 0f)
            assertTrue(style.scaleX(-50f) in 1f..1.006f)
            assertTrue(style.scaleY(-50f) in 1f..1.006f)
        }
        assertTrue(ControlFaceStyle.Tool.scaleX(1f) < ControlFaceStyle.Filled.scaleX(1f))
        assertTrue(ControlFaceStyle.Text.scaleY(1f) > ControlFaceStyle.Filled.scaleY(1f))
    }

    @Test fun staleTerminalEventsCannotCancelTheNewPress() {
        val owner = GlyphPressOwnership<Any>()
        val first = Any()
        val next = Any()
        assertTrue(owner.begin(first))
        assertTrue(owner.begin(next))
        assertFalse(owner.finish(first))
        assertTrue(owner.finish(next))
        assertFalse(owner.finish(next))
    }

    @Test fun newTapDuringSettleKeepsTheSameOpticalEnergy() {
        for (progress in listOf(1.05f, 1.2f, 1.45f, 1.6f)) {
            assertEquals(glyphTouchBloom(progress), glyphTouchBloom(glyphReentryPhase(progress)), .0001f)
        }
        assertEquals(.4f, glyphReentryPhase(.4f), 0f)
        assertEquals(0f, glyphReentryPhase(Float.NaN), 0f)
        assertTrue(GlyphPressMs <= 125 && GlyphCommitMs + GlyphSettleMs <= 330)
        assertTrue(GlyphSelectionMs > GlyphReturnMs)
    }
}
