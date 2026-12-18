package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.common.GestureThresholdLatch
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** Material owns nested scroll and release/settle. Only the face is custom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassPullRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val gesture = rememberPullToRefreshState()
    val feedback = LocalHapticFeedback.current
    LaunchedEffect(gesture, feedback, isRefreshing) {
        if (!isRefreshing) {
            val threshold = GestureThresholdLatch()
            var initialized = false
            snapshotFlow { gesture.distanceFraction }.collect { fraction ->
                val crossed = threshold.cross(fraction)
                if (initialized && crossed) feedback.givePulse(Pulse.Threshold)
                initialized = true
            }
        }
    }
    PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRefresh,
        modifier = modifier, state = gesture, indicator = {
            PullToRefreshDefaults.IndicatorBox(
                state = gesture, isRefreshing = isRefreshing, modifier = Modifier.align(Alignment.TopCenter),
                containerColor = Color.Transparent, elevation = 0.dp, shape = CircleShape,
            ) {
                GlassBox(Modifier.size(38.dp), shape = CircleShape) {
                    if (isRefreshing) {
                        QuietActivityDots(true, Modifier.align(Alignment.Center))
                    } else {
                        Icon(Icons.Filled.Refresh, null, tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.Center).size(20.dp).clearAndSetSemantics {}
                                .graphicsLayer { rotationZ = 155f * gesture.distanceFraction.coerceIn(0f, 1f) })
                    }
                }
            }
        }, content = content)
}
