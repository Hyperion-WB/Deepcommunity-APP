package top.deepcommunity.app.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class GlassDepth(
    val litEdge: Float, val innerBounce: Float, val contact: Float
)

/** Reflections have their own strength independent of the fill opacity. */
internal fun glassDepth(dark: Boolean, refracted: Boolean): GlassDepth = when {
    dark && refracted -> GlassDepth(.63f, .27f, .96f)
    dark -> GlassDepth(.55f, .24f, .87f)
    refracted -> GlassDepth(.94f, .32f, 1f)
    else -> GlassDepth(.84f, .27f, .92f)
}

/** Keep the lens center clear and put thickness back on the shoulders. This
 * is a small draw-only layer, also used when background sampling isn't available. */
internal fun Modifier.glassDepthEdges(
    dark: Boolean,
    refracted: Boolean,
    corner: Dp?,
    tension: () -> Float,
    contactX: () -> Float? = { null },
    strength: Float = 1f
): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    if (w < 4f || h < 4f) return@drawWithCache onDrawWithContent { drawContent() }
    val material = glassDepth(dark, refracted)
    val r = minOf(w, h) * .5f
    val radius = minOf(r, corner?.toPx() ?: r)
    val edge = Brush.linearGradient(
        0f to Color.White.copy(alpha = material.litEdge),
        .28f to Color.White.copy(alpha = material.litEdge * .33f),
        .48f to Color.Transparent,
        .72f to (if (dark) Color.White else Color(0xFF8C97A0)).copy(alpha = material.innerBounce),
        .93f to Color.White.copy(alpha = material.litEdge * .66f),
        start = Offset(w * .10f, 0f), end = Offset(w * .88f, h)
    )
    // The reverse lobe models the shadowed shoulder. A thin dark/cool
    // seam is visible on a white page where a white rim alone disappears.
    val seamInk = if (dark) Color(0xFFC1DBEA) else Color(0xFF536D88)
    val opposing = Brush.linearGradient(
        0f to Color.Transparent,
        .26f to Color.Transparent,
        .62f to seamInk.copy(alpha = if (dark) .10f else .21f),
        .84f to seamInk.copy(alpha = if (dark) .27f else .37f),
        1f to Color.Transparent,
        start = Offset(0f, 0f), end = Offset(w, h)
    )
    val inner = Brush.verticalGradient(
        0f to Color.White.copy(alpha = material.innerBounce),
        .24f to Color.Transparent,
        .76f to Color.Transparent,
        1f to Color.Black.copy(alpha = if (dark) .34f else .23f),
        endY = h
    )
    val spotRadius = minOf(w * .26f, h * 1.12f).coerceAtLeast(1f)
    val contact = Brush.radialGradient(
        listOf(Color.White.copy(alpha = if (dark) .31f else .46f), Color.Transparent),
        center = Offset.Zero, radius = spotRadius
    )
    val lip = minOf(1.05.dp.toPx(), r * .25f)
    val seam = minOf(1.65.dp.toPx(), r * .25f)
    val seamStyle = Stroke(.65.dp.toPx())
    val lipStyle = Stroke(lip)
    var lastContact: Float? = null
    onDrawWithContent {
        drawContent()
        drawRoundRect(opposing, topLeft = Offset(lip, lip), size = Size(w - 2 * lip, h - 2 * lip),
            cornerRadius = CornerRadius((radius - lip).coerceAtLeast(0f)), style = lipStyle,
            alpha = strength.coerceIn(0f, 1f))
        drawRoundRect(inner, topLeft = Offset(seam, seam), size = Size(w - 2 * seam, h - 2 * seam),
            cornerRadius = CornerRadius((radius - seam).coerceAtLeast(0f)), style = seamStyle,
            alpha = strength.coerceIn(0f, 1f))
        drawRoundRect(edge, topLeft = Offset(lip, lip), size = Size(w - 2 * lip, h - 2 * lip),
            cornerRadius = CornerRadius((radius - lip).coerceAtLeast(0f)), style = lipStyle,
            alpha = strength.coerceIn(0f, 1f))
        // Keep the final point for the release tail, even after gesture state clears.
        val x = contactX()?.coerceIn(0f, 1f)?.also { lastContact = it } ?: lastContact
        val press = glassContactStrength(tension()) * material.contact
        if (x != null && press > .006f) {
            translate(w * x, h * .32f) { drawCircle(contact, spotRadius, Offset.Zero, alpha = press) }
        }
    }
}
