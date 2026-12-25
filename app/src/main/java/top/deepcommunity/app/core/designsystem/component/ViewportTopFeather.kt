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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.structuralEqualityPolicy
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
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
 * Reveal the themed page at the edge, without tinting the list or its controls.
 * The optional trailing edge shares the same buffer and leaves the latest
 * messages completely opaque when there is nothing below them.
 */
@Composable
internal fun Modifier.viewportTopFeather(
    depth: Dp = 56.dp,
    scrolled: () -> Boolean,
): Modifier = viewportEdgeFeather(depth, scrolled)

@Composable
internal fun Modifier.viewportEdgeFeather(
    topDepth: Dp,
    showTop: () -> Boolean,
    bottomDepth: Dp = 0.dp,
    showBottom: () -> Boolean = { false },
): Modifier {
    val motion = LocalThemeTransition.current != null
    // A caller may inspect the list layout/offset every frame. Only the derived
    // Boolean crosses into composition, not the moving scroll pixels.
    val latestTop = rememberUpdatedState(showTop)
    val latestBottom = rememberUpdatedState(showBottom)
    val topVisible = remember {
        derivedStateOf(structuralEqualityPolicy()) { latestTop.value() }
    }
    val bottomVisible = remember(bottomDepth) {
        derivedStateOf(structuralEqualityPolicy()) { bottomDepth > 0.dp && latestBottom.value() }
    }
    val topWanted = topVisible.value
    val bottomWanted = bottomVisible.value
    val topSpec = remember(motion, topWanted) {
        tween<Float>(edgeFeatherMillis(motion, topWanted), easing = DeepMotion.glide)
    }
    val bottomSpec = remember(motion, bottomWanted) {
        tween<Float>(edgeFeatherMillis(motion, bottomWanted), easing = DeepMotion.glide)
    }
    val top = animateFloatAsState(if (topWanted) 1f else 0f, topSpec, label = "top-edge-feather")
    val bottom = animateFloatAsState(if (bottomWanted) 1f else 0f, bottomSpec, label = "bottom-edge-feather")
    // Do not allocate/free a viewport layer every time a fling bounces across
    // the edge. Retain it just through the release tail, then let Auto recover.
    // The direct target/alpha guards also cover the first frame of a new fade.
    val active = topWanted || bottomWanted
    val retained = remember { mutableStateOf(active) }
    LaunchedEffect(active, motion) {
        if (active) retained.value = true
        else {
            if (motion) delay(edgeFeatherReleaseMillis(motion))
            retained.value = false
        }
    }
    val composite = remember(topVisible, bottomVisible, retained, top, bottom) {
        derivedStateOf(structuralEqualityPolicy()) {
            topVisible.value || bottomVisible.value || retained.value || top.value > 0f || bottom.value > 0f
        }
    }
    return graphicsLayer {
        compositingStrategy = if (composite.value) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithCache {
        val topPx = topDepth.toPx().coerceIn(0f, size.height * .34f)
        val bottomPx = bottomDepth.toPx().coerceIn(0f, size.height * .26f)
        val bottomStart = size.height - bottomPx
        val topMask = Brush.verticalGradient(
            0f to Color.Black,
            .21f to Color.Black.copy(alpha = .92f),
            .47f to Color.Black.copy(alpha = .59f),
            .77f to Color.Black.copy(alpha = .14f),
            1f to Color.Transparent,
            endY = topPx.coerceAtLeast(1f),
        )
        val bottomMask = if (bottomPx > 0f) Brush.verticalGradient(
            0f to Color.Transparent,
            .30f to Color.Black.copy(alpha = .12f),
            .56f to Color.Black.copy(alpha = .52f),
            .81f to Color.Black.copy(alpha = .86f),
            1f to Color.Black,
            startY = bottomStart,
            endY = size.height,
        ) else null
        onDrawWithContent {
            drawContent()
            val topAmount = top.value.coerceIn(0f, 1f)
            val bottomAmount = bottom.value.coerceIn(0f, 1f)
            if (topPx > 0f && topAmount > .001f) {
                drawRect(topMask, size = Size(size.width, topPx), alpha = topAmount, blendMode = BlendMode.DstOut)
            }
            if (bottomMask != null && bottomAmount > .001f) {
                drawRect(
                    bottomMask, topLeft = Offset(0f, bottomStart), size = Size(size.width, bottomPx),
                    alpha = bottomAmount, blendMode = BlendMode.DstOut,
                )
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
