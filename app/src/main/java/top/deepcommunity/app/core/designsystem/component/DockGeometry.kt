package top.deepcommunity.app.core.designsystem.component

import kotlin.math.abs

/** In logical slots. Contract toward a round lens without moving its centre. */
internal data class DockTrack(val start: Float, val width: Float)

internal fun dockTrack(position: Float, width: Float, slots: Int, rtl: Boolean): DockTrack {
    require(slots >= 2)
    val span = width.coerceIn(0.01f, 1f)
    val centre = position.coerceIn(0f, slots - 1f) + 0.5f
    return DockTrack((if (rtl) slots - centre else centre) - span * 0.5f, span)
}

/** The lifted lens clears the shell, never changing touch targets. Its centre
 * follows the finger horizontally. The top overhang is at most 1.55 * padding
 * beyond the rail (7.75dp on a dock with a 10dp outer safety margin). */
internal data class LensBounds(val x: Float, val y: Float, val width: Float, val height: Float)

internal fun lensBounds(
    position: Float, slots: Int, rtl: Boolean,
    railWidth: Float, railHeight: Float, padding: Float, lift: Float
): LensBounds {
    val slot = railWidth / slots
    val track = dockTrack(position, 1f, slots, rtl)
    val travel = padding * lift.coerceIn(0f, 1f)
    val dx = minOf(slot * 0.13f, travel * 1.48f)
    val dy = minOf(railHeight * 0.19f, travel * 1.7f)
    return LensBounds(track.start * slot - dx, -dy - travel * 0.85f, slot + 2f * dx, railHeight + 2f * dy)
}

/** One physical finger location maps to a logical tab. Ignore the compose
 * button during scrubs: it remains a separate, explicitly tapped action. */
internal fun scrubSlot(x: Float, width: Int, slots: Int, rtl: Boolean, excluded: Int): Int? {
    if (width <= 0 || x < 0f || x >= width || slots <= 0) return null
    val physical = (x * slots / width).toInt().coerceIn(0, slots - 1)
    val tab = if (rtl) slots - 1 - physical else physical
    return tab.takeUnless { it == excluded }
}

/** A dock drag never waits for a timer. Keep small finger jitter as a tap,
 * lock once an axis wins, and never reinterpret a canceled drag as a click. */
internal class DockDrag(
    private val downX: Float,
    private val downY: Float,
    private val width: Int,
    private val height: Int,
    private val slop: Float,
    private val slots: Int,
    private val rtl: Boolean,
    private val excluded: Int
) {
    enum class Phase { Tap, Drag, Canceled }

    var phase = Phase.Tap
        private set
    var position: Float? = null
        private set
    var target: Int? = null
        private set

    fun move(x: Float, y: Float, interrupted: Boolean = false) {
        if (phase == Phase.Canceled) return
        val dx = abs(x - downX)
        val dy = abs(y - downY)
        if (interrupted || width <= 0 || y < -2f * slop || y > height + 2f * slop ||
            (phase == Phase.Tap && dy >= slop && dy >= dx)) {
            phase = Phase.Canceled
            target = null
            return
        }
        if (phase == Phase.Tap && dx >= slop * 0.5f && dx > dy) phase = Phase.Drag
        if (phase != Phase.Drag) return
        val logical = if (rtl) width - x else x
        position = (logical * slots / width - 0.5f).coerceIn(0f, slots - 1f)
        target = scrubSlot(x, width, slots, rtl, excluded)
    }

    fun release(selected: Int): Int? = target?.takeIf { phase == Phase.Drag && it != selected }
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

/** While the pager is settling after a scrub, use its progress as the sole
 * clock. Never snap the lens back to the page it started on. */
internal fun followPagerRelease(pointer: Float, origin: Float, target: Int, page: Float): Float {
    val distance = target - origin
    if (abs(distance) < 0.001f) return target.toFloat()
    val fraction = ((page - origin) / distance).coerceIn(0f, 1f)
    return pointer + (target - pointer) * fraction
}
