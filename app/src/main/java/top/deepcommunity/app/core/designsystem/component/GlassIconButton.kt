package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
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
            Modifier.size(if (prominent) 52.dp else 38.dp).graphicsLayer {
                val p = pressure.coerceIn(-.08f, 1.1f)
                val zoom = 1f + .125f * p
                // Uniform scaling keeps the silhouette circular during both
                // compression and rebound. Do not use a tessellated platform shadow.
                scaleX = zoom
                scaleY = zoom
                translationY = -2.3.dp.toPx() * p
                clip = false
                alpha = if (enabled) 1f else .51f
            }.drawWithCache {
                val r = size.minDimension / 2f
                val discCenter = Offset(size.width / 2f, size.height / 2f)
                val body = if (dark) Color(0x94484A4E) else Color(0x76E2E4E8)
                val shade = Brush.radialGradient(
                    .72f to Color.Black.copy(alpha = if (dark) .24f else .15f),
                    1f to Color.Transparent,
                    center = discCenter + Offset(0f, r * .13f), radius = (r * 1.15f).coerceAtLeast(1f)
                )
                val glint = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = if (dark) .64f else .96f), Color.Transparent),
                    center = discCenter - Offset(r * .46f, r * .72f),
                    radius = (r * 1.3f).coerceAtLeast(1f)
                )
                val refraction = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = if (dark) .21f else .42f), Color.Transparent),
                    center = discCenter + Offset(r * .45f, r * .91f),
                    radius = (r * .94f).coerceAtLeast(1f)
                )
                onDrawBehind {
                    val p = pressure.coerceIn(0f, 1f)
                    drawCircle(shade, radius = r * 1.18f, center = discCenter + Offset(0f, r * .13f),
                        alpha = .72f + .28f * p)
                    if (prominent) drawCircle(accent, radius = r, alpha = .96f) else drawCircle(body, radius = r)
                    drawCircle(glint, radius = r, alpha = (if (prominent) .33f else .65f) + .25f * p)
                    drawCircle(refraction, radius = r, alpha = .59f + .20f * p)
                    // Only keyboard / accessibility focus adds a ring.
                    if (focused) {
                        val line = 1.5.dp.toPx()
                        drawCircle(palette.primary, radius = r - line / 2f, style = Stroke(line))
                    }
                }
            },
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides if (prominent) palette.onPrimary else palette.onSurface) { content() }
        }
    }
}

/** Shared navigation control. Its glyph mirrors for RTL without changing the
 * 48dp touch area or the screen's existing back/discard behavior. */
@Composable
internal fun GlassBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String = "返回"
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    GlassIconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        val ink = LocalContentColor.current
        Canvas(Modifier.size(20.dp).semantics { contentDescription = label }) {
            val d = if (rtl) -1f else 1f
            val tip = Offset(center.x - d * size.width * .18f, center.y)
            val x = center.x + d * size.width * .15f
            val dy = size.height * .31f
            val line = 2.15.dp.toPx()
            drawLine(ink, Offset(x, center.y - dy), tip, line, StrokeCap.Round)
            drawLine(ink, tip, Offset(x, center.y + dy), line, StrokeCap.Round)
        }
    }
}
