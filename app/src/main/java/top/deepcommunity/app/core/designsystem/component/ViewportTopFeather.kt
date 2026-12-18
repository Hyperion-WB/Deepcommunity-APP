package top.deepcommunity.app.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Mask only the leading edge of the scrolling content, never the controls over
 * it. The mask reveals the actual themed page underneath, not a tinted strip.
 * Keep the offscreen buffer off when the list is flush with its first item.
 */
internal fun Modifier.viewportTopFeather(
    depth: Dp = 24.dp,
    scrolled: () -> Boolean,
): Modifier = graphicsLayer {
    compositingStrategy = if (scrolled()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}.drawWithCache {
    val edge = depth.toPx().coerceIn(0f, size.height * .25f)
    val mask = Brush.verticalGradient(
        0f to Color.Transparent,
        .30f to Color.Black.copy(alpha = .44f),
        .68f to Color.Black.copy(alpha = .89f),
        1f to Color.Black,
        endY = edge.coerceAtLeast(1f),
    )
    onDrawWithContent {
        drawContent()
        if (edge > 0f && scrolled()) {
            drawRect(mask, size = Size(size.width, edge), blendMode = BlendMode.DstIn)
        }
    }
}
