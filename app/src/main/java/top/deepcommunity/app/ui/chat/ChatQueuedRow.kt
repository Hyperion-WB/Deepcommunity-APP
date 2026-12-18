package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.ChatContentParser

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
    val parsed = remember(item.content) { ChatContentParser.parse(item.content) }
    val standalone = parsed.drawStandaloneMedia
    val themedOwn = themedOutgoingChat(parsed)
    val ownInk = themedOwn?.ink ?: colors.onPrimary
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 2.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.End
    ) {
        Box {
            Column(
                Modifier.widthIn(max = 280.dp)
                    .then(if (standalone) Modifier else Modifier.background(themedOwn?.fill ?: colors.primary, shape))
                    .padding(horizontal = if (standalone) 0.dp else 12.dp,
                        vertical = if (standalone) 2.dp else 8.dp)
            ) {
                if (!item.replyId.isNullOrBlank()) {
                    Text("回复消息", modifier = Modifier.fillMaxWidth()
                        .background(if (standalone) colors.surfaceVariant else ownInk.copy(alpha = if (themedOwn == null) .15f else .12f),
                            RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                        color = if (standalone) colors.onSurfaceVariant else ownInk,
                        maxLines = 1, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                }
                // Same line height/frame as the confirmed row; sending doesn't truncate
                // the user's text or replace a thumbnail with a one-line label.
                if (parsed.pureText.isNotBlank() || parsed.imageUrls.isEmpty()) {
                    Text(parsed.pureText.ifBlank { item.attachmentLabel ?: item.content },
                        color = ownInk, fontSize = 14.sp, lineHeight = 20.sp)
                }
                if (parsed.imageUrls.isNotEmpty()) {
                    if (parsed.pureText.isNotBlank()) Spacer(Modifier.height(6.dp))
                    parsed.imageUrls.forEach { raw ->
                        val full = ChatContentParser.toFullImageUrl(raw)
                        ChatTimelineMedia(full, chatMediaFrame(full, "text", standalone, parsed.imageUrls.size))
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            if (transmitting) {
                // Outside the bubble's leading edge, overlaid without changing row height.
                Box(Modifier.align(Alignment.CenterStart).offset(x = (-12).dp)
                    .size(5.dp).background(colors.primary, CircleShape)
                    .semantics { contentDescription = "正在发送" })
            }
        }
        if (!transmitting) {
            Text("未确认送达 · 仅保存在本机", color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = retry, enabled = canAct) { Text("重试") }
                TextButton(onClick = { confirmDiscard = true }, enabled = canAct) { Text("移出待发") }
            }
        }
    }
}
