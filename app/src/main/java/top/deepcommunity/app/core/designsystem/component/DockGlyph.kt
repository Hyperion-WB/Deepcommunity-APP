package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

/** Route icons are small layered drawings. Selection animates contour points,
 * adds pigment inside the drawing, and brings the inset detail in last. */
@Composable
internal fun DockGlyph(
    tab: MainTab, active: Boolean, ink: Color, accent: Color, press: State<Float>, modifier: Modifier
) {
    val enabled = LocalGlyphMotionEnabled.current
    val target = if (active) 1f else 0f
    val selected = animateFloatAsState(target,
        if (enabled) tween(if (active) 510 else 315, easing = glyphEasing)
        else snap(), label = "dock-glyph-morph")
    val contour = remember { Path() }
    val sketch = remember { Path() }
    val ruler = remember { PathMeasure() }
    Canvas(modifier) {
        val phase = if (enabled) selected.value else target
        val p = GlyphStages.at(phase)
        val touch = if (enabled) press.value else 0f
        val energy = dockGlyphEnergy(phase, touch, enabled)
        val trace = actionStrokeFraction(touch, phase, enabled)
        val unit = size.minDimension / 24f
        val ox = center.x - 12 * unit
        val oy = center.y - 12 * unit
        fun x(v: Float) = ox + v * unit
        fun y(v: Float) = oy + v * unit
        fun at(a: Float, b: Float) = Offset(x(a), y(b))
        val width = unit * 1.7f
        fun stroke(path: Path) {
            val line = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(path, ink, alpha = if (trace < 1f) .41f else 1f, style = line)
            if (trace < 1f) {
                ruler.setPath(path, false)
                sketch.reset()
                if (ruler.getSegment(0f, ruler.length * trace, sketch, true)) {
                    drawPath(sketch, ink, style = line)
                }
            }
        }
        fun fill(path: Path) {
            if (p.pigment > 0f) drawPath(path, accent, alpha = .40f * p.pigment)
        }
        fun segment(a: Offset, b: Offset, color: Color = ink, opacity: Float = 1f, weight: Float = width) {
            drawLine(color, a, b, strokeWidth = weight, cap = StrokeCap.Round, alpha = opacity)
        }
        when (tab) {
            MainTab.HOME -> {
                val eave = glyphMix(9.5f, 7.55f, p.contour) - 2.5f * energy
                val ridge = glyphMix(5f, 3.8f, p.contour) - 2.1f * energy
                val path = contour.apply {
                    reset()
                    moveTo(x(4.4f), y(18.1f))
                    lineTo(x(4.4f), y(eave + 2.1f))
                    quadraticTo(x(4.4f), y(eave + .8f), x(5.5f), y(eave))
                    lineTo(x(10.5f), y(ridge + .8f))
                    quadraticTo(x(12f), y(ridge - .7f), x(13.5f), y(ridge + .8f))
                    lineTo(x(18.5f), y(eave))
                    quadraticTo(x(19.6f), y(eave + .8f), x(19.6f), y(eave + 2.1f))
                    lineTo(x(19.6f), y(18.1f))
                    quadraticTo(x(19.6f), y(20.4f), x(17.5f), y(20.4f))
                    lineTo(x(6.5f), y(20.4f))
                    quadraticTo(x(4.4f), y(20.4f), x(4.4f), y(18.1f))
                    close()
                }
                fill(path); stroke(path)
                val opening = p.detail
                val dw = glyphMix(1.65f, 2.75f, opening) + .3f * energy
                val dh = glyphMix(1.65f, 3.55f, opening) + .4f * energy
                val lift = 1.85f * energy
                val hatch = at(12f - dw, 14.65f - dh - lift)
                val corner = CornerRadius(unit * glyphMix(1.65f, 1.5f, opening))
                if (opening > 0f) {
                    drawRoundRect(accent, hatch, Size(dw * 2 * unit, dh * 2 * unit), corner,
                        alpha = opening * .62f)
                }
                drawRoundRect(ink, hatch, Size(dw * 2 * unit, dh * 2 * unit), corner,
                    style = Stroke(width * .70f))

            }
            MainTab.CHAT -> {
                val tail = glyphMix(17.4f, 21.0f, p.contour) + 1.65f * energy
                val tip = glyphMix(8.2f, 5.5f, p.contour) - 1.7f * energy
                val path = contour.apply {
                    reset()
                    moveTo(x(7.4f), y(4.6f))
                    lineTo(x(16.6f), y(4.6f))
                    quadraticTo(x(21f), y(4.6f), x(21f), y(9f))
                    lineTo(x(21f), y(12.8f))
                    quadraticTo(x(21f), y(17.3f), x(16.6f), y(17.3f))
                    lineTo(x(9f), y(17.3f))
                    quadraticTo(x(6.6f), y(tail - .4f), x(tip), y(tail))
                    quadraticTo(x(5.3f), y(tail - 1.0f), x(5.3f), y(16.7f))
                    quadraticTo(x(3f), y(15.5f), x(3f), y(12.5f))
                    lineTo(x(3f), y(9f))
                    quadraticTo(x(3f), y(4.6f), x(7.4f), y(4.6f))
                    close()
                }
                fill(path); stroke(path)
                repeat(3) { i ->
                    val trajectory = if (touch in .01f..1f) touch else phase
                    val start = .06f + i * .15f
                    val rise = if (enabled) glyphPulse(trajectory, start, start + .24f, start + .60f) else 0f
                    val step = glyphStage(p.detail, i * .16f, .65f + i * .16f)
                    val xx = 8f + i * 4f
                    val yy = 11.3f - 4.25f * rise
                    drawCircle(ink, unit * glyphMix(.80f, 1.60f, maxOf(step * .55f, rise)), at(xx, yy),
                        alpha = .50f + .50f * maxOf(step, rise))
                }
            }
            MainTab.NOTIFICATION -> {
                val lip = glyphMix(16.8f, 17.9f, p.contour) + .65f * energy
                val shoulder = glyphMix(8.2f, 6.1f, p.contour) - 1.0f * energy
                val spread = 1.65f * energy
                val path = contour.apply {
                    reset()
                    moveTo(x(4.4f - spread), y(lip))
                    quadraticTo(x(6.3f), y(lip - .8f), x(6.5f), y(14f))
                    lineTo(x(6.5f), y(11.4f))
                    cubicTo(x(6.5f), y(shoulder), x(9.1f), y(5.1f), x(12f), y(5.1f))
                    cubicTo(x(14.9f), y(5.1f), x(17.5f), y(shoulder), x(17.5f), y(11.4f))
                    lineTo(x(17.5f), y(14f))
                    quadraticTo(x(17.7f), y(lip - .8f), x(19.6f + spread), y(lip))
                    close()
                }
                fill(path); stroke(path)
                segment(at(12f, 3.4f), at(12f, 4.7f))
                val swing = if (enabled) maxOf(glyphPulse(phase, .10f, .37f, .79f),
                    glyphPulse(touch, .10f, .40f, .87f)) else 0f
                val v = glyphMix(19.7f, 20.6f, p.detail) + .60f * energy
                drawCircle(if (active) accent else ink, unit * (1.05f + .36f * swing),
                    at(12f + 3.1f * swing, v))
                if (energy > .06f) {
                    for (side in -1..1 step 2) {
                        drawCircle(accent, unit * (.45f + .59f * energy),
                            at(12f + side * (7.2f + 2.3f * energy), 10.6f - 3.0f * energy),
                            alpha = energy * .88f)
                    }
                }
            }
            MainTab.PROFILE -> {
                // A small friendly face. Ears unfold and eyes blink, rather than the whole icon wobbling.
                val perk = 1.66f * energy + .70f * p.contour
                val head = contour.apply {
                    reset()
                    moveTo(x(5.8f), y(10.2f))
                    cubicTo(x(3f - perk), y(8.3f), x(3.4f - perk), y(4.6f - perk), x(6.0f), y(4.6f - perk))
                    quadraticTo(x(7.7f), y(4.6f - perk), x(8.5f), y(6.4f))
                    quadraticTo(x(12f), y(5.3f), x(15.5f), y(6.4f))
                    quadraticTo(x(16.3f), y(4.6f - perk), x(18.0f), y(4.6f - perk))
                    cubicTo(x(20.6f + perk), y(4.6f - perk), x(21f + perk), y(8.3f), x(18.2f), y(10.2f))
                    cubicTo(x(21.0f), y(16.0f), x(17.8f), y(20.6f), x(12f), y(20.6f))
                    cubicTo(x(6.2f), y(20.6f), x(3.0f), y(16.0f), x(5.8f), y(10.2f))
                    close()
                }
                fill(head); stroke(head)
                val blink = if (enabled) maxOf(
                    glyphPulse(phase, .35f, .55f, .79f),
                    glyphPulse(touch, .29f, .56f, .88f)
                ) else 0f
                for (side in -1..1 step 2) {
                    val point = at(12f + side * 2.9f, 12.7f)
                    drawOval(ink, Offset(point.x - unit * .82f, point.y - unit * .97f * (1f - .68f * blink)),
                        Size(unit * 1.64f, unit * 1.94f * (1f - .68f * blink)))
                }
                val smile = contour.apply {
                    reset()
                    moveTo(x(10.5f), y(15.6f - .48f * energy))
                    quadraticTo(x(12f), y(16.7f + p.detail * 1.40f + energy * 1.25f), x(13.5f), y(15.6f - .48f * energy))
                }
                drawPath(smile, ink, style = Stroke(width * .75f, cap = StrokeCap.Round))
            }
            MainTab.CREATE -> {
                val rise = glyphTouchBloom(touch)
                val arm = glyphMix(5.0f, 9.0f, rise)
                val cross = glyphMix(5.0f, 7.8f, rise)
                segment(at(12f - arm, 12f), at(12f + arm, 12f))
                segment(at(12f, 12f - cross), at(12f, 12f + cross))
            }
        }
    }
}
