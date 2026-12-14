package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Toolbar only: a feathered glass backing with no per-button backdrop sampler. */
@Composable
internal fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    prominent: Boolean = false,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val pressure by animateFloatAsState(
        if (pressed) 1f else 0f, DeepMotion.press(pressed), label = "toolbar-glass-lift"
    )
    val palette = MaterialTheme.colorScheme
    val accent = DeepTheme.accentBrush
    val dark = palette.surface.luminance() < .5f
    val feedback = LocalHapticFeedback.current
    Box(modifier.size(48.dp).clickable(
        interactionSource = interaction,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = { feedback.givePulse(Pulse.Click); onClick() }
    ), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(if (prominent) 52.dp else 35.dp).graphicsLayer {
                val p = pressure.coerceIn(0f, 1.15f)
                scaleX = 1f + .115f * p
                scaleY = 1f + .17f * p
                translationY = -2.5.dp.toPx() * p
                shape = CircleShape
                clip = false
                shadowElevation = (1.dp.toPx() + 5.dp.toPx() * p)
                alpha = if (enabled) 1f else .52f
            }.drawWithCache {
                val body = if (dark) Color(0x82545458) else Color(0x67DDDEE3)
                val glint = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = if (dark) .35f else .94f), Color.Transparent),
                    center = Offset(size.width * .22f, size.height * .02f),
                    radius = (size.width * .77f).coerceAtLeast(1f)
                )
                onDrawBehind {
                    if (prominent) drawCircle(accent, alpha = .96f) else drawCircle(body)
                    drawCircle(glint, alpha = (if (prominent) .28f else .52f) + .26f * pressure.coerceIn(0f, 1f))
                    if (focused) {
                        val line = 1.5.dp.toPx()
                        drawCircle(palette.primary, radius = (size.minDimension - line) / 2f, style = Stroke(line))
                    }
                }
            },
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides if (prominent) palette.onPrimary else palette.onSurface) { content() }
        }
    }
}
