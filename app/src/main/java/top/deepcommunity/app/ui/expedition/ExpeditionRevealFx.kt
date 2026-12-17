package top.deepcommunity.app.ui.expedition

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val champagne = Color(0xFFFFD48D)
private val pearl = Color(0xFFFFF1BE)
private val prism = listOf(Color(0xFF88F8DD), Color(0xFFA8A1FF), Color(0xFFFF9EDB), champagne)
private val crest = listOf(Offset(0f, -1f), Offset(1.3f, 0f), Offset(0f, 1f), Offset(-1.3f, 0f))

/** A single, bounded launch pulse. No blur layers, loops or layout animation. */
@Composable
internal fun ExpeditionRevealCrest(progress: () -> Float, premium: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val t = progress().coerceIn(0f, 1f)
        val d = minOf(size.width, size.height)
        val radius = d * (.24f + .06f * t)
        val warm = if (premium) champagne else Color(0xFFA0E4D1)
        val trace = if (t <= 0f) .52f else (1f - t) * .8f + .33f
        drawCircle(
            Brush.radialGradient(listOf(warm.copy(alpha = .20f * trace), Color.Transparent), center, d * .52f),
            d * .52f
        )
        for (i in crest.indices) {
            val a = center + crest[i] * radius
            val b = center + crest[(i + 1) % crest.size] * radius
            val portion = (t * 5f - i).coerceIn(0f, 1f)
            drawLine(warm.copy(alpha = .25f), a, b, 1.dp.toPx())
            if (portion > 0f) drawLine(warm.copy(alpha = trace), a, a + (b - a) * portion, 1.8.dp.toPx())
        }
        val ringAlpha = (1f - t) * t * 2f
        if (ringAlpha > 0f) {
            drawCircle(warm.copy(alpha = ringAlpha), d * (.16f + t * .32f), center, style = Stroke(1.dp.toPx()))
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, warm.copy(alpha = ringAlpha), Color.Transparent)),
                Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx()
            )
        }
        val spark = 4.dp.toPx()
        drawLine(pearl, center - Offset(spark, 0f), center + Offset(spark, 0f), 1.dp.toPx())
        drawLine(pearl, center - Offset(0f, spark), center + Offset(0f, spark), 1.dp.toPx())
    }
}

/** Temporary face sweep and collector starburst; the persistent foil belongs to the card. */
@Composable
internal fun ExpeditionRevealFlare(progress: () -> Float, premium: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val t = progress().coerceIn(0f, 1f)
        if (t <= 0f || t >= 1f) return@Canvas
        val easeOut = t * (2f - t)
        val light = if (premium) pearl else Color(0xFFC3F2DC)
        val alpha = (1f - t) * (t * 9f).coerceAtMost(1f)
        val bandWidth = size.width * if (premium) .36f else .22f
        val x = -bandWidth + (size.width + bandWidth * 2f) * easeOut
        val slope = size.width * .19f
        val band = Path().apply {
            moveTo(x - bandWidth + slope, 0f); lineTo(x + bandWidth + slope, 0f)
            lineTo(x + bandWidth - slope, size.height); lineTo(x - bandWidth - slope, size.height)
            close()
        }
        clipRect {
            drawPath(band, Brush.linearGradient(
                listOf(Color.Transparent, light.copy(alpha = alpha * if (premium) .47f else .26f), Color.Transparent),
                start = Offset(x - bandWidth, center.y), end = Offset(x + bandWidth, center.y)
            ))
            if (premium) {
                val mid = Offset(center.x, size.height * .38f)
                val radius = minOf(size.width, size.height) * (.12f + easeOut * .48f)
                drawRect(Brush.radialGradient(listOf(champagne.copy(alpha = .22f * alpha), Color.Transparent),
                    mid, radius.coerceAtLeast(1f)), size = Size(size.width, size.height))
                drawCircle(champagne.copy(alpha = alpha * .60f), radius, mid, style = Stroke(1.25.dp.toPx()))
                repeat(12) { i ->
                    val theta = 2 * PI * i / 12 + .18
                    val unit = Offset(cos(theta).toFloat(), sin(theta).toFloat())
                    val tip = mid + unit * (radius * (1f + (i % 3) * .14f))
                    val length = ((2 + i % 4).dp * (1.6f - t)).toPx()
                    val hue = prism[i % prism.size].copy(alpha = alpha)
                    drawLine(hue, tip - unit * length, tip + unit * (length * .55f), 1.4.dp.toPx())
                    drawCircle(pearl.copy(alpha = alpha), radius = 1.dp.toPx(), center = tip)
                }
            }
        }
    }
}

private val foilPoints = listOf(
    Offset(.13f, .28f), Offset(.28f, .71f), Offset(.49f, .12f),
    Offset(.63f, .77f), Offset(.78f, .48f), Offset(.88f, .83f)
)

/** A quiet pearl film over the illustration; motion is reserved for an actual reveal. */
@Composable
internal fun ExpeditionCollectorVeil(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Brush.linearGradient(listOf(
            Color(0x35FFE09E), Color.Transparent, Color(0x2AA99BFF), Color.Transparent, Color(0x2678F4EF)
        ), Offset.Zero, Offset(size.width, size.height)))
        foilPoints.forEachIndexed { i, p ->
            val o = Offset(p.x * size.width, p.y * size.height)
            val bright = i % 3 == 0
            val span = if (bright) 3.5.dp.toPx() else 1.3.dp.toPx()
            drawCircle(prism[i % prism.size].copy(alpha = if (bright) .26f else .20f), span * 1.48f, o)
            if (bright) {
                drawLine(pearl.copy(alpha = .83f), o - Offset(span, 0f), o + Offset(span, 0f), .8.dp.toPx())
                drawLine(pearl.copy(alpha = .83f), o - Offset(0f, span), o + Offset(0f, span), .8.dp.toPx())
            } else drawCircle(pearl.copy(alpha = .80f), .65.dp.toPx(), o)
        }
    }
}
