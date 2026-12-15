package top.deepcommunity.app.core.designsystem.theme

import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class ThemeTransitionPlan { Snap, Reveal, CoverAndCommit, RevealThenCover }

internal const val THEME_VEIL_CREST = .96f
internal const val THEME_VEIL_VISIBLE = .002f
internal const val THEME_COVER_DURATION = 88
internal const val THEME_REVEAL_DURATION = 125
internal const val THEME_REVERSAL_DURATION = 52

internal fun allowThemeTransition(animatorsEnabled: Boolean, powerSaver: Boolean): Boolean =
    animatorsEnabled && !powerSaver

internal fun planThemeTransition(
    displayedDark: Boolean,
    requestedDark: Boolean,
    veilDark: Boolean,
    opacity: Float,
    animationsAllowed: Boolean
): ThemeTransitionPlan = when {
    !animationsAllowed -> ThemeTransitionPlan.Snap
    displayedDark == requestedDark -> ThemeTransitionPlan.Reveal
    veilDark != requestedDark && opacity > THEME_VEIL_VISIBLE -> ThemeTransitionPlan.RevealThenCover
    else -> ThemeTransitionPlan.CoverAndCommit
}

/** Reversals keep the current opacity velocity small; a tiny remaining
 * distance needs at most a frame, not another full-duration transition. */
internal fun themeVeilDuration(from: Float, to: Float, fullDuration: Int): Int =
    (fullDuration * (abs(to - from) / THEME_VEIL_CREST).coerceIn(0f, 1f)).roundToInt()
