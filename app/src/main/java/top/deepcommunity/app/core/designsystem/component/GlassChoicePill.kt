package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import top.deepcommunity.app.core.designsystem.theme.LocalThemeTransition

/** Same optical face in idle and active states; selection adds light, not a solid background. */
@Composable
internal fun GlassChoicePill(
    selected: Boolean?,
    emphasized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val point = rememberGlassContact(source)
    val glyph = rememberMicroIconPress(source)
    val pressed by source.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.50f
    val motion = LocalThemeTransition.current != null
    val selection by animateFloatAsState(
        if (emphasized) 1f else 0f,
        tween(if (motion) 205 else 0, easing = DeepMotion.glide), label = "filter-light",
    )
    val contact by animateFloatAsState(
        if (pressed) 1f else 0f,
        tween(if (motion) 125 else 0, easing = DeepMotion.glide), label = "filter-contact",
    )
    val activate = {
        haptics.givePulse(if (selected == false) Pulse.Selection else Pulse.Click)
        onClick()
    }
    val input = if (selected == null) Modifier.clickable(
        interactionSource = source, indication = null, role = Role.Button, onClick = activate,
    ) else Modifier.selectable(
        selected = selected, interactionSource = source, indication = null, role = Role.Tab, onClick = activate,
    )
    val verticalInset = if (compact) 7.dp else 2.dp
    val insetPx = with(LocalDensity.current) { verticalInset.toPx() }
    val selectedEdge = MaterialTheme.colorScheme.primary
    val accentGlow = DeepTheme.extended.interactionGlow
    Box(modifier.then(input).padding(vertical = verticalInset), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .heightIn(min = if (compact) 34.dp else 44.dp)
                .glassAccentSpill(dark, { maxOf(.32f + selection * .53f, contact) })
                .clip(DeepCorners.Pill)
                .background(themedGlassBody(GlassPlane.Tool, dark).copy(alpha = if (dark) .77f else .72f))
                .then(if (accentGlow != null) Modifier.glassPigmentedFace(
                    GlassPigment.Selected, dark, { .44f + .56f * selection })
                    else Modifier.background(DeepTheme.accentBrush, alpha = selection * if (dark) .37f else .24f))
                .border(1.dp, selectedEdge.copy(alpha = selection * if (dark) .51f else .43f), DeepCorners.Pill)
                .glassFaceLighting(GlassPlane.Tool, dark, tension = { maxOf(selection * .43f, contact) })
                .glassContactLight(dark, { point.value }, { contact }, hitInsetPx = { _, _ -> Offset(0f, insetPx) })
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        ) { val row = this; MicroIconSlot(glyph) { content(row) } }
    }
}
