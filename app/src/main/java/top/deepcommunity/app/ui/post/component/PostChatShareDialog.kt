package top.deepcommunity.app.ui.post.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.ui.post.PostChatShare
import top.deepcommunity.app.ui.post.PostShareRecipient

@Composable
internal fun PostChatShareDialog(post: PostItemDto, share: PostChatShare, onDismiss: () -> Unit, onShared: () -> Unit) {
    val session = remember(post.id, share) { share.session() }
    val scope = rememberCoroutineScope()
    var groupResult by remember(post.id) { mutableStateOf<Resource<List<PostShareRecipient>>>(Resource.Loading) }
    var directResult by remember(post.id) { mutableStateOf<Resource<List<PostShareRecipient>>>(Resource.Loading) }
    var retryGroup by remember(post.id) { mutableIntStateOf(0) }
    var retryDirect by remember(post.id) { mutableIntStateOf(0) }
    var query by remember(post.id) { mutableStateOf("") }
    var target by remember(post.id) { mutableStateOf<PostShareRecipient?>(null) }
    var sending by remember(post.id) { mutableStateOf(false) }
    var error by remember(post.id) { mutableStateOf<String?>(null) }
    var attempted by remember(post.id) { mutableStateOf(false) }
    LaunchedEffect(session, retryDirect) {
        if (session == null) return@LaunchedEffect
        directResult = Resource.Loading
        directResult = withTimeoutOrNull(9_000) { share.recipients(session, false) }
            ?: Resource.Error("私聊加载超时")
    }
    LaunchedEffect(session, retryGroup) {
        if (session == null) return@LaunchedEffect
        groupResult = Resource.Loading
        groupResult = withTimeoutOrNull(9_000) { share.recipients(session, true) }
            ?: Resource.Error("群聊加载超时")
    }
    val choice = target
    val close = { if (!sending) onDismiss() }
    GlassAlertDialog(
        onDismissRequest = close,
        emphasis = ModalGlassEmphasis.Reading,
        title = { Text(if (choice == null) "分享到会话" else "确认分享") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(post.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium)
                if (session == null) {
                    Text("请先登录，再打开分享。")
                } else if (choice == null) {
                    Text("先选择会话，再确认发送帖子链接。")
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(80) },
                        label = { Text("搜群聊或私聊") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (groupResult is Resource.Error) TextButton(onClick = { retryGroup++ }) { Text("重试群聊列表") }
                    if (directResult is Resource.Error) TextButton(onClick = { retryDirect++ }) { Text("重试私聊列表") }
                    if (groupResult == Resource.Loading || directResult == Resource.Loading) Text("正在加载会话…")
                    val recipients = remember(groupResult, directResult, query) {
                        val groups = (groupResult as? Resource.Success)?.data.orEmpty()
                        val directs = (directResult as? Resource.Success)?.data.orEmpty()
                        (directs + groups).filter { it.name.contains(query.trim(), ignoreCase = true) }
                    }
                    if (recipients.isNotEmpty()) {
                        FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                            items(recipients, key = PostShareRecipient::key) { item ->
                                TextButton(onClick = {
                                    if (!share.isCurrent(session)) {
                                        error = "登录已变化，请重新打开分享"
                                    } else {
                                        error = null
                                        attempted = false
                                        target = item
                                    }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(item.kindLabel, color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelMedium)
                                        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    } else if (groupResult is Resource.Success && directResult is Resource.Success) {
                        Text(if (query.isBlank()) "暂无已加入的群聊或现有私聊" else "没有匹配的会话")
                    }
                } else {
                    Text("发送到：${choice.kindLabel} · ${choice.name}")
                    if (attempted && error != null) Text("重试会使用同一条发送记录，不会重复发送。")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (choice != null && session != null) {
                TextButton(enabled = !sending, onClick = {
                    if (!sending) {
                        sending = true
                        attempted = true
                        error = null
                        scope.launch {
                            var confirmed = false
                            try {
                                val result = withTimeoutOrNull(18_000) {
                                    share.send(session, post.id, post.status, choice)
                                } ?: Resource.Error("未确认是否送达")
                                when (result) {
                                    is Resource.Success -> {
                                        confirmed = true
                                        onShared()
                                    }
                                    is Resource.Error -> error = result.message
                                    Resource.Loading -> error = "未确认是否送达"
                                }
                            } finally {
                                // Keep the tap gate closed between confirmation and removal of the dialog.
                                if (!confirmed) sending = false
                            }
                        }
                    }
                }) { Text(if (sending) "发送中…" else if (attempted) "重试发送" else "确认发送") }
            }
        },
        dismissButton = {
            TextButton(enabled = !sending, onClick = {
                if (choice == null || attempted) onDismiss() else {
                    target = null
                    error = null
                }
            }) { Text(if (choice == null || attempted) "关闭" else "换个会话") }
        }
    )
}
