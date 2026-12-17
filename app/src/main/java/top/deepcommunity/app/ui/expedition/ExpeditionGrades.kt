package top.deepcommunity.app.ui.expedition

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal fun String?.expeditionGrade(): String? = takeIf { it in setOf("B", "A", "S", "SS", "SSS") }

@Composable
internal fun ExpeditionGradeBadge(
    grade: String, isText: Boolean, collector: Boolean, animateShine: Boolean = false,
    modifier: Modifier = Modifier
) {
    val rank = grade.expeditionGrade() ?: return
    if (isText) {
        Text("品级 $rank", modifier, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        return
    }
    val flash = remember { Animatable(-.8f) }
    LaunchedEffect(animateShine, rank) {
        if (animateShine && (collector || rank == "SSS")) {
            flash.snapTo(-.8f)
            flash.animateTo(1.8f, tween(950))
        }
    }
    Canvas(modifier.width((51 + (rank.length - 1) * 12).dp).heightIn(min = 37.dp)
        .semantics { contentDescription = "品级 $rank" }) {
        val w = size.width
        val h = size.height
        val ink = if (collector || rank.length >= 2) Color(0xFFF8D38A) else Color(0xFFEDD0A0)
        val gold = if (collector || rank == "SSS") Color(0xFFFFE1A0) else Color(0xFF987352)
        val dark = Color(0xFF23172C)
        rotate(-7f) {
            val diamond = Path().apply {
                moveTo(w * .5f, h * .03f); lineTo(w * .98f, h * .5f)
                lineTo(w * .5f, h * .97f); lineTo(w * .02f, h * .5f); close()
            }
            if (collector || rank.length >= 2) drawPath(diamond, gold.copy(alpha = .25f), style = Stroke(h * .14f))
            drawPath(diamond, Brush.verticalGradient(listOf(Color(0xFF503347), Color(0xFF17121D)), endY = h))
            drawPath(diamond, Brush.linearGradient(listOf(gold, Color(0xFF9A5C79), Color(0xFFF8D38A))), style = Stroke(h * .036f))
            val unit = minOf(h / 30f, w * .73f / (20f * rank.length))
            val x0 = (w - unit * 18f * rank.length) / 2
            val y0 = h / 2 - unit * 11f
            for ((index, char) in rank.withIndex()) {
                val x = x0 + index * unit * 18f
                fun px(v: Float, y: Float) = x + unit * (v + (22f - y) * .13f)
                fun py(v: Float) = y0 + unit * v
                val glyph = Path().apply {
                    fun p(a: Float, b: Float) = moveTo(px(a, b), py(b))
                    fun l(a: Float, b: Float) = lineTo(px(a, b), py(b))
                    fun c(a: Float, b: Float, d: Float, e: Float, f: Float, g: Float) =
                        cubicTo(px(a, b), py(b), px(d, e), py(e), px(f, g), py(g))
                    when (char) {
                        'S' -> {
                            p(17f, 4f); c(16f, -1f, 3f, 3f, 3f, 8f)
                            c(3f, 12f, 17f, 11f, 15f, 16f)
                            c(12f, 23f, 1f, 23f, 0f, 19f)
                        }
                        'A' -> {
                            p(1f, 21f); l(10f, 2f); l(17f, 21f)
                            p(5f, 14f); l(15f, 13f)
                        }
                        else -> {
                            p(3f, 22f); l(3f, 3f)
                            p(3f, 3f); c(19f, 0f, 18f, 10f, 6f, 11f)
                            c(21f, 10f, 17f, 21f, 3f, 22f)
                        }
                    }
                }
                val edge = Stroke(unit * 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val tip = Stroke(unit * 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(glyph, dark, style = edge)
                drawPath(glyph, Brush.linearGradient(listOf(Color(0xFFFFF3C9), ink, Color(0xFFE2A451)),
                    Offset(x, 0f), Offset(x + unit * 16f, h)), style = tip)
            }
            val t = if (animateShine) flash.value else -1f
            if (t in -.20f..1.20f) {
                val x = w * t
                drawPath(diamond, Brush.linearGradient(listOf(Color.Transparent, Color(0x77FFF5D7), Color.Transparent),
                    Offset(x - w * .13f, h * .81f), Offset(x + w * .13f, h * .19f)))
            }
        }
    }
}
