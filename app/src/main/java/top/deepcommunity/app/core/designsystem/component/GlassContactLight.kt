package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate

@Composable
internal fun rememberGlassContact(source: MutableInteractionSource): State<Offset> {
    val point = remember(source) { mutableStateOf(Offset.Unspecified) }
    LaunchedEffect(source) {
        source.interactions.collect { if (it is PressInteraction.Press) point.value = it.pressPosition }
    }
    return point
}

/** One soft reflection, rendered only during an actual press/release. It does
 * not handle gestures, request a background sample, or move the hit area. */
internal fun Modifier.glassContactLight(
    dark: Boolean,
    point: () -> Offset,
    pressure: () -> Float,
    hitInsetPx: (Float, Float) -> Offset = { _, _ -> Offset.Zero }
): Modifier = drawWithCache {
    val radius = (size.minDimension * .78f).coerceAtLeast(1f)
    val gloss = Brush.radialGradient(
        .0f to Color.White.copy(alpha = if (dark) .34f else .39f),
        .13f to Color.White.copy(alpha = if (dark) .25f else .28f),
        .40f to Color.White.copy(alpha = if (dark) .10f else .13f),
        .75f to Color.White.copy(alpha = if (dark) .018f else .023f),
        1f to Color.Transparent,
        center = Offset.Zero, radius = radius
    )
    onDrawBehind {
        val amount = glassContactStrength(pressure())
        if (amount > .004f) {
            val contact = point()
            val inset = hitInsetPx(size.width, size.height)
            val x = if (contact.isSpecified) glassContactAxis(contact.x, inset.x, size.width) else center.x
            val y = if (contact.isSpecified) glassContactAxis(contact.y, inset.y, size.height) else center.y
            translate(x, y) { drawCircle(gloss, radius = radius, center = Offset.Zero, alpha = amount) }
        }
    }
}
