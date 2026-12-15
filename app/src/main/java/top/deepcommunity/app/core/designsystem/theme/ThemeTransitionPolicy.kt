package top.deepcommunity.app.core.designsystem.theme

import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val THEME_BLEND_MILLIS = 270
internal const val THEME_CAPTURE_TIMEOUT_MILLIS = 80L
internal const val THEME_ROOT_MAX_PIXELS = 2_800_000
internal const val THEME_SHEET_MAX_PIXELS = 1_400_000

internal fun allowThemeTransition(animatorsEnabled: Boolean, powerSaver: Boolean): Boolean =
    animatorsEnabled && !powerSaver

internal fun themeCaptureSize(width: Int, height: Int, maxPixels: Int): Pair<Int, Int>? {
    if (width <= 0 || height <= 0 || maxPixels <= 0) return null
    val pixels = width.toLong() * height
    if (pixels <= maxPixels) return width to height
    val scale = sqrt(maxPixels.toDouble() / pixels)
    val w = (width * scale).roundToInt().coerceIn(1, minOf(width, maxPixels))
    val h = (height * scale).roundToInt().coerceIn(1, minOf(height, maxPixels / w))
    return w to h
}

internal fun canCaptureThemeFrame(secure: Boolean, attached: Boolean, visible: Boolean) =
    !secure && attached && visible

internal enum class ThemeChangeDecision { Snap, CaptureThenCommit, FinishFade }

internal fun themeChangeDecision(displayedDark: Boolean, requestedDark: Boolean, allowed: Boolean) =
    when {
        !allowed -> ThemeChangeDecision.Snap
        displayedDark == requestedDark -> ThemeChangeDecision.FinishFade
        else -> ThemeChangeDecision.CaptureThenCommit
    }
