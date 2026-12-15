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
    hitInsetPx: (Float) -> Float = { 0f }
): Modifier = drawWithCache {
    val radius = (size.minDimension * .8f).coerceAtLeast(1f)
    val gloss = Brush.radialGradient(
        .0f to Color.White.copy(alpha = if (dark) .31f else .46f),
        .42f to Color.White.copy(alpha = if (dark) .13f else .21f),
        1f to Color.Transparent,
        center = Offset.Zero, radius = radius
    )
    onDrawBehind {
        val amount = pressure().coerceIn(0f, 1f)
        if (amount > .006f) {
            val contact = point()
            val x = if (contact == Offset.Unspecified) center.x
                else (contact.x - hitInsetPx(size.width)).coerceIn(0f, size.width)
            val y = if (contact == Offset.Unspecified) center.y
                else (contact.y - hitInsetPx(size.height)).coerceIn(0f, size.height)
            translate(x, y) { drawCircle(gloss, radius = radius, center = Offset.Zero, alpha = amount) }
        }
    }
}
