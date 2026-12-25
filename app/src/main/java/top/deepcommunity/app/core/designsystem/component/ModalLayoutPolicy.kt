package top.deepcommunity.app.core.designsystem.component

import kotlin.math.min

/** Body size is independent of result count, error text and loading state.
 * Compose height() still obeys the platform sheet's actual keyboard/window
 * constraints; leave space for its handle/top margin on very short windows. */
internal fun stableSheetBodyDp(
    screenHeightDp: Int,
    fraction: Float,
    preferredMinDp: Int,
    preferredMaxDp: Int,
): Float {
    val available = (screenHeightDp.toFloat() - 40f).coerceAtLeast(1f)
    val upper = min(available, preferredMaxDp.coerceAtLeast(1).toFloat())
    val lower = min(upper, preferredMinDp.coerceAtLeast(1).toFloat())
    val ratio = if (fraction.isFinite()) fraction.coerceIn(.1f, 1f) else .65f
    return (screenHeightDp.toFloat() * ratio).coerceIn(lower, upper)
}

/** The sheet's radial light uses a negative Y centre and explicit radius.
 * This is the last potentially coloured pixel (with one pixel of safety). */
internal fun sheetGlowBandPx(heightPx: Float, reachPx: Float): Float {
    if (!heightPx.isFinite() || !reachPx.isFinite() || heightPx <= 0f || reachPx <= 0f) return 0f
    return min(heightPx, reachPx * .72f + 1f)
}

internal fun edgeFeatherMillis(motion: Boolean, entering: Boolean): Int =
    if (!motion) 0 else if (entering) 245 else 205

/** Keep the offscreen surface briefly through a fade-out/edge bounce, never
 * for the lifetime of a fully opaque idle viewport. */
internal fun edgeFeatherReleaseMillis(motion: Boolean): Long =
    if (motion) edgeFeatherMillis(true, entering = false).toLong() + 100L else 0L

internal fun dialogEnterMillis(motion: Boolean): Int = if (motion) 310 else 0

/** The safe opaque fallback snaps back if the system disables blur; when blur
 * becomes available, lower the face opacity naturally after entrance. */
internal fun dialogBlurBlendMillis(motion: Boolean, nativeBlur: Boolean): Int =
    if (motion && nativeBlur) 210 else 0
