package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.repository.ChatRepository

@Composable
internal fun rememberNativeChatHistoryActions(
    conversationId: String,
    repository: ChatRepository,
    group: Boolean,
    self: String?,
    draft: () -> String,
    onRestore: (String) -> Unit,
    onCleared: () -> Unit,
    onMessage: (String) -> Unit
): NativeChatHistoryActions {
    val scope = rememberCoroutineScope()
    val currentDraft by rememberUpdatedState(draft)
    val restore by rememberUpdatedState(onRestore)
    val cleared by rememberUpdatedState(onCleared)
    val report by rememberUpdatedState(onMessage)
    val actions = remember(conversationId, repository, scope, group, self) {
        NativeChatHistoryActions(conversationId, repository, scope, group, self,
            getDraft = { currentDraft() }, restore = { restore(it) },
            cleared = { cleared() }, report = { report(it) })
    }
    NativeChatHistoryDialogs(actions)
    return actions
}

internal class NativeChatHistoryActions(
    private val conversationId: String,
    private val repository: ChatRepository,
    private val scope: CoroutineScope,
    private val group: Boolean,
    private val self: String?,
    private val getDraft: () -> String,
    private val restore: (String) -> Unit,
    private val cleared: () -> Unit,
    private val report: (String) -> Unit
) {
    var clearConfirm by mutableStateOf(false)
        private set
    var replaceDraftConfirm by mutableStateOf<String?>(null)
        private set
    var pending by mutableStateOf(false)
        private set

    fun canReedit(message: ChatMessageDto): Boolean =
        self != null && message.senderId == self && message.isRecalled && message.msgType == "text"

    fun reedit(message: ChatMessageDto) {
        if (!canReedit(message) || pending) return
        pending = true
        scope.launch {
            try {
                when (val result = repository.getRecalledOriginal(conversationId.takeIf { group }, message.id).last()) {
                    is Resource.Success -> {
                        val original = result.data.content
                        if (original.isBlank()) report("撤回原文已不可用")
                        else if (getDraft().isNotBlank()) replaceDraftConfirm = original
                        else restore(original)
                    }
                    is Resource.Error -> report(result.message)
                    is Resource.Loading -> Unit
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { report("未能取回撤回原文，请重试") }
            finally { pending = false }
        }
    }

    fun restoreConfirmed() {
        replaceDraftConfirm?.let(restore)
        replaceDraftConfirm = null
    }

    fun cancelRestore() { replaceDraftConfirm = null }

    fun requestClear() {
        if (!group && !pending) clearConfirm = true
    }

    fun cancelClear() { clearConfirm = false }

    fun clearConfirmed() {
        if (group || pending || !clearConfirm) return
        clearConfirm = false
        pending = true
        scope.launch {
            try {
                when (val result = repository.clearDirectHistory(conversationId).last()) {
                    is Resource.Success -> {
                        cleared()
                        report("已清空你这边的聊天记录")
                    }
                    is Resource.Error -> report(result.message)
                    is Resource.Loading -> Unit
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { report("未能清空聊天记录，请重试") }
            finally { pending = false }
        }
    }
}

@Composable
private fun NativeChatHistoryDialogs(actions: NativeChatHistoryActions) {
    if (actions.clearConfirm) GlassAlertDialog(
        onDismissRequest = actions::cancelClear,
        title = { Text("清空私聊记录？") },
        text = { Text("清空后，你将无法在此会话中查看或搜索之前的消息。对方的记录不受影响。") },
        confirmButton = { TextButton(onClick = actions::clearConfirmed) {
            Text("清空我的记录", color = MaterialTheme.colorScheme.error)
        } },
        dismissButton = { TextButton(onClick = actions::cancelClear) { Text("取消") } }
    )
    if (actions.replaceDraftConfirm != null) GlassAlertDialog(
        onDismissRequest = actions::cancelRestore,
        title = { Text("用撤回原文替换当前草稿？") },
        text = { Text("原文只会填到输入框，不会自动发送。保留草稿则不会作任何修改。") },
        confirmButton = { TextButton(onClick = actions::restoreConfirmed) { Text("替换草稿") } },
        dismissButton = { TextButton(onClick = actions::cancelRestore) { Text("保留草稿") } }
    )
}
