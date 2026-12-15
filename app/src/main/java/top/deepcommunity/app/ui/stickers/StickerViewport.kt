package top.deepcommunity.app.ui.stickers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

internal data class StickerViewportBounds(val toolHeight: Int, val gridTop: Int, val gridHeight: Int)

internal fun stickerViewportBounds(height: Int, measuredTools: Int, gutter: Int): StickerViewportBounds {
    val tools = measuredTools.coerceIn(0, height)
    val gridTop = if (tools == 0) 0 else tools + gutter.coerceIn(0, height - tools)
    return StickerViewportBounds(tools, gridTop, height - gridTop)
}

/** A pager page is a bounded viewport. Measure its real toolbar first
 * (including large-font wrapping), then give the lazy grid only what's left.
 * The grid can never paint or accept taps in the pack/management area. */
@Composable
internal fun StickerGridViewport(
    toolbar: @Composable () -> Unit,
    grid: @Composable () -> Unit
) {
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            Box(Modifier.fillMaxWidth()) { toolbar() }
            Box(Modifier.clipToBounds()) { grid() }
        }
    ) { measurables, constraints ->
        // This layout is under a fixed-height StickerPicker / weighted pager.
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val tools = measurables[0].measure(Constraints.fixedWidth(width).copy(maxHeight = height))
        val bounds = stickerViewportBounds(height, tools.height, 5.dp.roundToPx())
        val viewport = measurables[1].measure(Constraints.fixed(width, bounds.gridHeight))
        layout(width, height) {
            tools.placeRelative(0, 0)
            viewport.placeRelative(0, bounds.gridTop)
        }
    }
}

/** Keep the labels and separate resize target in one row as type gets larger. */
internal fun compactStickerTabs(widthDp: Float, fontScale: Float): Boolean =
    widthDp < 238f * fontScale.coerceAtLeast(1f)
