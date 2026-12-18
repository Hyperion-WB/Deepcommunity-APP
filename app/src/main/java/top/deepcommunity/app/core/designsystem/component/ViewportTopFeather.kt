package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.LocalThemeTransition

/**
 * Mask only the leading edge of the scrolling content, never the controls over
 * it. The mask reveals the actual themed page underneath, not a tinted strip.
 * Keep the offscreen buffer off when the list is flush with its first item.
 */
@Composable
internal fun Modifier.viewportTopFeather(
    depth: Dp = 56.dp,
    scrolled: () -> Boolean,
): Modifier {
    // Fade the mask in/out at the boundary too, so the first pixel of scroll
    // doesn't suddenly erase the whole top line. Steady scrolling is still
    // spatial: rows move under the fixed mask and do not each animate.
    val motion = LocalThemeTransition.current != null
    val maskStrength = animateFloatAsState(
        if (scrolled()) 1f else 0f,
        tween(if (motion) 175 else 0, easing = DeepMotion.glide),
        label = "scroll-edge-feather",
    )
    return graphicsLayer {
        compositingStrategy = if (maskStrength.value > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithCache {
        val edge = depth.toPx().coerceIn(0f, size.height * .34f)
        val mask = Brush.verticalGradient(
            0f to Color.Black,
            .21f to Color.Black.copy(alpha = .92f),
            .47f to Color.Black.copy(alpha = .59f),
            .77f to Color.Black.copy(alpha = .14f),
            1f to Color.Transparent,
            endY = edge.coerceAtLeast(1f),
        )
        onDrawWithContent {
            drawContent()
            val amount = maskStrength.value.coerceIn(0f, 1f)
            if (edge > 0f && amount > 0f) {
                drawRect(mask, size = Size(size.width, edge), alpha = amount, blendMode = BlendMode.DstOut)
            }
        }
    }
}

/** Motion follows the scroll, not a timer or a loading state. The viewport mask
 * lives outside ScrollState's translated content and inside the fixed header. */
@Composable
internal fun Modifier.featheredVerticalScroll(
    state: ScrollState,
    enabled: Boolean = true,
    flingBehavior: FlingBehavior? = null,
    reverseScrolling: Boolean = false,
): Modifier = viewportTopFeather {
    if (reverseScrolling) state.canScrollForward else state.canScrollBackward
}.verticalScroll(state, enabled, flingBehavior, reverseScrolling)

@Composable
internal fun FeatheredLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (!reverseLayout) Arrangement.Top else Arrangement.Bottom,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = modifier.viewportTopFeather {
            if (reverseLayout) state.canScrollForward else state.canScrollBackward
        },
        state = state,
        contentPadding = contentPadding,
        reverseLayout = reverseLayout,
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        flingBehavior = flingBehavior,
        userScrollEnabled = userScrollEnabled,
        content = content,
    )
}

@Composable
internal fun FeatheredLazyVerticalGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (!reverseLayout) Arrangement.Top else Arrangement.Bottom,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier.viewportTopFeather {
            if (reverseLayout) state.canScrollForward else state.canScrollBackward
        },
        state = state,
        contentPadding = contentPadding,
        reverseLayout = reverseLayout,
        verticalArrangement = verticalArrangement,
        horizontalArrangement = horizontalArrangement,
        flingBehavior = flingBehavior,
        userScrollEnabled = userScrollEnabled,
        content = content,
    )
}
