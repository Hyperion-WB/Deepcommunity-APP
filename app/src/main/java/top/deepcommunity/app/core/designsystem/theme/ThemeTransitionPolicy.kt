package top.deepcommunity.app.core.designsystem.theme

import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val THEME_BLEND_MILLIS = 270
// A theme tap must never wait for a slow GPU readback beyond this budget.
internal const val THEME_CAPTURE_TIMEOUT_MILLIS = 56L
internal const val THEME_ROOT_MAX_PIXELS = 1_600_000
internal const val THEME_SHEET_MAX_PIXELS = 720_000
internal const val THEME_TOTAL_MAX_PIXELS = 2_100_000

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

internal data class ThemeCaptureDemand(val width: Int, val height: Int, val cap: Int)

/** Bound simultaneous old-frame textures from the activity and any sheet.
 * Multiple small faces must not each allocate their maximum on a rapid tap. */
internal fun themeCaptureAllocation(
    demands: List<ThemeCaptureDemand>, totalCap: Int = THEME_TOTAL_MAX_PIXELS
): List<Int> {
    if (totalCap <= 0) return demands.map { 0 }
    val requested = demands.map { demand ->
        if (demand.width <= 0 || demand.height <= 0 || demand.cap <= 0) 0L
        else minOf(demand.width.toLong() * demand.height, demand.cap.toLong())
    }
    val total = requested.sum()
    if (total <= totalCap) return requested.map { it.toInt() }
    return requested.map { (it * totalCap / total).toInt() }
}

internal fun canCaptureThemeFrame(secure: Boolean, attached: Boolean, visible: Boolean) =
    !secure && attached && visible

internal enum class ThemeChangeDecision { Snap, CaptureThenCommit, FinishFade }

internal fun <T> themeChangeDecision(displayed: T, requested: T, allowed: Boolean) =
    when {
        !allowed -> ThemeChangeDecision.Snap
        displayed == requested -> ThemeChangeDecision.FinishFade
        else -> ThemeChangeDecision.CaptureThenCommit
    }
