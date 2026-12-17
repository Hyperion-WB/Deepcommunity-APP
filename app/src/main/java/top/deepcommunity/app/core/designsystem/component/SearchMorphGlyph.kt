package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

/** The magnifier's two semicircular strokes straighten into one diagonal while
 * its handle peels away into the other. The click target and glass stay fixed. */
@Composable
internal fun SearchMorphGlyph(open: Boolean, tint: Color, gesture: State<Float>, modifier: Modifier) {
    val enabled = LocalGlyphMotionEnabled.current
    val progress = if (enabled) animateFloatAsState(if (open) 1f else 0f,
        tween(if (open) 345 else 300, easing = glyphEasing), label = "search-to-close") else null
    val contour = remember { Path() }
    Canvas(modifier) {
        val unit = size.minDimension / 24
        if (unit <= 0f) return@Canvas
        val t = progress?.value ?: if (open) 1f else 0f
        val bloom = if (enabled) dockGlyphEnergy(t, gesture.value, true) else 0f
        val p = glyphStage(t, 0f, .91f)
        val handle = glyphStage(t, .04f, 1f)
        val pen = Stroke(unit * 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun x(a: Float) = center.x + (a - 12f) * unit
        fun y(a: Float) = center.y + (a - 12f) * unit
        fun curve(cx: Float, cy: Float, dx: Float, dy: Float, bx: Float, by: Float,
                  xc: Float, yc: Float, xd: Float, yd: Float, xb: Float, yb: Float) =
            contour.cubicTo(x(glyphMix(cx, xc, p)), y(glyphMix(cy, yc, p)),
                x(glyphMix(dx, xd, p)), y(glyphMix(dy, yd, p)), x(glyphMix(bx, xb, p)), y(glyphMix(by, yb, p)))
        fun part(upper: Boolean) {
            contour.reset()
            contour.moveTo(x(glyphMix(6.18f, 5.85f - .25f * bloom, p)), y(glyphMix(6.18f, 5.85f - .25f * bloom, p)))
            if (upper) curve(8.63f, 3.73f - bloom, 12.61f + bloom, 3.73f - bloom, 15.06f + bloom, 6.18f,
                8.5f, 8.5f, 10.1f, 10.1f, 12f, 12f)
            else curve(3.73f - bloom, 8.63f, 3.73f - bloom, 12.61f, 6.18f, 15.06f + bloom,
                8.5f, 8.5f, 10.1f, 10.1f, 12f, 12f)
            if (upper) curve(17.51f + bloom, 8.63f, 17.51f + bloom, 12.61f, 15.06f, 15.06f,
                14.6f, 14.6f, 16.1f, 16.1f, 18.15f + .25f * bloom, 18.15f + .25f * bloom)
            else curve(8.63f, 17.51f + bloom, 12.61f, 17.51f + bloom, 15.06f, 15.06f,
                14.6f, 14.6f, 16.1f, 16.1f, 18.15f + .25f * bloom, 18.15f + .25f * bloom)
            drawPath(contour, tint, if (upper) 1f else 1f - glyphStage(p, .70f, 1f), style = pen)
        }
        // The first part stays visible throughout the transition.
        part(false); part(true)
        drawLine(tint,
            Offset(x(glyphMix(15.06f, 18.15f + .25f * bloom, handle)),
                y(glyphMix(15.06f, 5.85f - .25f * bloom, handle))),
            Offset(x(glyphMix(20.0f, 5.85f - .25f * bloom, handle)),
                y(glyphMix(20.0f, 18.15f + .25f * bloom, handle))), pen.width, StrokeCap.Round)
    }
}
