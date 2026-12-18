package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

@Composable
internal fun CheckmarkTrace(progress: Float, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val a = Offset(size.width * .15f, size.height * .52f)
        val b = Offset(size.width * .40f, size.height * .77f)
        val c = Offset(size.width * .86f, size.height * .23f)
        val first = (progress / .37f).coerceIn(0f, 1f)
        val second = ((progress - .37f) / .63f).coerceIn(0f, 1f)
        if (first > 0f) drawLine(color, a, a + (b - a) * first, 1.8.dp.toPx(), StrokeCap.Round)
        if (second > 0f) drawLine(color, b, b + (c - b) * second, 1.8.dp.toPx(), StrokeCap.Round)
    }
}
