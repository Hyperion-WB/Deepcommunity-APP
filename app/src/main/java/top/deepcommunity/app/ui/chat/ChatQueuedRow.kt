package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun ChatQueuedRow(
    item: ChatQueuedMessage,
    transmitting: Boolean,
    canAct: Boolean,
    retry: () -> Unit,
    discard: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var confirmDiscard by remember(item.clientId) { mutableStateOf(false) }
    if (confirmDiscard) GlassAlertDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text("移出待发消息？") },
        text = { Text("只移除本机记录。如果消息已经送达，不会撤回。") },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("保留") } },
        confirmButton = {
            TextButton(onClick = { confirmDiscard = false; discard() }, enabled = canAct) { Text("移出") }
        }
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Column(
            Modifier.widthIn(max = 286.dp)
                .background(colors.surfaceVariant.copy(alpha = .7f), RoundedCornerShape(17.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(item.attachmentLabel ?: item.content, style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(if (transmitting) "正在发送…" else "未确认送达 · 仅保存在本机",
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            if (!transmitting) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = retry, enabled = canAct) { Text("重试") }
                TextButton(onClick = { confirmDiscard = true }, enabled = canAct) { Text("移出待发") }
            }
        }
    }
}
