package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

internal enum class ComposerGlyph { InputMode, Photo, Collapse, Close, Send }

/** The face and keyboard share the same outline. A state change runs the
 * morph even if accessibility activation or IME focus cancels the touch. */
@Composable
internal fun ComposerToolGlyph(
    kind: ComposerGlyph,
    label: String?,
    modifier: Modifier,
    keyboard: Boolean = false,
    tint: Color = LocalContentColor.current,
    sendFlight: State<Float>? = null,
    motionAllowed: Boolean = true,
) {
    val motion = LocalGlyphMotionEnabled.current && motionAllowed
    val gesture = LocalGlyphSignal.current
    val mode = animateFloatAsState(
        if (keyboard && kind == ComposerGlyph.InputMode) 1f else 0f,
        if (motion) tween(380, easing = glyphEasing) else snap(),
        label = "keyboard-face-morph"
    )
    val mirror = kind == ComposerGlyph.Send && LocalLayoutDirection.current == LayoutDirection.Rtl
    val contour = remember { Path() }
    val detail = remember { Path() }
    val sketch = remember { Path() }
    val ruler = remember { PathMeasure() }
    Canvas(if (label == null) modifier else modifier.semantics { contentDescription = label }) {
        val unit = size.minDimension / 24f
        if (unit <= 0f) return@Canvas
        val touch = if (motion) gesture.value else 0f
        val p = if (motion) mode.value else if (keyboard && kind == ComposerGlyph.InputMode) 1f else 0f
        val send = sendGlyphFrame(if (motion) sendFlight?.value ?: 0f else 0f)
        val flight = if (kind == ComposerGlyph.Send && motion) send.flight else 0f
        val driftX = 5.4f * flight
        val driftY = -4.4f * flight
        val bloom = glyphTouchBloom(touch)
        val unfold = glyphStage(p, .09f, .87f)
        val trace = actionStrokeFraction(touch, p, motion)
        fun x(v: Float) = center.x + ((if (mirror) 12f - v - driftX else v - 12f + driftX) * unit)
        fun y(v: Float) = center.y + (v - 12f + driftY) * unit
        fun point(x: Float, y: Float) = Offset(
            center.x + ((if (mirror) 12f - x - driftX else x - 12f + driftX) * unit), center.y + (y - 12f + driftY) * unit
        )
        val pen = Stroke(unit * 1.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun segment(ax: Float, ay: Float, bx: Float, by: Float, alpha: Float = 1f) =
            drawLine(tint, point(ax, ay), point(bx, by), pen.width, StrokeCap.Round, alpha = alpha)
        fun ink(path: Path, alpha: Float = 1f) = drawPath(path, tint, alpha, style = pen)
        fun traced(path: Path) {
            if (trace >= 1f) {
                ink(path)
                return
            }
            ink(path, .42f)
            ruler.setPath(path, false)
            sketch.reset()
            if (ruler.getSegment(0f, ruler.length * trace, sketch, true)) ink(sketch)
        }
        fun roundedFrame(left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
            val r = minOf(radius, (right - left) * .5f, (bottom - top) * .5f)
            contour.reset()
            with(contour) {
                moveTo(x(left + r), y(top))
                lineTo(x(right - r), y(top))
                quadraticTo(x(right), y(top), x(right), y(top + r))
                lineTo(x(right), y(bottom - r))
                quadraticTo(x(right), y(bottom), x(right - r), y(bottom))
                lineTo(x(left + r), y(bottom))
                quadraticTo(x(left), y(bottom), x(left), y(bottom - r))
                lineTo(x(left), y(top + r))
                quadraticTo(x(left), y(top), x(left + r), y(top))
                close()
            }
        }
        contour.reset()
        detail.reset()
        when (kind) {
            ComposerGlyph.InputMode -> {
                val width = glyphMix(8.5f, 9.65f, unfold) + .65f * bloom
                val height = glyphMix(8.5f, 6.15f, unfold) - .45f * bloom
                roundedFrame(12f - width, 12f - height, 12f + width, 12f + height,
                    glyphMix(8.45f, 2.7f, unfold))
                val pigment = .15f * maxOf(bloom, glyphAccent(p))
                if (pigment > 0f) drawPath(contour, tint, pigment)
                traced(contour)
                // The two eyes turn into the middle keys; the smile becomes the spacebar.
                val blink = glyphPulse(touch, .10f, .38f, .67f) * (1f - p)
                val keyY = glyphMix(9.65f, 9.9f, p)
                val keyR = glyphMix(1.04f, .73f, p) * (1f - .70f * blink)
                drawCircle(tint, unit * keyR, point(glyphMix(8.6f, 10.2f, p), keyY))
                drawCircle(tint, unit * keyR, point(glyphMix(15.4f, 13.8f, p), keyY))
                val keys = glyphStage(p, .29f, .86f)
                if (keys > 0f) {
                    drawCircle(tint, unit * .75f, point(6.8f, glyphMix(12.1f, 9.9f, keys)), alpha = keys)
                    drawCircle(tint, unit * .75f, point(17.2f, glyphMix(12.1f, 9.9f, keys)), alpha = keys)
                    for (i in 0..4) {
                        val k = glyphStage(p, .43f + .04f * i, .82f + .03f * i)
                        if (k > 0f) drawCircle(tint, unit * .68f * k, point(5.9f + i * 3.05f, 12.7f), alpha = k)
                    }
                }
                val mouthY = glyphMix(13.2f, 15.15f, p)
                val width2 = glyphMix(3.9f, 4.4f, p)
                detail.moveTo(x(12f - width2), y(mouthY))
                detail.quadraticTo(x(12f), y(mouthY + (3.9f + 1.55f * bloom) * (1f - p)),
                    x(12f + width2), y(mouthY))
                ink(detail)
            }
            ComposerGlyph.Photo -> {
                roundedFrame(3.9f - .85f * bloom, 4.3f - .8f * bloom,
                    20.1f + .85f * bloom, 19.7f + .7f * bloom, 3.15f)
                traced(contour)
                val sun = glyphPulse(touch, .09f, .55f, .99f)
                drawCircle(tint, unit * (1.18f + .70f * sun), point(14.9f + .9f * sun, 9.1f - 1.4f * sun))
                detail.moveTo(x(5.5f), y(17.2f))
                detail.quadraticTo(x(8.1f), y(14.5f - 2.6f * bloom), x(10.1f), y(12.3f - 1.6f * bloom))
                detail.quadraticTo(x(12.0f), y(14.0f - .6f * bloom), x(13.9f), y(16.6f))
                detail.lineTo(x(16.05f), y(14.6f - 1.25f * bloom))
                detail.lineTo(x(18.6f), y(17.05f))
                ink(detail)
            }
            ComposerGlyph.Collapse -> {
                val span = glyphMix(5.5f, 7.75f, bloom)
                val wing = glyphMix(9f, 7.9f, bloom)
                val tip = glyphMix(14.9f, 18f, bloom)
                contour.moveTo(x(12f - span), y(wing))
                contour.quadraticTo(x(9.5f), y(13.5f), x(12f), y(tip))
                contour.quadraticTo(x(14.5f), y(13.5f), x(12f + span), y(wing))
                traced(contour)
            }
            ComposerGlyph.Close -> {
                val inset = glyphMix(6.9f, 5.15f, bloom)
                val end = 24f - inset
                val crossing = glyphStage(touch, 0f, .76f)
                segment(inset, inset, end, end, if (trace < 1f) .45f else 1f)
                segment(end, inset, inset, end, if (trace < 1f) .45f else 1f)
                if (trace < 1f) {
                    segment(inset, inset, glyphMix(inset, end, crossing), glyphMix(inset, end, crossing))
                    segment(end, inset, glyphMix(end, inset, crossing), glyphMix(inset, end, crossing))
                }
            }
            ComposerGlyph.Send -> {
                val fold = maxOf(.72f * bloom, send.fold)
                val tipX = 20.1f + 1.25f * fold
                val tipY = 4.45f - 1.65f * fold
                val tailX = 9.8f + 1.9f * fold
                val tailY = 14.0f - 1.6f * fold
                val alpha = 1f - send.fade
                // Bend the wings and crease instead of filling an angular plate.
                contour.moveTo(x(tailX), y(tailY))
                contour.cubicTo(x(7.5f), y(13.45f - fold), x(5.15f), y(12.75f - fold), x(4.5f), y(11.25f))
                contour.quadraticTo(x(4.02f), y(10.04f - fold), x(5.76f), y(9.40f - fold))
                contour.quadraticTo(x(12.4f), y(7.55f - fold), x(tipX), y(tipY))
                contour.quadraticTo(x(tipX + .94f), y(tipY - .30f), x(tipX + .65f), y(tipY + .79f))
                contour.quadraticTo(x(18.55f + fold), y(13.2f - fold), x(16f + fold), y(19.35f - 1.8f * fold))
                contour.quadraticTo(x(15.4f + fold), y(20.55f - 2.4f * fold), x(14.15f + fold), y(19.25f - 2.1f * fold))
                contour.quadraticTo(x(12.0f), y(16.4f - fold), x(tailX), y(tailY))
                ink(contour, alpha)
                detail.moveTo(x(tailX), y(tailY))
                detail.quadraticTo(x(13.2f + fold), y(11.3f), x(17.4f + fold), y(7.85f - fold))
                ink(detail, alpha)
                if (send.trail > 0f) {
                    // Dots stay at the launch point; the wings leave them behind.
                    for (i in 0..2) {
                        val origin = 5.1f + i * 2.15f
                        val dx = (origin - 12f) * unit * if (mirror) -1f else 1f
                        drawCircle(tint, unit * (.62f + .24f * i) * send.trail,
                            Offset(center.x + dx, center.y + (7.1f - i * 2.08f + flight) * unit),
                            alpha = send.trail * (.54f + .10f * i))
                    }
                }
            }
        }
    }
}

/** The click/IME action counts as a single committed launch. Waiting and
 * button enabled changes do not replace the artwork during its exit. */
@Composable
internal fun rememberSendGlyphFlight(sequence: Int, motionAllowed: Boolean = true): State<Float> {
    if (!LocalGlyphMotionEnabled.current || !motionAllowed) return IdleGlyphSignal
    val sequenceGate = remember { SendGlyphCoalescer(sequence) }
    val latest = rememberUpdatedState(sequence)
    val animation = remember { Animatable(0f) }
    // This is optical only. A later send never restarts a moving picture or
    // queues another network operation. Coalesce all launches during one flight,
    // but accept a new tap once the prior optical effect has finished.
    LaunchedEffect(animation) {
        snapshotFlow { latest.value }.collect { next ->
            if (sequenceGate.begin(next)) {
                animation.snapTo(.0001f)
                animation.animateTo(1f, tween(420))
                animation.snapTo(0f)
                sequenceGate.settle(latest.value)
            }
        }
    }
    return animation.asState()
}

@Composable
internal fun ComposerSendFeedback(
    sending: Boolean,
    flight: State<Float>,
    tint: Color,
    modifier: Modifier,
    label: String? = "发送",
    motionAllowed: Boolean = true,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        val showFlight = remember(flight, motionAllowed) {
            derivedStateOf { motionAllowed && flight.value > 0f && flight.value < .94f }
        }
        if (sending && !showFlight.value) {
            GlassWaitingMark(
                Modifier.size(18.dp).semantics { contentDescription = "正在发送" },
                color = tint, strokeWidth = 2.dp,
            )
        } else {
            ComposerToolGlyph(ComposerGlyph.Send, label, Modifier.matchParentSize(),
                tint = tint, sendFlight = flight, motionAllowed = motionAllowed)
        }
    }
}
