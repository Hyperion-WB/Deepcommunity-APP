package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.theme.THEME_COVER_DURATION
import top.deepcommunity.app.core.designsystem.theme.THEME_REVEAL_DURATION
import top.deepcommunity.app.core.designsystem.theme.THEME_REVERSAL_DURATION
import top.deepcommunity.app.core.designsystem.theme.THEME_VEIL_CREST
import top.deepcommunity.app.core.designsystem.theme.ThemeTransitionPlan
import top.deepcommunity.app.core.designsystem.theme.allowThemeTransition
import top.deepcommunity.app.core.designsystem.theme.planThemeTransition
import top.deepcommunity.app.core.designsystem.theme.themeVeilDuration

class ThemeTransitionPolicyTest {
    @Test fun transitionsBothDirectionsButDoesNotAnimateInitialOrSameMode() {
        assertEquals(ThemeTransitionPlan.CoverAndCommit, plan(false, true, false, 0f))
        assertEquals(ThemeTransitionPlan.CoverAndCommit, plan(true, false, true, 0f))
        assertEquals(ThemeTransitionPlan.Reveal, plan(true, true, true, 0f))
        assertEquals(ThemeTransitionPlan.Reveal, plan(false, false, false, 0f))
    }

    @Test fun rapidRetoggleBeforePaletteCommitRestoresExistingTheme() {
        assertEquals(ThemeTransitionPlan.Reveal, plan(false, false, true, .48f))
        assertEquals(ThemeTransitionPlan.Reveal, plan(true, true, false, .79f))
        assertEquals(ThemeTransitionPlan.CoverAndCommit, plan(false, true, true, .08f))
    }

    @Test fun rapidRetoggleAfterCommitDoesNotFlashOppositeTintAtPeak() {
        assertEquals(ThemeTransitionPlan.RevealThenCover, plan(true, false, true, THEME_VEIL_CREST))
        assertEquals(ThemeTransitionPlan.RevealThenCover, plan(false, true, false, .14f))
        assertEquals(ThemeTransitionPlan.CoverAndCommit, plan(true, false, true, .001f))
    }

    @Test fun reducedMotionAndBatterySaverSkipAnimationEvenDuringAnExistingVeil() {
        assertTrue(allowThemeTransition(true, false))
        assertFalse(allowThemeTransition(false, false))
        assertFalse(allowThemeTransition(true, true))
        assertEquals(ThemeTransitionPlan.Snap, plan(true, false, true, .55f, allowed = false))
        assertEquals(ThemeTransitionPlan.Snap, plan(false, false, true, .55f, allowed = false))
    }

    @Test fun coverAndRevealAreShortAndReversalsUseOnlyRemainingDistance() {
        assertEquals(THEME_COVER_DURATION, themeVeilDuration(0f, THEME_VEIL_CREST, THEME_COVER_DURATION))
        assertEquals(THEME_REVEAL_DURATION, themeVeilDuration(THEME_VEIL_CREST, 0f, THEME_REVEAL_DURATION))
        assertEquals(0, themeVeilDuration(0f, 0f, THEME_REVEAL_DURATION))
        assertEquals(26, themeVeilDuration(THEME_VEIL_CREST / 2f, 0f, THEME_REVERSAL_DURATION))
        assertTrue(THEME_COVER_DURATION + THEME_REVEAL_DURATION <= 220)
    }

    private fun plan(displayed: Boolean, requested: Boolean, tone: Boolean, alpha: Float, allowed: Boolean = true) =
        planThemeTransition(displayed, requested, tone, alpha, allowed)
}
