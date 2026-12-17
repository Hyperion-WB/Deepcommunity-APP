package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalHapticFeedback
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
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

@Composable
fun DeepButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    height: Dp = 50.dp,
    isPrimary: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val contact = rememberGlassContact(interactionSource)
    val isPressed by interactionSource.collectIsPressedAsState()

    val glyphMotion = LocalGlyphMotionEnabled.current
    val interactive = enabled && !isLoading
    val glyphPress = if (leadingIcon != null) rememberMicroIconPress(interactionSource, interactive) else IdleGlyphSignal
    val down = interactive && isPressed
    val pressure by animateFloatAsState(
        targetValue = if (down) 1f else 0f,
        animationSpec = DeepMotion.press(down),
        label = "button-pressure"
    )
    val shape = DeepCorners.Control
    val palette = MaterialTheme.colorScheme
    val contentColor = when {
        !enabled && !isLoading -> palette.onSurfaceVariant
        isPrimary -> palette.onPrimary
        else -> palette.primary
    }
    val accentFill = DeepTheme.accentBrush
    val dark = palette.surface.luminance() < 0.5f
    val fill = if (!enabled && !isLoading) palette.surfaceVariant else themedGlassBody(GlassPlane.Tool, dark)
    val litPlane = if (isPrimary && enabled) GlassPlane.Action else GlassPlane.Tool
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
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
            .graphicsLayer {
                val lift = if (glyphMotion) 0f else pressure.coerceIn(-.085f, 1f)
                this.shape = shape
                clip = false
                scaleX = 1f + 0.018f * lift
                scaleY = 1f + 0.085f * lift
                translationY = -3.5.dp.toPx() * lift
                shadowElevation = 8.dp.toPx() * lift.coerceAtLeast(0f)
            }
            .clip(shape)
            .then(if (isPrimary && enabled) Modifier.background(accentFill,
                alpha = glassOpticProfile(GlassPlane.Action, dark).bodyOpacity)
                else Modifier.background(fill))
            .glassFaceLighting(litPlane, dark, tension = { pressure },
                opticalGain = if (enabled) 1f else .45f)
            .glassContactLight(dark, { contact.value }, { pressure })
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isLoading,
            contentAlignment = Alignment.Center,
            transitionSpec = {
                (fadeIn(tween(130)) + scaleIn(tween(160), initialScale = 0.88f)) togetherWith
                    (fadeOut(tween(90)) + scaleOut(tween(90), targetScale = 0.94f))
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
