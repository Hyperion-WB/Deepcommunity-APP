package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.notification.unreadLabel

/** Use a real diameter, independent of the surrounding title's line height.
 * One digit stays circular; larger counts widen instead of squeezing vertically. */
@Composable
internal fun UnreadCountBadge(
    count: Int,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    mentioned: Boolean = false,
    numericOnly: Boolean = false
) {
    if (count <= 0) return
    val label = if (numericOnly) count.toString() else unreadLabel(count) ?: return
    val color = when {
        mentioned -> Color(0xFFA34A00)
        muted -> Color(0xFF646B74)
        else -> Color(0xFFC52940)
    }
    val diameter = with(LocalDensity.current) { maxOf(18.dp, 13.sp.toDp() + 4.dp) }
    Box(
        modifier.clearAndSetSemantics { contentDescription = "未读 $count 条" }
            .height(diameter).widthIn(min = diameter)
            .background(color, CircleShape)
            .padding(horizontal = if (label.length > 1) 5.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontWeight = FontWeight.Bold, color = Color.White,
            fontSize = 10.sp, lineHeight = 12.sp, softWrap = false, maxLines = 1)
    }
}
