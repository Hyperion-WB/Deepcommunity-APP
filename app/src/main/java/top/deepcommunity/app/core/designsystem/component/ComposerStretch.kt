package top.deepcommunity.app.core.designsystem.component

import kotlin.math.abs

/** Finger travel in dp, not a proportion of the screen. The glass stretches
 * by the same number of pixels at each edge on a tablet or a narrow phone.
 * Inline the result: this runs from the layer block, never from layout. */
internal inline fun composerStretch(
    dx: Float, dy: Float, pressure: Float,
    apply: (shiftX: Float, shiftY: Float, growX: Float, growY: Float) -> Unit
) {
    val x = dx / (18f + abs(dx))
    val y = dy / (14f + abs(dy))
    val lift = pressure.coerceIn(-.09f, 1f)
    apply(
        3.5f * x * lift,
        (-1.65f + 1.8f * y) * lift,
        (1.4f + 1.75f * abs(x) - .6f * abs(y)) * lift,
        (1.35f + .85f * abs(y) - .45f * abs(x)) * lift
    )
}

/** Let real text drags, scrolling and selection take visual precedence too. */
internal fun followsComposerTouch(
    dx: Float, dy: Float, slop: Float, consumed: Boolean, longPress: Boolean
): Boolean = !longPress && dx.isFinite() && dy.isFinite() &&
    !(consumed && (abs(dx) > slop || abs(dy) > slop)) &&
    !(abs(dy) > slop && abs(dy) > abs(dx))

/** A downward gesture must stay close to vertical, and never win over a
 * selection or horizontal edit. Coordinates are in the same pixel space. */
internal fun followsComposerDismissDirection(dx: Float, dy: Float, slop: Float): Boolean =
    dx.isFinite() && dy.isFinite() && dy >= -slop &&
        (abs(dx) <= slop || dy >= abs(dx) * 1.2f)

internal fun composerDismissReached(dx: Float, dy: Float, threshold: Float): Boolean =
    dx.isFinite() && dy.isFinite() && dy >= threshold && dy >= abs(dx) * 1.2f
