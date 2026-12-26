package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.designsystem.theme.DeepMotion

/** Seed the new scene before its first draw; never flash a settled page then reset it. */
@Composable
internal fun rememberSceneArrival(key: Any?, enabled: Boolean, duration: Int): State<Float> {
    var previous by remember { mutableStateOf(key) }
    val progress = remember(key) { Animatable(if (enabled && previous != key) 0f else 1f) }
    val frames = LocalFrameVotes.current
    LaunchedEffect(key, enabled, duration, progress) {
        previous = key
        if (!enabled) progress.snapTo(1f)
        else if (progress.value < 1f) frames.duringMotion {
            progress.animateTo(1f, tween(duration, easing = DeepMotion.glide))
        }
    }
    return progress.asState()
}

/** One measured scene, compositor travel and a themed veil, not full-list alpha.
 * Animation reads remain in drawing/layer phases; idle has no extra layer. */
@Composable
internal fun Modifier.sceneArrival(progress: State<Float>, enabled: Boolean, surface: Color,
    horizontalDp: Float, verticalDp: Float, veil: Float): Modifier {
    val active by remember(progress) { derivedStateOf { progress.value < .999f } }
    if (!enabled || !active) return this
    return graphicsLayer {
        val p = sceneRemaining(progress.value)
        translationX = horizontalDp.dp.toPx() * p
        translationY = verticalDp.dp.toPx() * p
    }.drawWithContent {
        drawContent()
        val p = sceneRemaining(progress.value) * veil
        if (p > .001f) drawRect(surface.copy(alpha = p))
    }
}

internal fun sceneRemaining(progress: Float): Float = if (progress.isFinite()) 1f - progress.coerceIn(0f, 1f) else 0f
