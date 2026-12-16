package top.deepcommunity.app.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.data.api.ChatApi

internal sealed interface SharedImageTarget {
    data object Post : SharedImageTarget
    data class Chat(val id: String, val group: Boolean) : SharedImageTarget
}

internal class SharedImageHandoff(
    val id: Long,
    val uri: Uri,
    val target: SharedImageTarget,
    val consume: () -> Unit
)

internal val LocalSharedImageHandoff = staticCompositionLocalOf<SharedImageHandoff?> { null }

private data class SharedChatChoice(val label: String, val target: SharedImageTarget.Chat)

@Composable
internal fun SharedImageChooser(image: StagedSharedImage, chat: ChatApi, cancel: () -> Unit, choose: (SharedImageTarget) -> Unit) {
    var choices by remember(image.id) { mutableStateOf<List<SharedChatChoice>?>(null) }
    var query by remember(image.id) { mutableStateOf("") }
    var retry by remember(image.id) { mutableIntStateOf(0) }
    var failed by remember(image.id) { mutableStateOf(false) }
    LaunchedEffect(image.id, retry) {
        choices = null
        failed = false
        val result = try {
            withTimeoutOrNull(9000) {
                coroutineScope {
                    val direct = async { chat.getConversations() }
                    val groups = async { chat.getGroups() }
                    val privateRooms = direct.await().takeIf { it.isSuccessful }?.body() ?: return@coroutineScope null
                    val groupRooms = groups.await().takeIf { it.isSuccessful }?.body() ?: return@coroutineScope null
                    privateRooms.filter { validSharedImageDestination(it.id) }.map {
                        SharedChatChoice(it.peerNickname ?: it.targetUser?.nickname ?: it.peerUsername ?: it.targetUser?.username
                            ?: "未命名用户", SharedImageTarget.Chat(it.id, false))
                    } + groupRooms.filter { it.isMember && validSharedImageDestination(it.id) }.map {
                        SharedChatChoice(it.name, SharedImageTarget.Chat(it.id, true))
                    }
                }
            }
        } catch (error: CancellationException) { throw error }
        catch (_: Exception) { null }
        failed = result == null
        choices = result.orEmpty()
    }
    GlassAlertDialog(
        emphasis = ModalGlassEmphasis.Reading,
        onDismissRequest = cancel,
        title = { Text("分享图片到深度社区") },
        text = {
            Column {
                Text("选择目的地后先预览，不会直接发送或发布。")
                when {
                    choices == null -> Text("正在读取会话…")
                    failed -> TextButton(onClick = { retry++ }) { Text("会话加载失败，重试") }
                    choices.isNullOrEmpty() -> Text("暂无可分享的会话")
                    else -> {
                        OutlinedTextField(value = query, onValueChange = { query = it.take(64) },
                            label = { Text("搜索私聊或群聊") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        val matches = choices.orEmpty().filter { it.label.contains(query.trim(), ignoreCase = true) }
                        matches.take(32).forEach { choice ->
                            TextButton(onClick = { choose(choice.target) }) {
                                Text((if (choice.target.group) "群聊 · " else "私聊 · ") + choice.label)
                            }
                        }
                        if (matches.isEmpty()) Text("没有匹配的会话")
                        else if (matches.size > 32) Text("还有其他会话，请搜索名称")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { choose(SharedImageTarget.Post) }) { Text("放入帖子草稿") } },
        dismissButton = { TextButton(onClick = cancel) { Text("取消") } }
    )
}
