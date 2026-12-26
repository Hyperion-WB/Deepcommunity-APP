package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

/**
 * Wide, operation-heavy panes should not crossfade two complete lazy trees.
 * Measure the new pane once and settle it in, keeping the chrome and scroll
 * owner stable. The gentle tint is a draw-time veil, not a page-sized
 * translucent graphics layer. Rapid selection abandons the previous arrival.
 */
@Composable
internal fun <T> TabletStageMotion(
    target: T,
    modifier: Modifier = Modifier,
    backwards: Boolean = false,
    content: @Composable (T) -> Unit,
) {
    val motion = rememberThemeMotionAllowed()
    val votes = LocalFrameVotes.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (rtl xor backwards) -1f else 1f
    val veil = MaterialTheme.colorScheme.background
    val sheen = remember(veil, direction) {
        val colors = listOf(veil.copy(alpha = .20f), veil.copy(alpha = .08f), Color.Transparent)
        Brush.horizontalGradient(if (direction > 0f) colors else colors.reversed())
    }
    Box(modifier.clipToBounds()) {
        key(target) {
            val arrival = remember { Animatable(if (motion) 0f else 1f) }
            LaunchedEffect(motion) {
                if (motion) votes.duringMotion {
                    // Do not spend the transition clock on first composition,
                    // asset setup or measurement for a newly selected pane.
                    withFrameNanos { }
                    withFrameNanos { }
                    arrival.animateTo(1f, tween(285, easing = DeepMotion.sceneReveal))
                } else arrival.snapTo(1f)
            }
            Box(Modifier.fillMaxSize().graphicsLayer {
                val p = if (motion) arrival.value.coerceIn(0f, 1f) else 1f
                translationX = direction * 16.dp.toPx() * (1f - p)
                translationY = 3.dp.toPx() * (1f - p)
            }.drawWithContent {
                drawContent()
                if (motion && arrival.value < 1f) drawRect(sheen, alpha = 1f - arrival.value)
            }) { content(target) }
        }
    }
}
