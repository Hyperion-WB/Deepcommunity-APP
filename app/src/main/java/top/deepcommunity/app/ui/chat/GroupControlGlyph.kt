package top.deepcommunity.app.ui.chat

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
import top.deepcommunity.app.core.designsystem.component.LocalGlyphSignal
import top.deepcommunity.app.core.designsystem.component.glyphPulse
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

internal enum class GroupControl { Calendar, Dice, Games, Reference }

@Composable
internal fun GroupControlGlyph(
    control: GroupControl, tint: Color, modifier: Modifier, pressure: State<Float> = LocalGlyphSignal.current,
) {
    val allowMotion = LocalGlyphMotionEnabled.current
    val controller = remember { Path() }
    Canvas(modifier) {
        val t = if (allowMotion) pressure.value else 0f
        val bloom = glyphPulse(t, .04f, .46f, 1.46f)
        val u = size.minDimension / 24f
        if (u <= 0f) return@Canvas
        fun at(x: Float, y: Float) = center + Offset((x - 12f) * u, (y - 12f) * u)
        val stroke = Stroke(1.7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun segment(x: Float, y: Float, endX: Float, endY: Float) =
            drawLine(tint, at(x, y), at(endX, endY), stroke.width, cap = StrokeCap.Round)
        when (control) {
            GroupControl.Calendar -> {
                drawRoundRect(tint, at(4.3f, 5.8f), Size(15.4f * u, 14.6f * u),
                    CornerRadius(3.2f * u), style = stroke)
                segment(4.5f, 10.1f, 19.5f, 10.1f)
                segment(8f, 3.7f - bloom, 8f, 7.4f)
                segment(16f, 3.7f - bloom, 16f, 7.4f)
                repeat(3) { i ->
                    val wave = glyphPulse(t, .15f + i * .09f, .49f + i * .08f, 1.30f + i * .07f)
                    drawCircle(tint, (1.05f + .53f * wave) * u, at(7.9f + 4.1f * i, 15.1f - wave))
                }
            }
            GroupControl.Reference -> {
                drawRoundRect(tint, at(3f, 4f), Size(18f * u, 16f * u),
                    CornerRadius(3.4f * u), style = stroke)
                drawCircle(tint, (1.5f + .4f * bloom) * u, at(8f, 9f))
                segment(4f, 17f, 9f, 12.5f)
                segment(9f, 12.5f, 12f, 15f)
                segment(12f, 15f, 16f, 10f - bloom)
                segment(16f, 10f - bloom, 20f, 15f)
            }
            GroupControl.Dice -> {
                drawRoundRect(tint, at(4.1f, 4.1f), Size(15.8f * u, 15.8f * u),
                    CornerRadius((3.1f + 1.4f * bloom) * u), style = stroke)
                repeat(5) { i ->
                    val x = when (i) { 0, 3 -> 8f; 2 -> 12f; else -> 16f }
                    val y = when (i) { 0, 1 -> 8f; 2 -> 12f; else -> 16f }
                    val wave = glyphPulse(t, .10f + i * .07f, .48f + i * .06f, 1.24f + i * .07f)
                    drawCircle(tint, (1.27f + .6f * wave) * u,
                        at(x + (x - 12f) * .22f * wave, y + (y - 12f) * .22f * wave))
                }
            }
            GroupControl.Games -> {
                controller.reset()
                controller.apply {
                    val start = at(8.3f, 7f - bloom)
                    moveTo(start.x, start.y)
                    fun c(a: Offset,b: Offset,d: Offset) = cubicTo(a.x,a.y,b.x,b.y,d.x,d.y)
                    val top = at(15.7f, 7f - bloom); lineTo(top.x, top.y)
                    c(at(19.5f, 7f - bloom), at(20.8f + bloom, 10f), at(21.1f + bloom, 14.7f))
                    c(at(21.6f, 18f), at(19.6f, 19.1f), at(17.4f, 17.2f))
                    c(at(15.3f, 15.3f), at(8.7f, 15.3f), at(6.6f, 17.2f))
                    c(at(4.4f, 19.1f), at(2.4f, 18f), at(2.9f - bloom, 14.7f))
                    c(at(3.2f - bloom, 10f), at(4.5f, 7f - bloom), start)
                    close()
                }
                drawPath(controller, tint, style = stroke)
                segment(6.8f - bloom, 11.9f, 10.6f + bloom, 11.9f)
                segment(8.7f, 10f - bloom, 8.7f, 13.8f + bloom)
                drawCircle(tint, (1.13f + .46f * bloom) * u, at(14.7f, 12.7f + bloom))
                drawCircle(tint, (1.13f + .60f * bloom) * u, at(17.5f, 10.9f - bloom))
            }
        }
    }
}
