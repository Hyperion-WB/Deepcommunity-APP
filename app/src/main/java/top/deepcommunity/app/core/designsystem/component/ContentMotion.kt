package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.ContentWaveTiming
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

/** One clock for all visible rows; no extra animators or relayout per row. */
@Composable
internal fun rememberContentWave(active: Boolean, contentReady: Boolean, key: Any? = null): State<Float> {
    val end = ContentWaveTiming.duration.toFloat()
    val clock = remember { Animatable(if (active && contentReady) 0f else end) }
    LaunchedEffect(active, contentReady, key) {
        // Settling an outgoing page must not dim or displace it before the pager leaves.
        if (!active || !contentReady) clock.snapTo(end)
        else {
            clock.snapTo(0f)
            clock.animateTo(end,
                tween(ContentWaveTiming.duration, easing = LinearEasing))
        }
    }
    return clock.asState()
}

internal fun Modifier.contentWave(phase: State<Float>, rank: Int): Modifier = graphicsLayer {
    val amount = ContentWaveTiming.visibility(phase.value, rank)
    translationY = 10.dp.toPx() * (1f - amount)
    alpha = 0.82f + 0.18f * amount
}

/** The interaction source owns touch and accessibility; only the drawn
 * content lifts or compresses, never the hit region or adjacent rows. */
@Composable
internal fun Modifier.surfacePress(source: MutableInteractionSource, enabled: Boolean = true): Modifier {
    if (!enabled || LocalGlyphMotionEnabled.current) return this
    val pressed by source.collectIsPressedAsState()
    val down = pressed && enabled
    val contact = animateFloatAsState(if (down) 1f else 0f,
        animationSpec = DeepMotion.press(down), label = "surface-contact")
    return graphicsLayer {
        // Light compression in place. No hit-area, sibling or list remeasurement.
        val pressure = contact.value.coerceIn(-.08f, 1f)
        scaleX = 1f - .012f * pressure
        scaleY = 1f - .024f * pressure
        translationY = .65.dp.toPx() * pressure
    }
}

/** An inline waiting mark; no separate progress track or global strip. */
@Composable
internal fun QuietActivityDots(
    active: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    weight: Dp = 2.dp,
    animate: Boolean = true,
) {
    val expressive = LocalGlyphMotionEnabled.current
    val beat = if (active && animate) {
        rememberInfiniteTransition(label = "quiet activity").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(960, easing = LinearEasing)),
            label = "activity dots"
        )
    } else null
    val role = if (active) Modifier.progressSemantics() else Modifier
    Canvas(modifier.width(24.dp).height(16.dp).then(role)) {
        if (!active) return@Canvas
        val phase = beat?.value
        val base = minOf((.78f * weight.value.coerceIn(1.5f, 3f)).dp.toPx(), size.width / 11f)
        var previous: Offset? = null
        repeat(3) { i ->
            val pulse = if (phase == null) 0f else activityDotWave(phase, i)
            val point = Offset(size.width * (i + 1) / 4f,
                size.height * (.56f - (if (expressive) .22f else .10f) * pulse))
            if (expressive && pulse > .13f) previous?.let {
                drawLine(color, it, point, base * .94f, StrokeCap.Round, alpha = .23f * pulse)
            }
            drawCircle(color, base * (1f + (if (expressive) .37f else .20f) * pulse),
                point, alpha = .57f + .41f * pulse)
            previous = point
        }
    }
}

/** Three recognizable dots, with the ink rippling under a touch. */
@Composable
internal fun MoreDotsGlyph(label: String, modifier: Modifier = Modifier) {
    val signal = LocalGlyphSignal.current
    val color = androidx.compose.material3.LocalContentColor.current
    Canvas(modifier.semantics { contentDescription = label }) {
        val unit = size.minDimension / 20f
        repeat(3) { i ->
            val kick = glyphPulse(signal.value, i * .13f, .31f + i * .18f, .85f + i * .20f)
            drawCircle(color, unit * (1.58f + .50f * kick),
                Offset(center.x + (i - 1) * 5.05f * unit, center.y - (3.1f * unit * kick)),
                alpha = .76f + .24f * kick)
        }
    }
}
