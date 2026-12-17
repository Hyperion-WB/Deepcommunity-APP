package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

internal enum class FarmGlyph {
    Seed, Water, Harvest, Barn, Market, Fish, Orchard, Neighbors, Workshop, Orders,
    Care, Settings, Web, Refresh, Expand, Shield, Clock, Tools, Share, Basket, Prize
}

@Composable
internal fun FarmActionLabel(
    kind: FarmGlyph,
    label: String,
    selected: Boolean? = null,
    showIcon: Boolean = true,
) {
    if (!showIcon) {
        Text(label)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        FarmActionIcon(kind, Modifier.size(16.dp), selected)
        Text(label)
    }
}

/** Draw inside the icon's own bounds. Presses or selection move paths, not the enclosing control.
 * A legible silhouette remains on release and nothing animates merely because the list scrolls. */
@Composable
internal fun FarmActionIcon(
    kind: FarmGlyph,
    modifier: Modifier = Modifier.size(20.dp),
    selected: Boolean? = null,
    tint: Color = LocalContentColor.current,
    gesture: State<Float> = LocalGlyphSignal.current,
    description: String? = null,
) {
    val motion = LocalGlyphMotionEnabled.current
    val progress = if (motion && selected != null) animateFloatAsState(
        if (selected) 1f else 0f,
        tween(if (selected) GlyphSelectionMs else GlyphReturnMs, easing = glyphEasing),
        label = "farm-glyph-selection",
    ) else null
    val contour = remember { Path() }
    val tip = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(if (description == null) modifier else modifier.semantics { contentDescription = description }) {
        val unit = size.minDimension / 24f
        if (unit <= 0f) return@Canvas
        val frame = FarmGlyphFrame.at(if (motion) gesture.value else 0f, progress?.value ?: 0f, motion)
        val p = frame.shape
        val d = frame.detail
        val pen = Stroke(unit * 1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun x(v: Float) = center.x + (v - 12f) * unit
        fun y(v: Float) = center.y + (v - 12f) * unit
        fun pt(a: Float, b: Float) = Offset(x(a), y(b))
        fun move(a: Float, b: Float) = contour.moveTo(x(a), y(b))
        fun line(a: Float, b: Float) = contour.lineTo(x(a), y(b))
        fun q(a: Float, b: Float, c: Float, e: Float) = contour.quadraticTo(x(a), y(b), x(c), y(e))
        fun edge(ax: Float, ay: Float, bx: Float, by: Float, alpha: Float = 1f) =
            drawLine(tint, pt(ax, ay), pt(bx, by), pen.width, StrokeCap.Round, alpha = alpha)
        fun dot(a: Float, b: Float, r: Float, alpha: Float = 1f) = drawCircle(tint, r * unit, pt(a, b), alpha)
        fun ring(a: Float, b: Float, r: Float) = drawCircle(tint, r * unit, pt(a, b), style = pen)
        fun ink(fill: Float = 0f) {
            if (fill > 0f) drawPath(contour, tint, fill)
            if (frame.ink < .999f) {
                drawPath(contour, tint, .50f, style = pen)
                measure.setPath(contour, false)
                tip.reset()
                if (measure.getSegment(0f, measure.length * frame.ink, tip, true)) drawPath(tip, tint, style = pen)
            } else drawPath(contour, tint, style = pen)
            contour.reset()
        }
        fun box(left: Float, top: Float, right: Float, bottom: Float, r: Float = 1.7f) {
            move(left + r, top); line(right - r, top); q(right, top, right, top + r)
            line(right, bottom - r); q(right, bottom, right - r, bottom)
            line(left + r, bottom); q(left, bottom, left, bottom - r)
            line(left, top + r); q(left, top, left + r, top); contour.close()
        }
        fun spark(a: Float, b: Float) {
            if (d <= 0f) return
            edge(a - 1.1f * d, b, a + 1.1f * d, b, d)
            edge(a, b - 1.1f * d, a, b + 1.1f * d, d)
        }
        contour.reset()
        when (kind) {
            FarmGlyph.Seed -> {
                edge(12f, 20f, 12f, 11f - 3f * p)
                move(12f, 14f); q(3.8f, 14f, 4f - p, 7f - p); q(10.5f, 6.4f - p, 12f, 14f)
                ink(.17f * p)
                move(12f, 11f); q(13f, 4.3f - p, 20f + p, 4.4f - p); q(20f, 10.5f, 12f, 11f)
                ink(.17f * p)
                edge(8.6f, 20f, 15.4f, 20f)
            }
            FarmGlyph.Water -> {
                move(12f, 3.2f - 1.15f * p); q(17.7f + p, 10f, 17.6f + p, 14.6f)
                q(17.5f + p, 20.7f, 12f, 20.7f); q(6.5f - p, 20.7f, 6.4f - p, 14.6f)
                q(6.3f - p, 10f, 12f, 3.2f - 1.15f * p); contour.close(); ink(.2f * p)
                move(9f, 15.1f); q(9.1f, 17.9f, 11.6f + p, 18f); ink()
                if (d > 0f) dot(19.6f + .9f * d, 6f + 2f * d, .65f * d, d)
            }
            FarmGlyph.Harvest, FarmGlyph.Basket, FarmGlyph.Barn -> {
                if (kind == FarmGlyph.Barn) {
                    move(3f, 10f); line(12f, 3.2f - 1.2f * p); line(21f, 10f); line(21f, 20.6f)
                    line(3f, 20.6f); contour.close(); ink(.13f * p)
                    box(8.4f, 12f - p, 15.6f, 20.5f, .7f); ink()
                    edge(8.6f, 12f - p, 15.4f, 19.6f)
                    edge(15.4f, 12f - p, 8.6f, 19.6f)
                } else {
                    move(3.7f, 10f); line(20.3f, 10f); line(18.15f, 20f); line(5.85f, 20f); contour.close(); ink(.14f * p)
                    move(7.2f, 10f); q(12f, 0.6f + 1.4f * p, 16.8f, 10f); ink()
                    edge(8.9f, 13.65f, 9.6f, 17.3f); edge(15.1f, 13.65f, 14.4f, 17.3f)
                    if (kind == FarmGlyph.Harvest) spark(18.7f, 5.1f)
                }
            }
            FarmGlyph.Market -> {
                move(4f, 4f); line(4f, 20f); line(20.5f, 20f); ink()
                val y1 = 15.4f - .7f * p; val y2 = 10.4f + 1.15f * p; val y3 = 12.15f - 1.3f * p; val y4 = 5.8f - p
                move(6.85f, y1); line(11f, y2); line(14f, y3); line(19.5f, y4); ink()
                dot(19.5f, y4, .84f + .38f * d)
            }
            FarmGlyph.Fish -> {
                val tail = 2.9f + 1.1f * p; val belly = 5.8f + 1.25f * p
                move(7.3f, 12f); q(12.3f, 12f - belly, 16.1f, 7.4f - p)
                q(20.1f, 7.3f, 21.4f, 12f); q(20.1f, 16.7f, 16.1f, 16.6f + p)
                q(12.3f, 12f + belly, 7.3f, 12f)
                line(3.15f, 12f + tail); line(3.15f, 12f - tail); contour.close(); ink(.15f * p)
                dot(18.0f + .36f * d, 11.25f, .75f)
            }
            FarmGlyph.Orchard -> {
                edge(12f, 16f, 12f, 21f)
                edge(8.5f, 21f, 15.5f, 21f)
                move(7.5f, 16f); q(2.4f - p, 15.6f, 4.8f - p, 10f)
                q(4.3f - p, 7.7f, 8.5f, 6.6f); q(9.2f, 2.4f - p, 12.3f, 3.2f - p)
                q(15.6f, 3.2f - p, 16.6f, 7f); q(20.9f + p, 8.1f, 19.2f + p, 11.2f)
                q(22.5f, 15.5f, 16.5f, 16f); contour.close(); ink(.14f * p)
                dot(9.0f, 11f + d, .72f); dot(15.2f, 10.3f + d, .72f)
            }
            FarmGlyph.Neighbors, FarmGlyph.Care -> {
                if (kind == FarmGlyph.Care) {
                    move(12f, 19.8f); q(2.65f - p, 14.3f, 3.4f - p, 8.1f)
                    q(5.2f, 2.8f, 12f, 8f - p); q(18.8f, 2.8f, 20.6f + p, 8.1f)
                    q(21.35f + p, 14.3f, 12f, 19.8f); contour.close(); ink(.2f * p)
                    move(7.9f, 12.35f); line(10.5f, 15f); line(16.35f + p, 9.45f - p); ink()
                } else {
                    val spread = .75f * p
                    ring(8.5f - spread, 7.7f - p, 2.7f); ring(16.3f + spread, 8.7f - p, 2.25f)
                    move(3.55f, 19.8f); line(3.55f, 17f); q(4f, 13f - p, 8.5f, 13f - p)
                    q(13f, 13f - p, 13.45f, 17f); line(13.45f, 19.8f); ink()
                    move(15.3f, 14f); q(20.55f + p, 13.5f, 20.7f + p, 17.85f); line(20.7f + p, 19.8f); ink()
                }
            }
            FarmGlyph.Workshop, FarmGlyph.Tools, FarmGlyph.Settings -> {
                if (kind == FarmGlyph.Settings) {
                    val tilt = p * .32f
                    fun spoke(a: Float, r: Float): Offset {
                        val angle = a + tilt
                        return pt(12f + kotlin.math.cos(angle) * r, 12f + kotlin.math.sin(angle) * r)
                    }
                    for (i in 0..47) {
                        val a = i * (2f * Math.PI.toFloat() / 48f)
                        val pt = spoke(a, if (i % 6 in 2..3) 9.1f else 7.1f)
                        if (i == 0) contour.moveTo(pt.x, pt.y) else contour.lineTo(pt.x, pt.y)
                    }
                    contour.close(); ink(.12f * p); ring(12f, 12f, 2.7f + .42f * p)
                } else {
                    move(4.3f, 20f); q(2.6f, 18.3f, 4.4f, 16.6f); line(11.6f, 9.4f)
                    q(9.85f, 4.0f, 15.45f, 3.8f - p); line(14.2f, 7.15f - p); line(17.05f, 9.6f - p)
                    line(20.3f, 7.7f - p); q(21f, 13.35f, 15.4f, 12.85f); line(7f, 20.25f)
                    q(5.7f, 21.3f, 4.3f, 20f); contour.close(); ink(.16f * p)
                    if (kind == FarmGlyph.Workshop) spark(20f, 16.5f)
                }
            }
            FarmGlyph.Orders -> {
                box(5.05f, 3.7f, 18.95f, 20.7f); ink(.10f * p)
                edge(8.3f, 8f, 15.5f + p, 8f)
                edge(8.3f, 11.6f, 14.2f + p, 11.6f)
                move(8.55f, 15.6f); line(10.25f, 17.25f); line(14.2f + d, 13.7f - p); ink()
            }
            FarmGlyph.Web, FarmGlyph.Share -> {
                if (kind == FarmGlyph.Web) {
                    move(10.3f, 5.05f); line(5.2f, 5.05f); line(5.2f, 19.85f); line(19.95f, 19.85f); line(19.95f, 14.7f); ink()
                    val v = 4.25f - p
                    edge(11f, 13f, 24f - v, v)
                    move(14.65f - p, v); line(24f - v, v); line(24f - v, 9.3f + p); ink()
                } else {
                    val gap = 1.3f * p
                    edge(7f - gap, 12f, 17.1f + gap, 6f - gap)
                    edge(7f - gap, 12f, 17.1f + gap, 18f + gap)
                    dot(6.1f - gap, 12f, 1.85f); dot(17.7f + gap, 5.65f - gap, 1.85f)
                    dot(17.7f + gap, 18.35f + gap, 1.85f)
                }
            }
            FarmGlyph.Refresh -> {
                val arc = 306f + 23f * p; val start = -58f + 23f * p
                drawArc(tint, start, arc, false, pt(4.8f, 4.8f), Size(unit * 14.4f, unit * 14.4f), style = pen)
                val angle = (start + arc) * Math.PI.toFloat() / 180f
                val a = 12f + 7.2f * kotlin.math.cos(angle)
                val b = 12f + 7.2f * kotlin.math.sin(angle)
                move(a - 3.35f, b + 1.1f); line(a, b); line(a + 1.25f, b + 3.25f); ink()
            }
            FarmGlyph.Expand -> {
                val direction = if (motion) progress?.value ?: 0f else if (selected == true) 1f else 0f
                val y1 = glyphMix(9.5f, 14.4f, direction)
                val y2 = glyphMix(15.4f, 8.6f, direction)
                move(5.9f - .5f * p, y1); q(9.6f, (y1 + y2) * .5f, 12f, y2)
                q(14.4f, (y1 + y2) * .5f, 18.1f + .5f * p, y1); ink()
            }
            FarmGlyph.Shield -> {
                move(12f, 3.3f - p); line(19.35f + p, 6.4f); line(19.35f + p, 11.6f)
                q(19.2f + p, 17.0f, 12f, 21f); q(4.8f - p, 17.0f, 4.65f - p, 11.6f)
                line(4.65f - p, 6.4f); contour.close(); ink(.15f * p)
                move(8.5f, 11.75f); line(10.75f, 14f); line(15.55f + p, 9.55f - p); ink()
            }
            FarmGlyph.Clock -> {
                ring(12f, 12f, 7.8f + .85f * p)
                move(12f, 7.55f); line(12f, 12f); line(15f + 1.2f * p, 13.5f - 1.8f * p); ink()
                dot(12f, 12f, .68f + .32f * d)
            }
            FarmGlyph.Prize -> {
                move(6.8f, 4.35f); line(17.2f, 4.35f); line(17.2f, 9.45f)
                q(17.2f, 15.0f + p, 12f, 15.1f + p); q(6.8f, 15.0f + p, 6.8f, 9.45f); contour.close(); ink(.13f * p)
                move(6.6f, 6.6f); line(3.9f - p, 6.6f); q(3.9f - p, 11.6f, 7.1f, 11.85f); ink()
                move(17.4f, 6.6f); line(20.1f + p, 6.6f); q(20.1f + p, 11.6f, 16.9f, 11.85f); ink()
                edge(12f, 15f + p, 12f, 20f); edge(8.35f, 20f, 15.65f, 20f)
            }
        }
    }
}
