package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

@Composable
fun DeepButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    height: Dp = 48.dp,
    isPrimary: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val motionAllowed = controlMotionAllowed()
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val contact = rememberGlassContact(interactionSource)

    val interactive = enabled && !isLoading
    val visuallyEnabled = enabled || isLoading
    val glyphPress = if (leadingIcon != null) rememberMicroIconPress(interactionSource, interactive) else IdleGlyphSignal
    val pressure = rememberControlPressure(interactionSource, interactive, motionAllowed)
    val shape = DeepCorners.Control
    val palette = MaterialTheme.colorScheme
    val contentColor = when {
        !visuallyEnabled -> palette.onSurfaceVariant
        isPrimary -> palette.onPrimary
        else -> palette.primary
    }
    val accentFill = DeepTheme.accentBrush
    val dark = palette.surface.luminance() < 0.5f
    val fill = if (!visuallyEnabled) palette.surfaceVariant else themedGlassBody(GlassPlane.Tool, dark)
    val litPlane = if (isPrimary && visuallyEnabled) GlassPlane.Action else GlassPlane.Tool
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = maxOf(48.dp, height))
            .semantics {
                if (isLoading) {
                    contentDescription = text
                    stateDescription = "处理中"
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = interactive,
                role = Role.Button,
                onClick = {
                    ThemeManager.hapticIfEnabled(haptic)
                    onClick()
                }
            )
            // Keep semantics and the hit rectangle outside the moving face.
            .controlFaceFeedback(pressure, if (isPrimary) ControlFaceStyle.Filled else ControlFaceStyle.Tonal, motionAllowed)
            .graphicsLayer {
                this.shape = shape
                clip = false
                shadowElevation = 4.dp.toPx() * pressure.value.coerceIn(0f, 1f)
            }
            .glassAccentSpill(dark, { maxOf(if (isPrimary) .76f else .40f, pressure.value) }, visuallyEnabled)
            .clip(shape)
            .then(if (isPrimary && visuallyEnabled) Modifier.background(accentFill,
                alpha = glassOpticProfile(GlassPlane.Action, dark).bodyOpacity)
                else Modifier.background(fill))
            .glassPigmentedFace(
                if (isPrimary) GlassPigment.Prominent else GlassPigment.Rest,
                dark, enabled = visuallyEnabled,
            )
            .glassFaceLighting(litPlane, dark, tension = { pressure.value },
                opticalGain = if (visuallyEnabled) 1f else .45f)
            .glassContactLight(dark, { contact.value }, { pressure.value })
            .then(if (visuallyEnabled) Modifier.glassDepthEdges(dark, false, DeepCorners.ControlRadius,
                tension = { pressure.value }, strength = .65f) else Modifier)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        // Keep the measured label and icon footprint while the spinner is visible.
        // In particular a wrapping translated label must not make nearby controls jump.
        if (isLoading) {
            Row(Modifier.alpha(0f).clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (leadingIcon != null) Box(Modifier.size(20.dp))
                DeepButtonLabel(text, contentColor)
            }
        }
        AnimatedContent(
            targetState = isLoading,
            contentAlignment = Alignment.Center,
            transitionSpec = {
                if (motionAllowed) (fadeIn(tween(130)) + scaleIn(tween(160), initialScale = 0.88f)) togetherWith
                    (fadeOut(tween(90)) + scaleOut(tween(90), targetScale = 0.94f))
                else fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            },
            label = "btn_loading_state"
        ) { loading ->
            if (loading) {
                GlassWaitingMark(
                    strokeWidth = 2.dp,
                    color = contentColor,
                    modifier = Modifier.size(21.dp)
                )
            } else if (leadingIcon != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompositionLocalProvider(
                        LocalContentColor provides contentColor, LocalGlyphSignal provides glyphPress
                    ) { leadingIcon() }
                    DeepButtonLabel(text, contentColor)
                }
            } else {
                DeepButtonLabel(text, contentColor)
            }
        }
    }
}

@Composable
private fun DeepButtonLabel(text: String, contentColor: Color) {
    Text(text = text, color = contentColor, fontSize = 15.sp,
        textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
}
