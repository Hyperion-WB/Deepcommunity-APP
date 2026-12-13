package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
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
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(980, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "waiting-mark"
        )
    } else null
    val semantics = if (fraction == null) Modifier.progressSemantics() else Modifier.progressSemantics(fraction)
    Canvas(modifier.fillMaxWidth().height(3.dp).then(semantics)) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color.copy(alpha = 0.095f), cornerRadius = radius)
        val width = size.width * (fraction ?: 0.24f)
        val offset = (size.width - width) * (travel?.value ?: 0f)
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width - offset else offset
        if (width > 0f) drawRoundRect(color.copy(alpha = 0.82f), Offset(left, 0f),
            Size(width, size.height), radius)
    }
}
