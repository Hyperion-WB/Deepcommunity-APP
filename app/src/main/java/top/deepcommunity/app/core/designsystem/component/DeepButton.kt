package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
    isPrimary: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val interactive = enabled && !isLoading
    val down = interactive && isPressed
    val pressure by animateFloatAsState(
        targetValue = if (down) 1f else 0f,
        animationSpec = DeepMotion.press(down),
        label = "button-pressure"
    )
    val shape = RoundedCornerShape(18.dp)
    val palette = MaterialTheme.colorScheme
    val contentColor = when {
        !enabled && !isLoading -> palette.onSurfaceVariant
        isPrimary -> palette.onPrimary
        else -> palette.primary
    }
    val base = when {
        !enabled && !isLoading -> palette.surfaceVariant
        isPrimary -> palette.primary
        else -> DeepTheme.extended.glassBackground
    }
    // Tinted glass for primary actions; clear glass for secondary ones.
    // No backdrop node per button, even inside scrollable sheets.
    val fill = remember(base, contentColor, isPrimary) {
        val body = base.copy(alpha = if (isPrimary) 0.91f else 0.65f)
        Brush.verticalGradient(
            0f to lerp(base, contentColor, if (isPrimary) 0.24f else 0.05f),
            0.22f to body,
            0.82f to body,
            1f to lerp(body, contentColor, if (isPrimary) 0.10f else 0.035f)
        )
    }
    val outline = remember(contentColor) {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.94f),
            0.32f to contentColor.copy(alpha = 0.11f),
            0.76f to contentColor.copy(alpha = 0.24f),
            1f to Color.White.copy(alpha = 0.60f)
        )
    }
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
                val lift = pressure.coerceIn(0f, 1f)
                this.shape = shape
                clip = false
                scaleX = 1f + 0.018f * lift
                scaleY = 1f + 0.085f * lift
                translationY = -3.5.dp.toPx() * lift
                shadowElevation = 9.dp.toPx() * lift
            }
            .clip(shape)
            .background(fill)
            .border(0.8.dp, outline, shape)
            .drawBehind {
                if (pressure > 0f) drawRect(contentColor, alpha = 0.08f * pressure)
            }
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
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = contentColor,
                    modifier = Modifier.size(21.dp)
                )
            } else {
                Text(
                    text = text,
                    color = contentColor,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
