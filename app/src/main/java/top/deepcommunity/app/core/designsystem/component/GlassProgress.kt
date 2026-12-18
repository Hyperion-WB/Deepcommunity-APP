package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.deepcommunity.app.core.common.networkFraction

/** Background operations use three small dots; measured downloads use text,
 * never an indeterminate rail or a guessed percentage. */
@Composable
internal fun GlassProgress(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    animate: Boolean = true,
) {
    val fraction = networkFraction(progress)
    val alignment = if (fraction == null) Modifier else Modifier.progressSemantics(fraction)
    Box(modifier.then(alignment), contentAlignment = Alignment.Center) {
        if (fraction == null) QuietActivityDots(true, color = color, animate = animate)
        else Text("${(fraction * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Reserved inline bounds prevent labels/bubbles from jumping during a write.
 * strokeWidth now sets dot size bias rather than drawing a ring. */
@Composable
internal fun GlassWaitingMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    strokeWidth: Dp = 2.dp,
) {
    Box(modifier.defaultMinSize(minWidth = 24.dp, minHeight = 20.dp), contentAlignment = Alignment.Center) {
        QuietActivityDots(true, Modifier.size(24.dp, 12.dp), color, strokeWidth)
    }
}

/** This displays a server result, not loading. Visible votes retain a graph. */
@Composable
internal fun MeasuredResultRail(
    progress: () -> Float,
    modifier: Modifier,
    color: Color,
    trackColor: Color,
) {
    val value = progress().coerceIn(0f, 1f)
    Canvas(modifier.progressSemantics(value)) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(trackColor, cornerRadius = round)
        if (value > 0f) {
            val width = size.width * value
            drawRoundRect(color, topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f),
                size = Size(width, size.height), cornerRadius = round)
        }
    }
}
