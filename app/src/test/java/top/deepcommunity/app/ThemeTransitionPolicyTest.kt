package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.theme.THEME_CAPTURE_TIMEOUT_MILLIS
import top.deepcommunity.app.core.designsystem.theme.THEME_BLEND_MILLIS
import top.deepcommunity.app.core.designsystem.theme.THEME_TOTAL_MAX_PIXELS
import top.deepcommunity.app.core.designsystem.theme.ThemeCaptureDemand
import top.deepcommunity.app.core.designsystem.theme.themeCaptureAllocation
import top.deepcommunity.app.core.designsystem.theme.THEME_ROOT_MAX_PIXELS
import top.deepcommunity.app.core.designsystem.theme.THEME_SHEET_MAX_PIXELS
import top.deepcommunity.app.core.designsystem.theme.allowThemeTransition
import top.deepcommunity.app.core.designsystem.theme.canCaptureThemeFrame
import top.deepcommunity.app.core.designsystem.theme.ThemeChangeDecision
import top.deepcommunity.app.core.designsystem.theme.themeChangeDecision
import top.deepcommunity.app.core.designsystem.theme.themeCaptureSize

class ThemeTransitionPolicyTest {
    @Test fun preserveSmallFramesAndReduceReadbackOn1080pPhones() {
        assertEquals(720 to 1600, themeCaptureSize(720, 1600, THEME_ROOT_MAX_PIXELS))
        assertEquals(720 to 900, themeCaptureSize(720, 900, THEME_SHEET_MAX_PIXELS))
        val (w,h) = themeCaptureSize(1080, 2400, THEME_ROOT_MAX_PIXELS)!!
        assertTrue(w < 1080 && h < 2400 && w.toLong()*h <= THEME_ROOT_MAX_PIXELS)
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
        assertTrue(THEME_CAPTURE_TIMEOUT_MILLIS <= 60)
        assertTrue(THEME_BLEND_MILLIS in 220..330)
    }

    @Test fun simultaneousRootAndSheetFramesUseOneTotalCaptureBudget() {
        val demands = listOf(
            ThemeCaptureDemand(1080, 2400, THEME_ROOT_MAX_PIXELS),
            ThemeCaptureDemand(1080, 1900, THEME_SHEET_MAX_PIXELS),
            ThemeCaptureDemand(1080, 80, THEME_SHEET_MAX_PIXELS),
            ThemeCaptureDemand(0, 0, THEME_SHEET_MAX_PIXELS)
        )
        val result = themeCaptureAllocation(demands)
        assertTrue(result.sum() <= THEME_TOTAL_MAX_PIXELS)
        assertTrue(result[0] < THEME_ROOT_MAX_PIXELS)
        assertTrue(result[1] <= THEME_SHEET_MAX_PIXELS)
        assertEquals(0, result[3])
        assertEquals(listOf(400, 0), themeCaptureAllocation(listOf(
            ThemeCaptureDemand(20,20,1000), ThemeCaptureDemand(1,-1,1000)
        )))
    }

}
