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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

/** Route icons are small layered drawings. Selection animates contour points,
 * exposes the face from the bottom, and brings the inset detail in last. */
@Composable
internal fun DockGlyph(
    tab: MainTab, active: Boolean, ink: Color, accent: Color, press: State<Float>, modifier: Modifier
) {
    val enabled = LocalGlyphMotionEnabled.current
    val target = if (active) 1f else 0f
    val selected = animateFloatAsState(target,
        if (enabled) tween(if (active) GlyphSelectionMs else GlyphReturnMs, easing = glyphEasing)
        else snap(), label = "dock-glyph-morph")
    val contour = remember { Path() }
    Canvas(modifier) {
        val phase = if (enabled) selected.value else target
        val p = GlyphStages.at(phase)
        val touch = if (enabled) press.value else 0f
        val accentSweep = if (enabled) maxOf(glyphAccent(phase), touch * .74f) else 0f
        val unit = size.minDimension / 24f
        val ox = center.x - 12 * unit
        val oy = center.y - 12 * unit
        fun x(v: Float) = ox + v * unit
        fun y(v: Float) = oy + v * unit
        fun at(a: Float, b: Float) = Offset(x(a), y(b))
        val width = unit * 1.8f
        fun stroke(path: Path, color: Color = ink) {
            drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        fun fill(path: Path) {
            if (p.pigment > 0f) clipRect(top = y(glyphMix(22f, 2f, p.pigment))) {
                drawPath(path, accent, alpha = .24f)
            }
        }
        fun segment(a: Offset, b: Offset, color: Color = ink, opacity: Float = 1f, weight: Float = width) {
            drawLine(color, a, b, strokeWidth = weight, cap = StrokeCap.Round, alpha = opacity)
        }
        when (tab) {
            MainTab.HOME -> {
                val eave = glyphMix(8.8f, 7.1f, p.contour) - 1.45f * accentSweep
                val ridge = glyphMix(4.2f, 3.0f, p.contour) - .90f * accentSweep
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
                val dw = glyphMix(1.65f, 2.30f, opening)
                val dh = glyphMix(1.65f, 3.06f, opening)
                val lift = .85f * accentSweep
                val hatch = at(12f - dw, 14.65f - dh - lift)
                val corner = CornerRadius(unit * glyphMix(1.65f, 1.5f, opening))
                if (opening > 0f) {
                    drawRoundRect(accent, hatch, Size(dw * 2 * unit, dh * 2 * unit), corner,
                        alpha = opening * .62f)
                }
                drawRoundRect(ink, hatch, Size(dw * 2 * unit, dh * 2 * unit), corner,
                    style = Stroke(width * .70f))
                if (accentSweep > .02f) {
                    val travel = maxOf(phase, touch)
                    val tip = at(glyphMix(5.7f, 10.1f, travel), glyphMix(eave, ridge + 1.5f, travel))
                    segment(tip, tip + Offset(2.1f * unit, -1.35f * unit), accent, .93f * accentSweep, width * .82f)
                }
            }
            MainTab.CHAT -> {
                val tail = glyphMix(17.8f, 21f, p.contour) + .9f * accentSweep
                val tip = glyphMix(6.4f, 4.8f, p.contour) - .8f * accentSweep
                val path = contour.apply {
                    reset()
                    moveTo(x(7.4f), y(4.6f))
                    lineTo(x(16.6f), y(4.6f))
                    quadraticTo(x(21f), y(4.6f), x(21f), y(9f))
                    lineTo(x(21f), y(12.8f))
                    quadraticTo(x(21f), y(17.3f), x(16.6f), y(17.3f))
                    lineTo(x(9f), y(17.3f))
                    lineTo(x(tip), y(tail))
                    lineTo(x(5.3f), y(16.7f))
                    quadraticTo(x(3f), y(15.5f), x(3f), y(12.5f))
                    lineTo(x(3f), y(9f))
                    quadraticTo(x(3f), y(4.6f), x(7.4f), y(4.6f))
                    close()
                }
                fill(path); stroke(path)
                repeat(3) { i ->
                    val trajectory = maxOf(phase, touch * .85f)
                    val start = .06f + i * .15f
                    val rise = if (enabled) glyphPulse(trajectory, start, start + .24f, start + .60f) else 0f
                    val step = glyphStage(p.detail, i * .16f, .65f + i * .16f)
                    val xx = 8f + i * 4f
                    val yy = 11.15f - 3.15f * rise
                    drawCircle(accent, unit * glyphMix(.67f, 1.15f, maxOf(step, rise)), at(xx, yy),
                        alpha = .50f + .50f * maxOf(step, rise))
                    if (rise > .15f) segment(at(xx, yy + 1.75f), at(xx, yy + 3.6f), accent, rise * .56f, width * .64f)
                }
            }
            MainTab.NOTIFICATION -> {
                val lip = glyphMix(17.2f, 18.1f, p.contour) + .8f * accentSweep
                val shoulder = glyphMix(7.6f, 5.9f, p.contour)
                val path = contour.apply {
                    reset()
                    moveTo(x(4.4f), y(lip))
                    quadraticTo(x(6.3f), y(lip - .8f), x(6.5f), y(14f))
                    lineTo(x(6.5f), y(11.4f))
                    cubicTo(x(6.5f), y(shoulder), x(9.1f), y(5.1f), x(12f), y(5.1f))
                    cubicTo(x(14.9f), y(5.1f), x(17.5f), y(shoulder), x(17.5f), y(11.4f))
                    lineTo(x(17.5f), y(14f))
                    quadraticTo(x(17.7f), y(lip - .8f), x(19.6f), y(lip))
                    close()
                }
                fill(path); stroke(path)
                segment(at(12f, 3.4f), at(12f, 4.7f))
                val swing = if (enabled) glyphPulse(phase, .10f, .37f, .79f) else 0f
                val v = glyphMix(20.0f, 21f, p.detail) + .63f * accentSweep
                segment(at(10.6f + 2 * swing, v), at(13.4f + 2 * swing, v), if (active) accent else ink, weight = width * .84f)
                if (accentSweep > .02f) {
                    for (side in listOf(-1f, 1f)) {
                        val dx = side * (6.2f + 2.0f * accentSweep)
                        segment(at(12f + dx, 7.2f), at(12f + dx + side * 1.7f, 5.25f),
                            accent, accentSweep * .9f, width * .72f)
                    }
                }
            }
            MainTab.PROFILE -> {
                val eyes = glyphMix(8.65f, 7.8f, p.contour) - 1.1f * accentSweep
                drawCircle(accent, unit * 3.6f, at(12f, eyes), alpha = .45f * p.pigment)
                drawCircle(ink, unit * 3.55f, at(12f, eyes), style = Stroke(width))
                val shoulder = glyphMix(5.6f, 4.5f, p.contour) - 1.2f * accentSweep
                val path = contour.apply {
                    reset()
                    moveTo(x(shoulder), y(20f))
                    cubicTo(x(shoulder), y(16f), x(8.4f), y(14.3f), x(12f), y(14.3f))
                    cubicTo(x(15.6f), y(14.3f), x(24f - shoulder), y(16f), x(24f - shoulder), y(20f))
                    close()
                }
                fill(path); stroke(path)
                if (accentSweep > .02f) {
                    val n = glyphMix(3.2f, 5.5f, maxOf(phase, touch))
                    segment(at(12f - n, 15.5f), at(12f - n - 2.1f, 17.4f),
                        accent, .87f * accentSweep, width * .74f)
                    segment(at(12f + n, 15.5f), at(12f + n + 2.1f, 17.4f),
                        accent, .87f * accentSweep, width * .74f)
                }
            }
            MainTab.CREATE -> {
                val arm = glyphMix(4.8f, 8.0f, touch)
                segment(at(12f - arm, 12f), at(12f + arm, 12f))
                segment(at(12f, 12f - arm), at(12f, 12f + arm))
                if (touch > .07f) {
                    for (side in listOf(-1f, 1f)) {
                        val shift = side * (4.4f + 1.2f * touch)
                        segment(at(12f + shift, 12f + shift), at(12f + 1.34f * shift, 12f + 1.34f * shift),
                            ink, touch * .78f, width * .72f)
                    }
                }
            }
        }
    }
}
