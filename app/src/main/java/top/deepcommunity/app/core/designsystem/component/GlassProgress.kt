package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.networkFraction
import top.deepcommunity.app.core.common.waitingSweep

/** Measured progress fills from start. With no measurement, a short travelling
 * mark never pretends to be a percentage. Only this 3dp canvas reads the clock. */
@Composable
internal fun GlassProgress(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    val fraction = networkFraction(progress)
    val travel = if (fraction == null) {
        rememberInfiniteTransition(label = "waiting").animateFloat(
            initialValue = .5f, targetValue = 1.5f,
            animationSpec = infiniteRepeatable(tween(1190, easing = LinearEasing)),
            label = "waiting-mark"
        )
    } else null
    val semantics = if (fraction == null) Modifier.progressSemantics() else Modifier.progressSemantics(fraction)
    Canvas(modifier.fillMaxWidth().height(3.dp).then(semantics)) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color.copy(alpha = 0.095f), cornerRadius = radius)
        // The repeat endpoints are at the same, visible phase. When the
        // platform disables animation the resulting stationary mark stays visible.
        val phase = (travel?.value ?: .5f) % 1f
        val segment = if (fraction == null) waitingSweep(phase) else 0f..fraction
        val width = size.width * (segment.endInclusive - segment.start)
        val offset = size.width * segment.start
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width - offset else offset
        if (width > 0f) {
            drawRoundRect(color.copy(alpha = .64f), Offset(left, 0f), Size(width, size.height), radius)
            if (width > size.height * 2f) {
                val inset = size.height * .44f
                drawRoundRect(
                    Color.White.copy(alpha = .34f),
                    Offset(left + inset, size.height * .20f),
                    Size(width - inset * 2f, size.height * .29f),
                    CornerRadius(size.height * .15f)
                )
            }
        }
    }
}
