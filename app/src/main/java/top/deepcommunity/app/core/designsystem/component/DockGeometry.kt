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

/** One physical finger location maps to a logical tab. Ignore the compose
 * button during scrubs: it remains a separate, explicitly tapped action. */
internal fun scrubSlot(x: Float, width: Int, slots: Int, rtl: Boolean, excluded: Int): Int? {
    if (width <= 0 || x < 0f || x >= width || slots <= 0) return null
    val physical = (x * slots / width).toInt().coerceIn(0, slots - 1)
    val tab = if (rtl) slots - 1 - physical else physical
    return tab.takeUnless { it == excluded }
}

/** Scroll distances are in dp. Only direct user deltas can switch direction;
 * anchor corrections, IME changes and settling flings cannot start a hide. */
internal class DockTravel {
    var hidden = false
        private set
    private var distance = 0f
    private var lastInput = 0L

    fun update(delta: Float, time: Long, userInput: Boolean, pinned: Boolean = false) {
        if (pinned) return show()
        if (!userInput || delta == 0f) return
        if (time - lastInput > 220L) distance = 0f
        lastInput = time
        if (hidden) {
            distance = (distance + delta).coerceAtLeast(0f)
            if (distance >= 12f) show()
        } else {
            distance = (distance + delta).coerceAtMost(0f)
            if (distance <= -30f) {
                hidden = true
                distance = 0f
            }
        }
    }

    fun show() {
        hidden = false
        distance = 0f
    }
}
