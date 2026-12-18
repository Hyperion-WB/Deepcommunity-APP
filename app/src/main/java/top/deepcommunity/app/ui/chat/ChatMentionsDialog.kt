package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.interaction.MutableInteractionSource
import top.deepcommunity.app.core.designsystem.component.MicroIconSlot
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.viewportTopFeather
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import top.deepcommunity.app.core.common.ChatContentParser
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.data.model.AnchoredMentionContext
import top.deepcommunity.app.data.model.ChatHistoryHit
import top.deepcommunity.app.data.model.ChatMention
import top.deepcommunity.app.data.repository.MentionLoad

@Composable
internal fun ChatMentionsButton(onClick: () -> Unit, modifier: Modifier = Modifier, short: Boolean = false) {
    if (short) {
        GlassIconButton(onClick = onClick, modifier = modifier) {
            Icon(Icons.Outlined.AlternateEmail, contentDescription = "@我 的消息", modifier = Modifier.size(21.dp))
        }
    } else {
        TextButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.AlternateEmail, contentDescription = null, modifier = Modifier.size(17.dp))
            Text("@我", modifier = Modifier.padding(start = 6.dp), maxLines = 1)
        }
    }
}

/** Kept only while the same signed-in user is browsing this inbox. */
internal class ChatMentionsInboxState(val sessionKey: Long?, val list: LazyListState) {
    var rows by mutableStateOf<List<ChatMention>?>(null)
    var loading by mutableStateOf(true)
    var failure by mutableStateOf<MentionLoad.Failure?>(null)
    var requestId by mutableIntStateOf(0)
    var completedRequest = -1
    var requestedExtended by mutableStateOf(false)
    var loadedExtended by mutableStateOf(false)
    var lastSuccessMs: Long? = null
}

@Composable
internal fun rememberChatMentionsInboxState(sessionKey: Long?): ChatMentionsInboxState =
    androidx.compose.runtime.key(sessionKey) {
        val list = rememberLazyListState()
        remember(sessionKey, list) { ChatMentionsInboxState(sessionKey, list) }
    }

/** The conversation filter uses only the account's real mention inbox, not
 * string matching and not a read acknowledgement. */
@Composable
internal fun ChatMentionsPanel(
    state: ChatMentionsInboxState,
    onOpenMessage: (ChatMention) -> Unit,
    load: suspend () -> MentionLoad<List<ChatMention>>,
    loadMore: suspend () -> MentionLoad<List<ChatMention>>,
    modifier: Modifier = Modifier,
) {
    val latestLoad by rememberUpdatedState(load)
    val latestLoadMore by rememberUpdatedState(loadMore)
    val colors = MaterialTheme.colorScheme
    fun refresh(extended: Boolean = state.requestedExtended) {
        if (state.loading) return
        state.requestedExtended = extended
        state.loading = true
        state.requestId++
    }

    LaunchedEffect(state) {
        // Keep the existing rows while refreshing on a later visit.
        val last = state.lastSuccessMs
        if (last != null && SystemClock.elapsedRealtime() - last >= 15_000L) refresh()
    }
    LaunchedEffect(state, state.requestId) {
        val request = state.requestId
        if (state.completedRequest == request) return@LaunchedEffect
        val extended = state.requestedExtended
        state.loading = true
        state.failure = null
        val result = withTimeoutOrNull(12_000) {
            if (extended) latestLoadMore() else latestLoad()
        } ?: MentionLoad.Failure("@我 的消息加载超时")
        if (state.requestId != request) return@LaunchedEffect
        when (result) {
            is MentionLoad.Success -> {
                state.rows = result.value
                state.loadedExtended = extended
                state.lastSuccessMs = SystemClock.elapsedRealtime()
            }
            is MentionLoad.Failure -> state.failure = result
        }
        state.completedRequest = request
        state.loading = false
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("群聊提及", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                Text(
                    if (state.loadedExtended) "近 180 天 · 最多 100 条" else "近 30 天 · 最多 30 条",
                    style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant
                )
            }
            GlassIconButton(enabled = !state.loading, onClick = { refresh() }) {
                Icon(Icons.Outlined.Refresh, contentDescription = "刷新 @我 的消息",
                    modifier = Modifier.size(20.dp))
            }
        }
        LazyColumn(
            state = state.list,
            modifier = Modifier.weight(1f).fillMaxWidth().viewportTopFeather { state.list.canScrollBackward },
            contentPadding = PaddingValues(top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (state.rows?.isEmpty() == true && !state.loading && state.failure == null) {
                item(key = "empty") {
                    InboxStatus(if (state.loadedExtended) "近 180 天没有收到单独提及"
                    else "近 30 天没有收到单独提及")
                }
            }
            items(state.rows.orEmpty(), key = { it.roomId + ":" + it.id }, contentType = { "message" }) { mention ->
                InboxMentionRow(mention, enabled = true) { onOpenMessage(mention) }
            }
            when {
                state.loading -> item(key = "loading") {
                    InboxStatus(if (state.rows == null) "正在加载…" else "正在更新提及…", loading = true)
                }
                state.failure != null -> item(key = "error") {
                    state.failure?.let { error ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(error.message, modifier = Modifier.weight(1f), color = colors.error,
                                style = MaterialTheme.typography.bodyMedium)
                            if (error.retryable) TextButton(onClick = { refresh() }) { Text("重试") }
                        }
                    }
                }
                !state.loadedExtended -> item(key = "load_older") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { refresh(extended = true) }) { Text("查看近 180 天") }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxStatus(message: String, loading: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 18.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            GlassWaitingMark(modifier = Modifier.size(16.dp).clearAndSetSemantics {}, strokeWidth = 2.dp)
        }
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InboxMentionRow(item: ChatMention, enabled: Boolean, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val glyph = rememberMicroIconPress(interaction, enabled)
    val snippet = remember(item) { mentionPreview(item) }
    val time = remember(item.createdAt) { mentionTime(item.createdAt) }
    Row(
        Modifier.fillMaxWidth().clip(DeepCorners.Control)
            .background(colors.onSurface.copy(alpha = 0.035f))
            .heightIn(min = 64.dp)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled,
                role = Role.Button, onClickLabel = "定位到这条群消息") {
                haptics.givePulse(Pulse.Selection)
                onOpen()
            }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        UserAvatar(avatarUrl = item.avatarUrl, displayName = item.displayName, size = 34.dp,
            modifier = Modifier.clearAndSetSemantics { })
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(item.roomName.ifBlank { "群聊" } + " · " + item.displayName,
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(snippet, color = colors.onSurface, style = MaterialTheme.typography.bodyMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (time.isNotEmpty()) Text(time, color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall, maxLines = 1)
        MicroIconSlot(glyph) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = null,
                tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

private val mentionTimeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private fun mentionTime(raw: String): String = runCatching {
    Instant.parse(raw).atZone(ZoneId.systemDefault()).format(mentionTimeFormat)
}.getOrDefault("")


/** Read-only preview of the exact mentioned message; a successful preview is
 * not a read receipt. Entering the conversation is a separate explicit action. */
@Composable
internal fun ChatMentionContextDialog(
    mention: ChatMention,
    onDismiss: () -> Unit,
    onOpenGroup: (String) -> Unit,
    load: suspend () -> MentionLoad<AnchoredMentionContext>,
    sessionKey: Long? = null
) {
    val latestLoad by rememberUpdatedState(load)
    var request by remember(sessionKey, mention.roomId, mention.id) { mutableIntStateOf(0) }
    var result by remember(sessionKey, mention.roomId, mention.id, request) {
        mutableStateOf<MentionLoad<AnchoredMentionContext>?>(null)
    }
    var navigating by remember(sessionKey, mention.roomId, mention.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(sessionKey, mention.roomId, mention.id, request) { result = latestLoad() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassBox(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 560.dp).fillMaxWidth(),
            shape = DeepCorners.Panel,
            elevation = 16.dp
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 9.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("原消息上下文", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        Text(mention.roomName.ifBlank { "群聊" }, style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    GlassIconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "返回 @我 收件箱",
                            modifier = Modifier.size(20.dp))
                    }
                }
                when (val detail = result) {
                    null -> InboxStatus("正在定位原消息…", loading = true)
                    is MentionLoad.Failure -> {
                        InboxStatus(detail.message)
                        if (detail.retryable) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TextButton(onClick = { if (result is MentionLoad.Failure) request++ }) { Text("重试") }
                            }
                        }
                    }
                    is MentionLoad.Success -> {
                        val window = detail.value
                        val listState = rememberLazyListState(initialFirstVisibleItemIndex = window.anchorIndex)
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 430.dp).padding(vertical = 7.dp)
                                .viewportTopFeather { listState.canScrollBackward },
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(window.rows, key = { it.id }, contentType = { "context" }) { row ->
                                MentionContextRow(row, anchor = row.id == mention.id)
                            }
                        }
                        DeepButton(
                            text = "进入群聊", enabled = !navigating, height = 46.dp, isPrimary = false,
                            onClick = {
                                if (!navigating) {
                                    navigating = true
                                    onOpenGroup(mention.roomId)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionContextRow(item: ChatMention, anchor: Boolean) {
    val colors = MaterialTheme.colorScheme
    val snippet = remember(item) { mentionPreview(item) }
    val time = remember(item.createdAt) { mentionTime(item.createdAt) }
    Column(
        Modifier.fillMaxWidth().clip(DeepCorners.Control)
            .background(if (anchor) colors.primary.copy(alpha = .11f) else colors.onSurface.copy(alpha = .035f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (anchor) Text("提及你的原消息", style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold, color = colors.primary, modifier = Modifier.semantics { heading() })
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(item.displayName, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (time.isNotEmpty()) Text(time, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        Text(snippet, color = colors.onSurface, style = MaterialTheme.typography.bodyMedium,
            maxLines = if (anchor) 8 else 4, overflow = TextOverflow.Ellipsis)
    }
}

private fun mentionPreview(item: ChatMention): String {
    val kind = item.messageType
    if (kind == "sticker") return "[表情]"
    if (!kind.isNullOrBlank() && kind != "text") {
        return ChatHistoryHit(
            id = item.id, content = item.content, type = kind, createdAt = item.createdAt
        ).displayPreview().take(600)
    }
    val message = ChatContentParser.parse(item.content)
    return message.pureText.trim().take(600).ifBlank { if (message.isPureImage) "[图片]" else "[消息]" }
}
