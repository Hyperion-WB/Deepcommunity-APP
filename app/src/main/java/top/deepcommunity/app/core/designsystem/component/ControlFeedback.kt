package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.LocalThemeTransition

/** The root theme already observes system animation scale and Battery Saver.
 * Do not register a receiver or setting observer for each list/button item. */
@Composable
internal fun controlMotionAllowed(): Boolean = LocalThemeTransition.current != null

/** A press still receives immediate optical feedback when motion is disabled.
 * Reading this state exclusively in draw keeps frames out of composition. */
@Composable
internal fun rememberControlPressure(
    source: InteractionSource,
    enabled: Boolean = true,
    motionAllowed: Boolean = controlMotionAllowed(),
): State<Float> {
    val pressed by source.collectIsPressedAsState()
    val down = enabled && pressed
    val target = if (down) 1f else 0f
    if (!motionAllowed || !enabled) return rememberUpdatedState(target)
    return animateFloatAsState(target, DeepMotion.press(down), label = "control-pressure")
}

/** Only paint is transformed; LayoutCoordinates, click semantics, focus and
 * minimum interactive size remain exactly those of the original control.
 * No new pointer handler and no extra animation loop/graphics layer. */
internal fun Modifier.controlFaceFeedback(
    pressure: State<Float>,
    style: ControlFaceStyle,
    motionAllowed: Boolean,
): Modifier = if (!motionAllowed) this else drawWithContent {
    val value = pressure.value
    val sx = style.scaleX(value)
    val sy = style.scaleY(value)
    if (sx == 1f && sy == 1f) drawContent()
    else scale(sx, sy, pivot = center) { this@drawWithContent.drawContent() }
}
