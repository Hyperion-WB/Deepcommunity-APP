package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
    tint: Color = LocalContentColor.current
) {
    val motion = LocalGlyphMotionEnabled.current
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
        val bloom = glyphTouchBloom(touch)
        val unfold = glyphStage(p, .09f, .87f)
        val trace = actionStrokeFraction(touch, p, motion)
        fun x(v: Float) = center.x + ((if (mirror) 12f - v else v - 12f) * unit)
        fun y(v: Float) = center.y + (v - 12f) * unit
        fun point(x: Float, y: Float) = Offset(
            center.x + ((if (mirror) 12f - x else x - 12f) * unit), center.y + (y - 12f) * unit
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
                val reach = 1.55f * bloom
                contour.moveTo(x(4.05f - .7f * bloom), y(10.0f))
                contour.lineTo(x(20.1f + .55f * bloom), y(3.85f - reach))
                contour.quadraticTo(x(21.0f), y(3.55f - reach), x(20.8f), y(4.6f - reach))
                contour.lineTo(x(15.8f), y(20.8f))
                contour.quadraticTo(x(15.55f), y(21.8f), x(14.8f), y(20.9f))
                contour.lineTo(x(10.15f), y(14.65f))
                contour.close()
                if (bloom > 0f) drawPath(contour, tint, alpha = .20f * bloom)
                traced(contour)
                segment(10.15f, 14.65f, 16.5f + bloom, 8.4f - reach)
            }
        }
    }
}
