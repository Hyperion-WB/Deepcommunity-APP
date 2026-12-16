package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.theme.DeepCorners

@Composable
internal fun ChatRealtimeStatus(
    status: ChatRealtimeSync,
    onResume: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showProgress by remember(status) { mutableStateOf(false) }
    LaunchedEffect(status) {
        if (status == ChatRealtimeSync.Syncing) {
            delay(600)
            showProgress = true
        }
    }
    if (status == ChatRealtimeSync.Idle || (status == ChatRealtimeSync.Syncing && !showProgress)) return
    val colors = MaterialTheme.colorScheme
    GlassBox(modifier.widthIn(max = 420.dp), shape = DeepCorners.Control,
        backgroundColor = colors.surfaceVariant, elevation = 2.dp) {
        Row(
            Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when (status) {
                    ChatRealtimeSync.Syncing -> "正在补齐会话消息"
                    ChatRealtimeSync.Continue -> "还有离线消息待同步"
                    ChatRealtimeSync.Retry -> "同步中断，已保留当前位置"
                    ChatRealtimeSync.Reload -> "历史需要重新衔接；载入最新后可上翻"
                    ChatRealtimeSync.Idle -> ""
                },
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
            when (status) {
                ChatRealtimeSync.Syncing -> QuietActivityDots(active = true, modifier = Modifier.padding(end = 7.dp))
                ChatRealtimeSync.Continue -> TextButton(onClick = onResume) { Text("继续同步") }
                ChatRealtimeSync.Retry -> TextButton(onClick = onResume) { Text("重试") }
                ChatRealtimeSync.Reload -> TextButton(onClick = onReload) { Text("载入最新") }
                ChatRealtimeSync.Idle -> Unit
            }
        }
    }
}
