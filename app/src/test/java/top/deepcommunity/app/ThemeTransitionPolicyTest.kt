package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.theme.THEME_CAPTURE_TIMEOUT_MILLIS
import top.deepcommunity.app.core.designsystem.theme.THEME_BLEND_MILLIS
import top.deepcommunity.app.core.designsystem.theme.THEME_ROOT_MAX_PIXELS
import top.deepcommunity.app.core.designsystem.theme.THEME_SHEET_MAX_PIXELS
import top.deepcommunity.app.core.designsystem.theme.allowThemeTransition
import top.deepcommunity.app.core.designsystem.theme.canCaptureThemeFrame
import top.deepcommunity.app.core.designsystem.theme.ThemeChangeDecision
import top.deepcommunity.app.core.designsystem.theme.themeChangeDecision
import top.deepcommunity.app.core.designsystem.theme.themeCaptureSize

class ThemeTransitionPolicyTest {
    @Test fun unchangedResolutionForOrdinaryPhoneAndDrawer() {
        assertEquals(1080 to 2400, themeCaptureSize(1080, 2400, THEME_ROOT_MAX_PIXELS))
        assertEquals(1080 to 900, themeCaptureSize(1080, 900, THEME_SHEET_MAX_PIXELS))
    }

    @Test fun higherResolutionsStayWithinMemoryBoundAndPreserveAspect() {
        for ((w, h) in listOf(1440 to 3200, 3840 to 2160, 1 to Int.MAX_VALUE, Int.MAX_VALUE to 1)) {
            val (cw, ch) = themeCaptureSize(w, h, THEME_ROOT_MAX_PIXELS)!!
            assertTrue(cw in 1..w && ch in 1..h)
            assertTrue(cw.toLong() * ch <= THEME_ROOT_MAX_PIXELS)
            if (w > 1 && h > 1) assertEquals(w.toDouble() / h, cw.toDouble() / ch, .002)
        }
    }

    @Test fun unlaidOutViewsDoNotAllocate() {
        assertNull(themeCaptureSize(0, 250, THEME_ROOT_MAX_PIXELS))
        assertNull(themeCaptureSize(390, -1, THEME_ROOT_MAX_PIXELS))
        assertNull(themeCaptureSize(390, 850, 0))
    }

    @Test fun reducedMotionSaverAndProtectedOrHiddenWindowsDoNotAnimateOrCapture() {
        assertTrue(allowThemeTransition(true, false))
        assertFalse(allowThemeTransition(false, false))
        assertFalse(allowThemeTransition(true, true))
        assertTrue(canCaptureThemeFrame(false, true, true))
        assertFalse(canCaptureThemeFrame(true, true, true))
        assertFalse(canCaptureThemeFrame(false, false, true))
        assertFalse(canCaptureThemeFrame(false, true, false))
    }

    @Test fun sameModeDoesNotCaptureButRapidReversalUsesTheCurrentFrame() {
        assertEquals(ThemeChangeDecision.FinishFade, themeChangeDecision(false, false, true))
        assertEquals(ThemeChangeDecision.FinishFade, themeChangeDecision(true, true, true))
        assertEquals(ThemeChangeDecision.CaptureThenCommit, themeChangeDecision(false, true, true))
        assertEquals(ThemeChangeDecision.CaptureThenCommit, themeChangeDecision(true, false, true))
        assertEquals(ThemeChangeDecision.Snap, themeChangeDecision(true, false, false))
    }

    @Test fun captureAndOneContinuousRevealStayBounded() {
        assertTrue(THEME_CAPTURE_TIMEOUT_MILLIS <= 100)
        assertTrue(THEME_BLEND_MILLIS in 220..330)
    }
}
