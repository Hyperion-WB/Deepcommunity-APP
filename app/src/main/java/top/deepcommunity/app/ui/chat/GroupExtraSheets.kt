package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.GlassOperationSheet
import top.deepcommunity.app.core.designsystem.component.stableSheetBodyDp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import top.deepcommunity.app.core.designsystem.component.MarkdownContent
import top.deepcommunity.app.data.repository.ChatRepository

private fun ChatRepository.groupAnnouncementsGateway() = object : GroupAnnouncementsGateway {
    override val events = incomingRealtime
    override fun list(roomId: String) = getAnnouncements(roomId)
    override suspend fun markRead(roomId: String, id: String) = markAnnouncementRead(roomId, id)
    override fun publish(roomId: String, text: String) = publishAnnouncement(roomId, text)
    override fun delete(roomId: String, id: String) = deleteAnnouncement(roomId, id)
}

@Composable
internal fun rememberGroupAnnouncements(
    roomId: String, repository: ChatRepository, group: Boolean, lifecycle: Lifecycle
): GroupAnnouncementsController {
    val scope = rememberCoroutineScope()
    val controller = remember(roomId, repository, scope) { GroupAnnouncementsController(roomId, repository.groupAnnouncementsGateway(), scope) }
    LaunchedEffect(controller, group, lifecycle) {
        if (group) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            controller.watch()
        }
    }
    return controller
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupAnnouncementSheet(
    legacyAnnouncement: String,
    canManage: Boolean,
    controller: GroupAnnouncementsController,
    close: () -> Unit
) {
    val state by controller.state.collectAsState()
    var selection by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = state.items.firstOrNull { it.id == selection } ?: state.pinned ?: state.items.firstOrNull()
    val announcementList = rememberLazyListState()
    val bodyHeight = stableSheetBodyDp(LocalConfiguration.current.screenHeightDp, .78f, 240, 660).dp
    LaunchedEffect(selected?.id) { if (selected != null) announcementList.scrollToItem(0) }
    GlassOperationSheet(title = "群公告", onDismissRequest = close) { expanded, closeThen ->
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
            .then(if (expanded) Modifier.fillMaxHeight() else Modifier.height(bodyHeight))
            .padding(horizontal = 18.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (editing && canManage) "发布公告" else "群公告", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge)
                if (editing && canManage) {
                    TextButton(enabled = state.pending != "publish", onClick = { editing = false }) { Text("返回公告") }
                } else {
                    if (canManage) TextButton(enabled = state.pending == null, onClick = { editing = true }) { Text("发布") }
                    TextButton(enabled = !state.loading, onClick = controller::refresh) { Text("刷新") }
                }
                TextButton(onClick = { closeThen {} }) { Text("关闭") }
            }
            // Leave the loading mark's height constant when it disappears.
            Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.Center) {
                if (state.loading) GlassProgress(Modifier.fillMaxWidth())
            }
            state.error?.let { Text(it, Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error) }
            if (editing && canManage) {
                // On a short/keyboard-constrained window keep the publish
                // control accessible rather than re-anchoring the entire sheet.
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = state.publishDraft,
                        onValueChange = controller::editDraft,
                        label = { Text("公告内容（支持 Markdown）") },
                        supportingText = { Text("${state.publishDraft.length} / $ANNOUNCEMENT_LIMIT") },
                        enabled = state.pending != "publish", modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        minLines = 3, maxLines = 7
                    )
                    Button(
                        enabled = state.pending == null && normalizeAnnouncementDraft(state.publishDraft) != null,
                        onClick = {
                            controller.publish(canManage) {
                                selection = null
                                editing = false
                            }
                        },
                        modifier = Modifier.align(Alignment.End).padding(top = 5.dp)
                    ) { Text(if (state.pending == "publish") "发布中…" else "发布到本群") }
                }
            } else if (selected == null) {
                if (!state.loaded && legacyAnnouncement.isNotBlank()) {
                    FeatheredLazyColumn(modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(vertical = 14.dp)) {
                        item { MarkdownContent(markdown = legacyAnnouncement) }
                    }
                } else if (!state.loading && state.error == null) {
                    Text("暂无群公告", Modifier.padding(vertical = 20.dp))
                }
            } else {
                FeatheredLazyColumn(state = announcementList, modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item(key = selected.id + "-body") {
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val author = selected.nickname ?: selected.username.orEmpty()
                                Text((if (author.isBlank()) "" else "$author · ") + selected.createdAt.take(10),
                                    style = MaterialTheme.typography.labelMedium)
                                MarkdownContent(markdown = selected.content)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!selected.isRead) TextButton(enabled = state.pending == null,
                                        onClick = { controller.markRead(selected.id) }) { Text("标为已读") }
                                    if (canManage) TextButton(enabled = state.pending == null,
                                        onClick = { deleting = selected.id }) {
                                        Text("删除公告", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                    if (state.items.size > 1) item(key = "history-heading") {
                        Text("公告历史", style = MaterialTheme.typography.titleSmall)
                    }
                    items(state.items.filter { it.id != selected.id }, key = { it.id }) { announcement ->
                        Surface(onClick = { selection = announcement.id }, shape = RoundedCornerShape(13.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(announcement.content.lineSequence().firstOrNull { it.isNotBlank() }?.trimStart('#', ' ').orEmpty(),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(announcement.createdAt.take(10) + if (announcement.isRead) "" else " · 未读",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    val target = deleting?.takeIf { id -> canManage && state.items.any { it.id == id } }
    if (target != null) GlassAlertDialog(
        onDismissRequest = { deleting = null },
        title = { Text("删除这条群公告？") },
        text = { Text("删除后，所有群成员将无法在公告历史中查看这条公告。") },
        confirmButton = { TextButton(enabled = state.pending == null, onClick = {
            deleting = null
            controller.delete(target, canManage)
        }) { Text("删除", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } }
    )
}
