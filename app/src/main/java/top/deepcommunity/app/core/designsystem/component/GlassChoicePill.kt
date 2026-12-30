package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Same optical face in idle and active states; selection adds light, not a solid background. */
@Composable
internal fun GlassChoicePill(
    selected: Boolean?,
    emphasized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    commandStrip: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val point = rememberGlassContact(source)
    val glyph = rememberMicroIconPress(source)
    val haptics = LocalHapticFeedback.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.50f
    val motion = controlMotionAllowed()
    val selection = animateFloatAsState(
        if (emphasized) 1f else 0f,
        tween(if (motion) 205 else 0, easing = DeepMotion.glide), label = "filter-light",
    )
    val contact = rememberControlPressure(source, motionAllowed = motion)
    val activate = {
        haptics.givePulse(if (selected == false) Pulse.Selection else Pulse.Click)
        onClick()
    }
    val input = if (selected == null) Modifier.clickable(
        interactionSource = source, indication = null, role = Role.Button, onClick = activate,
    ) else Modifier.selectable(
        selected = selected, interactionSource = source, indication = null, role = Role.Tab, onClick = activate,
    )
    val verticalInset = if (commandStrip) 0.dp else if (compact) 7.dp else 2.dp
    val insetPx = with(LocalDensity.current) { verticalInset.toPx() }
    val selectedEdge = MaterialTheme.colorScheme.primary
    val accentGlow = DeepTheme.extended.interactionGlow
    val accentBrush = DeepTheme.accentBrush
    Box(modifier.then(input).padding(vertical = verticalInset), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .then(if (commandStrip) Modifier.widthIn(min = 46.dp) else Modifier)
                .heightIn(min = if (compact) 34.dp else 44.dp)
                .controlFaceFeedback(contact, ControlFaceStyle.Pill, motion)
                .glassAccentSpill(dark, { maxOf(.32f + selection.value * .53f, contact.value) })
                .clip(DeepCorners.Pill)
                .background(themedGlassBody(GlassPlane.Tool, dark).copy(alpha = if (dark) .77f else .72f))
                .then(if (accentGlow != null) Modifier.glassPigmentedFace(
                    GlassPigment.Selected, dark, { .44f + .56f * selection.value })
                    else Modifier.drawWithCache {
                        onDrawBehind {
                            val level = selection.value
                            if (level > 0f) drawRoundRect(accentBrush,
                                cornerRadius = CornerRadius(size.minDimension / 2f),
                                alpha = level * if (dark) .37f else .24f)
                        }
                    })
                .drawWithCache {
                    val stroke = 1.dp.toPx()
                    val inset = stroke / 2f
                    val radius = (size.minDimension / 2f - inset).coerceAtLeast(0f)
                    onDrawWithContent {
                        drawContent()
                        val level = selection.value
                        if (level > 0f && size.width > stroke && size.height > stroke)
                            drawRoundRect(selectedEdge.copy(alpha = level * if (dark) .51f else .43f),
                                topLeft = Offset(inset, inset), size = Size(size.width - stroke, size.height - stroke),
                                cornerRadius = CornerRadius(radius), style = Stroke(stroke))
                    }
                }
                .glassFaceLighting(GlassPlane.Tool, dark, tension = { maxOf(selection.value * .43f, contact.value) })
                .glassDepthEdges(dark, false, null, tension = { contact.value }, strength = .53f)
                .glassContactLight(dark, { point.value }, { contact.value }, hitInsetPx = { _, _ -> Offset(0f, insetPx) })
                .padding(horizontal = if (commandStrip) 10.dp else if (compact) 8.dp else 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        ) { val row = this; MicroIconSlot(glyph) { content(row) } }
    }
}
