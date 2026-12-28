package top.deepcommunity.app.ui.auth

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlyphOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.DockBackdrop
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.dockGlass
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.glassDepthEdges
import top.deepcommunity.app.core.designsystem.component.glassFaceLighting
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** An optical sibling below the Material button: layout, hit testing, keyboard
 * navigation, accessibility, and labels are never part of its sampling layer. */
@Composable
internal fun LoginGlassAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    sampled: Boolean = false,
    primary: Boolean = false,
    focal: Boolean = false,
    busy: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val dark = DeepTheme.extended.dark
    val shape = DeepCorners.Control
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressure = animateFloatAsState(if (pressed) 1f else 0f, DeepMotion.press(pressed), label = "signin-contact")
    val feedback = LocalHapticFeedback.current
    // Keep the center dark/light enough for foreground text even where the
    // real edge bends. The higher chroma belongs only to a small shoulder.
    val base = lerp(palette.surface, palette.primary, if (primary) {
        if (dark) .15f else .10f
    } else if (enabled) .035f else .02f)
    val sheen = remember(base, dark, primary) {
        Brush.verticalGradient(
            0f to lerp(base, Color.White, if (dark) .065f else .48f),
            .21f to base,
            .71f to base,
            1f to lerp(base, if (dark) Color.White else Color.Black, if (primary) .075f else .04f)
        )
    }

    Box(modifier) {
        Box(
            Modifier.matchParentSize().clip(shape).background(sheen)
                .glassFaceLighting(GlassPlane.Search, dark, tension = { pressure.value }, opticalGain = if (primary) .86f else .61f)
                .glassDepthEdges(dark, refracted = sampled, corner = DeepCorners.ControlRadius, tension = { pressure.value })
        ) {
            if (primary || focal) {
                LoginOpticShoulder(
                    Modifier.align(Alignment.CenterEnd).size(LoginLensWidthDp.dp, LoginLensHeightDp.dp),
                    enabled = enabled,
                    sampled = sampled,
                    base = base,
                    primary = primary,
                    dark = dark
                )
            }
        }
        OutlinedButton(
            onClick = {
                if (primary) ThemeManager.hapticIfEnabled(feedback)
                onClick()
            },
            enabled = enabled && !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = if (primary) 52.dp else 48.dp)
                .semantics {
                    if (busy) {
                        contentDescription = "登录"
                        stateDescription = "处理中"
                    }
                },
            shape = shape,
            border = null,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent, disabledContainerColor = Color.Transparent,
                contentColor = palette.onSurface, disabledContentColor = palette.onSurfaceVariant
            ),
            interactionSource = interaction,
            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
            content = content
        )
    }
}

@Composable
internal fun LoginSubmitButton(busy: Boolean, sampled: Boolean, onClick: () -> Unit) {
    LoginGlassAction(onClick, modifier = Modifier.fillMaxWidth(), sampled = sampled, primary = true, busy = busy) {
        Crossfade(busy, animationSpec = tween(150), label = "signin-submit") { working ->
            if (working) GlassWaitingMark(color = MaterialTheme.colorScheme.onSurface)
            else Text("登录", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LoginOpticShoulder(
    modifier: Modifier,
    enabled: Boolean,
    sampled: Boolean,
    base: Color,
    primary: Boolean,
    dark: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val palette = DeepTheme.extended
    val scene = if (sampled) {
        val layer = rememberGraphicsLayer()
        val owner = androidx.compose.ui.platform.LocalView.current
        remember(layer, owner) { DockBackdrop(layer, owner) }
    } else null
    val leading = palette.accentStart
    val trailing = if (palette.canvasAmbient != Color.Unspecified) palette.canvasAmbient else palette.accentEnd
    val paint = remember(leading, trailing, colors.surface, base, primary, dark, enabled) {
        Modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w < 2f || h < 2f) return@drawWithCache onDrawBehind { }
            val intensity = if (!enabled) .08f else if (primary) .31f else .23f
            val tint = lerp(base, leading, intensity)
            val ambient = lerp(base, trailing, if (dark) .18f else .13f)
            val pool = Brush.radialGradient(
                0f to tint.copy(alpha = .93f), .47f to ambient.copy(alpha = .76f), 1f to Color.Transparent,
                center = Offset(w * .78f, h * .39f), radius = w * .56f
            )
            val facet = Brush.linearGradient(
                0f to Color.Transparent, .54f to Color.White.copy(alpha = if (dark) .28f else .78f),
                .83f to tint.copy(alpha = if (dark) .40f else .46f), 1f to Color.Transparent,
                start = Offset(w * .19f, h * .8f), end = Offset(w, 0f)
            )
            val arc = Path().apply {
                moveTo(w * .14f, h * .92f)
                cubicTo(w * .53f, h * 1.02f, w * .64f, -h * .04f, w * .96f, h * .17f)
            }
            val lip = Path().apply {
                moveTo(w * .34f, h * .95f)
                cubicTo(w * .66f, h * .94f, w * .72f, h * .22f, w * .98f, h * .24f)
            }
            val inner = Stroke(1.1.dp.toPx())
            val outer = Stroke(3.dp.toPx())
            onDrawBehind {
                drawRect(pool)
                drawPath(arc, facet, style = outer)
                drawPath(lip, facet, style = inner)
            }
        }
    }
    // Retain the same decorative reference under both renderers. Only this
    // fixed <=184×38 dp art can enter the effect; no text/keyboard capture.
    Box(modifier.clip(DeepCorners.Control)) {
        Box(Modifier.matchParentSize().dockSource(scene).then(paint))
        if (scene != null) {
            val reveal = animateFloatAsState(
                if (scene.sourceSize != IntSize.Zero) LoginLensBlend else 0f,
                animationSpec = tween(145, easing = DeepMotion.glide), label = "signin-optical-reveal"
            )
            Box(Modifier.matchParentSize().graphicsLayer { alpha = reveal.value }
                .dockGlass(scene, bottomInset = 0.dp, dark = dark, corner = DeepCorners.ControlRadius))
        }
        // Keep contrast even against the highest/lowest conceivable sample.
        // The opposing lip and specular cast stay outside this inner veil.
        Box(Modifier.matchParentSize().background(base.copy(alpha = loginReadabilityVeil(dark))))
    }
}
