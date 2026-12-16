package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse

/** A 48dp-high hit target around a small two-position lens. Keep the native
 * switch role, checked state and disabled semantics; only paint the track. */
@Composable
internal fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val scrub = remember { GlassScrub() }
    val feedback = LocalHapticFeedback.current
    val selected = if (checked) 1 else 0
    val position = rememberGlassPosition(scrub, selected, followPress = false)
    val lift by animateFloatAsState(
        if (scrub.held) 1f else 0f, tween(if (scrub.held) 110 else 205), label = "switch-lift"
    )
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    val off = themedGlassBody(GlassPlane.Tool, dark)
    val on = MaterialTheme.colorScheme.primary
    val source = remember { MutableInteractionSource() }
    val trace = actionTraceModifier(source, enabled, if (checked) MaterialTheme.colorScheme.onPrimary else on)
    val toggle: (Boolean) -> Unit = { next ->
        // The haptics preference itself must take effect before the pulse.
        onCheckedChange(next)
        feedback.givePulse(if (next) Pulse.ToggleOn else Pulse.ToggleOff)
    }
    val gesture = if (enabled) Modifier.glassGesture(
        selected, 2, scrub, onSelect = { toggle(it == 1) }
    ) else Modifier
    Box(modifier.size(width = 54.dp, height = 48.dp)
        .then(gesture)
        .toggleable(
            value = checked,
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = toggle
        )
        .then(trace)
        .drawWithCache {
            val h = minOf(size.height, 32.dp.toPx())
            val rail = Size(size.width, h)
            val top = (size.height - h) * 0.5f
            val origin = Offset(0f, top)
            val curve = CornerRadius(h * 0.5f)
            val alpha = if (enabled) 1f else 0.46f
            val line = Stroke(0.8.dp.toPx())
            val gloss = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.38f), Color.Transparent, Color.Black.copy(alpha = 0.1f)),
                startY = top, endY = top + h
            )
            val glass = Brush.verticalGradient(
                .0f to Color.White,
                .19f to Color(0xF4FFFFFF),
                .66f to Color(0xD4E4E5E8),
                .91f to Color(0xF0F5F5F6),
                1f to Color.White,
                startY = top, endY = top + h
            )
            onDrawBehind {
                val progress = position().coerceIn(0f, 1f)
                val physical = if (layoutDirection == LayoutDirection.Rtl) 1f - progress else progress
                val centre = Offset(h / 2f + (size.width - h) * physical, size.height / 2f - 2.dp.toPx() * lift)
                val r = h * (0.405f + 0.18f * lift)
                drawRoundRect(lerp(off, on, progress), origin, rail, curve, alpha = alpha)
                drawRoundRect(gloss, origin, rail, curve, alpha = alpha)
                drawCircle(Color.Black.copy(alpha = 0.14f * alpha), r, centre + Offset(0f, (1f + lift * 2f).dp.toPx()))
                if (lift > 0f) drawCircle(Color.Black, r + 1.dp.toPx(), centre + Offset(0f, 4.dp.toPx()),
                    alpha = 0.06f * lift * alpha)
                drawCircle(glass, r, centre, alpha = alpha)
                val arcTop = centre - Offset(r - line.width / 2f, r - line.width / 2f)
                val arcSize = Size(r * 2f - line.width, r * 2f - line.width)
                drawArc(Color.White, 205f, 123f, useCenter = false, topLeft = arcTop, size = arcSize,
                    alpha = .86f * alpha, style = line)
                drawArc(Color.Black, 32f, 99f, useCenter = false, topLeft = arcTop, size = arcSize,
                    alpha = .22f * alpha, style = line)
            }
        }
    )
}
