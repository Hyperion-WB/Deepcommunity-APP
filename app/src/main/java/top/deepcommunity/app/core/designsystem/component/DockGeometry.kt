package top.deepcommunity.app.core.designsystem.component

import kotlin.math.abs

/** Measured in tab slots. Bound the elastic trail even on a mid-flight reversal. */
internal data class DockTrack(val start: Float, val width: Float)

internal fun dockTrack(head: Float, tail: Float, slots: Int, rtl: Boolean): DockTrack {
    require(slots >= 2)
    val lag = (head - tail).coerceIn(-0.28f, 0.28f)
    val width = 1f + abs(lag)
    val limit = slots - width
    val start = (head - lag.coerceAtLeast(0f)).coerceIn(0f, limit)
    return DockTrack(if (rtl) limit - start else start, width)
}
