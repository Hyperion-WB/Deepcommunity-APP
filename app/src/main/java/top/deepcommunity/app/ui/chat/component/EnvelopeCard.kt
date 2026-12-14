package top.deepcommunity.app.ui.chat.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.FireworksEnvelope

internal val envelopeSurface = Brush.linearGradient(listOf(Color(0xFFAD382C), Color(0xFF812137)))

/** No faux open button: only the chat bubble's normal message actions apply. */
@Composable
internal fun EnvelopeCard(packet: FireworksEnvelope) {
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(33.dp, 39.dp)) {
            val gold = Color(0xFFFFD89A)
            val fold = Offset(size.width * 0.5f, size.height * 0.47f)
            drawRoundRect(Color(0xFFFFE6B7), cornerRadius = CornerRadius(6.dp.toPx()))
            drawLine(Color(0xFF9D3928), Offset(0f, size.height * 0.21f), fold, 1.5.dp.toPx())
            drawLine(Color(0xFF9D3928), Offset(size.width, size.height * 0.21f), fold, 1.5.dp.toPx())
            drawCircle(Color(0xFFA72D24), 6.dp.toPx(), fold)
            drawCircle(gold, 2.dp.toPx(), fold)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.widthIn(max = 198.dp)) {
            Text(packet.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            packet.greeting?.let {
                Text(it, color = Color.White, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
            Text("社区菜园 · 群内专享", color = Color(0xFFFFE6BC), fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}
