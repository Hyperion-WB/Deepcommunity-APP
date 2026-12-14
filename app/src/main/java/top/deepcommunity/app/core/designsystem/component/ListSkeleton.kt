package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A single drawing node instead of composing mock rows. Stop pulsing on a slow network. */
@Composable
internal fun ListSkeleton(feed: Boolean = false) {
    val surface = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    val pulse = remember { Animatable(0.075f) }
    LaunchedEffect(Unit) {
        repeat(2) {
            pulse.animateTo(0.135f, tween(480))
            pulse.animateTo(0.075f, tween(480))
        }
    }
    Canvas(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { contentDescription = "正在加载" }
    ) {
        val line = ink.copy(alpha = pulse.value)
        val gap = 12.dp.toPx()
        val height = if (feed) 164.dp.toPx() else 78.dp.toPx()
        val radius = CornerRadius(18.dp.toPx())
        var y = 0f
        while (y + height <= size.height) {
            drawRoundRect(surface, Offset(0f, y), Size(size.width, height), radius)
            drawCircle(line, 18.dp.toPx(), Offset(34.dp.toPx(), y + 36.dp.toPx()))
            val inset = 62.dp.toPx()
            val text = (size.width - inset - 20.dp.toPx()).coerceAtLeast(0f)
            drawRoundRect(line, Offset(inset, y + 21.dp.toPx()), Size(text * 0.45f, 12.dp.toPx()), radius)
            drawRoundRect(line, Offset(inset, y + 42.dp.toPx()), Size(text * 0.77f, 10.dp.toPx()), radius)
            if (feed) {
                repeat(3) { i ->
                    drawRoundRect(line, Offset(16.dp.toPx(), y + (78 + 24 * i).dp.toPx()),
                        Size(size.width * (if (i == 2) 0.54f else 0.83f), 12.dp.toPx()), radius)
                }
            }
            y += height + gap
        }
    }
}
