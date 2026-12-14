package top.deepcommunity.app.core.designsystem.component

import kotlin.math.abs
import kotlin.math.roundToInt

/** In logical slots. Contract toward a round lens without moving its centre. */
internal data class DockTrack(val start: Float, val width: Float)

internal fun dockTrack(position: Float, width: Float, slots: Int, rtl: Boolean): DockTrack {
    require(slots >= 2)
    val span = width.coerceIn(0.01f, 1f)
    val centre = position.coerceIn(0f, slots - 1f) + 0.5f
    return DockTrack((if (rtl) slots - centre else centre) - span * 0.5f, span)
}

/** Uniform visual zoom only. Never resize the layout or its touch coordinate system. */
internal fun dockZoom(pressure: Float): Float = 1f + .028f * pressure.coerceIn(0f, 1.12f)

/** Content width excludes the glass inset. Use the same endpoints for actual
 * hit slots and optical scaling. Never sacrifice a 48dp hit area to minimize. */
internal fun dockContentWidth(width: Int, inset: Int, minTouch: Int, compact: Float): Int {
    val full = (width - inset * 2).coerceAtLeast(0)
    val icons = maxOf(5 * minTouch, (full * .77f).roundToInt()).coerceAtMost(full)
    return full - ((full - icons) * compact.coerceIn(0f, 1f)).roundToInt()
}

/** The lifted lens clears the shell, never changing touch targets. Its centre
 * follows the finger horizontally. The top overhang is at most 1.55 * padding
 * beyond the rail (7.75dp before pressure zoom, within 18dp headroom). */
internal data class LensBounds(val x: Float, val y: Float, val width: Float, val height: Float)

internal fun lensBounds(
    position: Float, slots: Int, rtl: Boolean,
    railWidth: Float, railHeight: Float, padding: Float, lift: Float, zoom: Float = 1f,
    velocity: Float = 0f, compact: Float = 0f
): LensBounds {
    val slot = railWidth / slots
    val track = dockTrack(position, 1f, slots, rtl)
    val travel = padding * lift.coerceIn(0f, 1f)
    val dx = minOf(slot * 0.13f, travel * 1.48f)
    val dy = minOf(railHeight * 0.19f, travel * 1.7f)
    // Outside the end centres, use bounded resistance instead of a half-slot
    // dead zone. Even the first pixel of a reversal moves the lifted lens.
    val pull = (position - position.coerceIn(0f, slots - 1f)) * slot
    val limit = padding * .8f
    val give = if (limit > 0f) pull / (1f + abs(pull) / limit) else 0f
    val centre = (track.start + .5f) * slot + if (rtl) -give else give
    // The surrounding rail scales about its centre in drawing only. Compensate
    // the lens so its midpoint still tracks the real (unscaled) pointer.
    val local = railWidth * .5f + (centre - railWidth * .5f) / zoom
    // Deform around the centre, not in place of movement. Velocity is in
    // slots/s, so the first derivative of the spring drives the shape at any
    // refresh rate. A contact at either end must not stretch beyond the screen.
    val speed = abs(velocity)
    val energy = speed / (speed + 11f)
    val room = (minOf(local, railWidth - local) - slot * .5f).coerceAtLeast(0f)
    val stretch = minOf(room, slot * .24f * energy)
    val squeeze = railHeight * .078f * energy + minOf(padding, railHeight * .15f) * compact.coerceIn(0f, 1f)
    val halfWidth = slot * .5f + dx + stretch
    return LensBounds(local - halfWidth, squeeze - dy - travel * .85f,
        2f * halfWidth, railHeight + 2f * (dy - squeeze))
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
    private val excluded: Int,
    private val keepHorizontalCapture: Boolean = false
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
        val outside = y < -2f * slop || y > height + 2f * slop
        // After horizontal capture, a thumb naturally arcs above the raised
        // dock. Keep following x and allow re-entry, but don't commit outside.
        if (interrupted || !x.isFinite() || !y.isFinite() || width <= 0 ||
            (outside && (!keepHorizontalCapture || phase != Phase.Drag)) ||
            (phase == Phase.Tap && dy >= slop && dy >= dx)) {
            phase = Phase.Canceled
            position = null
            target = null
            return
        }
        if (phase == Phase.Tap && dx >= slop * 0.5f && dx > dy) phase = Phase.Drag
        if (phase != Phase.Drag) return
        val logical = if (rtl) width - x else x
        val raw = logical * slots / width - .5f
        position = if (keepHorizontalCapture) raw else raw.coerceIn(0f, slots - 1f)
        target = if (outside) null else scrubSlot(x, width, slots, rtl, excluded)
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
