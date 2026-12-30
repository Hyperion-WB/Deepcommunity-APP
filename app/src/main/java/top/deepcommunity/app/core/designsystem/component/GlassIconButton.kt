package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.clickWithFeedback
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Toolbar only: a feathered glass backing with no per-button backdrop sampler. */
@Composable
internal fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    prominent: Boolean = false,
    floating: Boolean = false,
    traceIcon: Boolean = true,
    clickPulse: Boolean = true,
    liveGlass: Boolean = false,
    selected: Boolean = false,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val contact = rememberGlassContact(interaction)
    val glyphPress = rememberMicroIconPress(interaction, enabled)
    val focused by interaction.collectIsFocusedAsState()
    val motionAllowed = controlMotionAllowed()
    val pressure = rememberControlPressure(interaction, enabled, motionAllowed)
    val palette = MaterialTheme.colorScheme
    val accent = DeepTheme.accentBrush
    val dark = palette.surface.luminance() < .5f
    val owner = LocalView.current
    // Only fixed navigation / floating actions opt into a bounded scene sample.
    // Repeated list tools stay on the inexpensive stateful optical face.
    val scene = if (liveGlass || floating) LocalChromeScene.current?.takeIf { it.owner === owner } else null
    val sampled = scene != null && scene.sourceSize != IntSize.Zero
    val feedback = LocalHapticFeedback.current
    val hitSize = remember { mutableStateOf(IntSize.Zero) }
    Box(modifier.size(48.dp).onSizeChanged { hitSize.value = it }.clickable(
        interactionSource = interaction,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = { if (clickPulse) feedback.clickWithFeedback(onClick) else onClick() }
    ), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(if (prominent) 48.dp else 38.dp)
                .controlFaceFeedback(pressure, ControlFaceStyle.Tool, motionAllowed).graphicsLayer {
                clip = false
                alpha = if (enabled) 1f else .51f
            }.drawWithCache {
                val r = size.minDimension * .5f
                val below = Offset(size.width * .5f, size.height * .5f + r * .12f)
                val shade = Brush.radialGradient(
                    .70f to Color.Black.copy(alpha = if (dark) .27f else .17f),
                    1f to Color.Transparent,
                    center = below, radius = (r * 1.23f).coerceAtLeast(1f)
                )
                onDrawBehind { drawCircle(shade, radius = r * 1.23f, center = below,
                    alpha = .72f + .28f * pressure.value.coerceIn(0f, 1f)) }
            }.glassAccentSpill(dark, { maxOf(if (prominent) .79f else .37f, pressure.value) }, enabled)
                .clip(CircleShape)
                .then(if (prominent) Modifier.background(accent, alpha = if (floating) (if (dark) .88f else .85f) else glassOpticProfile(GlassPlane.Action, dark).bodyOpacity)
                    else Modifier.background(themedGlassBody(GlassPlane.Tool, dark)))
                .glassPigmentedFace(
                    if (prominent) GlassPigment.Prominent else GlassPigment.Rest,
                    dark, enabled = enabled,
                )
                .glassFaceLighting(if (prominent) GlassPlane.Action else GlassPlane.Tool,
                    dark, tension = { pressure.value })
                .glassContactLight(dark, { contact.value }, { pressure.value },
                    hitInsetPx = { w, h ->
                        val hit = hitSize.value
                        if (hit == IntSize.Zero) Offset.Zero
                        else Offset((hit.width - w) / 2f, (hit.height - h) / 2f)
                    })
                .glassDepthEdges(dark, refracted = sampled, corner = null,
                    tension = { pressure.value }, strength = if (prominent) .58f else .86f)
                .drawWithCache {
                    val line = 1.5.dp.toPx()
                    onDrawWithContent {
                        drawContent()
                        if (focused) drawCircle(palette.primary,
                            radius = (size.minDimension - line) * .5f, style = Stroke(line))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (sampled) {
                val film = glassToolFilmOpacity(dark, prominent)
                Box(Modifier.matchParentSize().dockGlass(scene, 0.dp, dark, null)
                    .then(if (prominent) Modifier.background(accent, alpha = film)
                        else Modifier.background(themedGlassBody(GlassPlane.Tool, dark).copy(alpha = film)))
                    .glassFaceLighting(if (prominent) GlassPlane.Action else GlassPlane.Tool, dark,
                        tension = { pressure.value }, opticalGain = if (prominent) .74f else .56f))
            }
            // Tint the existing lens. No smaller disc behind the active glyph.
            if (selected) Box(Modifier.matchParentSize().background(
                palette.primary.copy(alpha = if (dark) .18f else .12f)))
            CompositionLocalProvider(
                LocalContentColor provides (if (prominent) palette.onPrimary else palette.onSurface),
                LocalGlyphSignal provides glyphPress
            ) {
                if (traceIcon) MicroIconSlot(glyphPress, content) else content()
            }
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
    GlassIconButton(onClick = onClick, modifier = modifier, enabled = enabled, traceIcon = false, liveGlass = true) {
        val ink = LocalContentColor.current
        val signal = LocalGlyphSignal.current
        Canvas(Modifier.size(20.dp).semantics { contentDescription = label }) {
            val d = if (rtl) -1f else 1f
            val p = glyphTouchBloom(signal.value)
            val tip = Offset(center.x - d * size.width * glyphMix(.16f, .35f, p), center.y)
            val x = center.x + d * size.width * glyphMix(.15f, .01f, p)
            val dy = size.height * glyphMix(.31f, .23f, p)
            val line = 2.15.dp.toPx()
            drawLine(ink, Offset(x, center.y - dy), tip, line, StrokeCap.Round)
            drawLine(ink, tip, Offset(x, center.y + dy), line, StrokeCap.Round)
            val shaftEnd = Offset(center.x + d * size.width * glyphMix(.25f, .36f, p), center.y)
            val drawn = glyphMix(1f, .58f, glyphPulse(signal.value, .02f, .28f, .91f))
            drawLine(ink, tip, shaftEnd, line, StrokeCap.Round, alpha = .5f)
            drawLine(ink, tip, Offset(glyphMix(tip.x, shaftEnd.x, drawn), center.y), line, StrokeCap.Round)
        }
    }
}
