package top.deepcommunity.app.ui.navigation

import android.net.Uri
import top.deepcommunity.app.ui.common.QuickEditedImage
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto

internal sealed interface SharedImageTarget {
    data object Post : SharedImageTarget
    data class Chat(val id: String, val group: Boolean) : SharedImageTarget
}

internal class SharedImageHandoff(
    val id: Long,
    original: Uri,
    val target: SharedImageTarget,
    private val onConsume: () -> Unit,
) {
    private val originalUri = original
    private var selectedEdit by mutableStateOf<QuickEditedImage?>(null)
    private var closing = false
    var editApplyFailed by mutableStateOf(false)
        private set
    fun editFailed() { if (!closing) editApplyFailed = true }
    val isEdited get() = selectedEdit != null
    val uri get() = selectedEdit?.uri ?: originalUri

    fun useEdit(edit: QuickEditedImage): Boolean {
        if (closing) return false
        val prior = selectedEdit
        selectedEdit = edit
        editApplyFailed = false
        if (prior?.file != edit.file) prior?.file?.delete()
        return true
    }

    /** Ownership of the flattened file moves to the receiver only on acceptance. */
    fun confirm(accept: (Uri, java.io.File?) -> Boolean) {
        if (closing || editApplyFailed) return
        if (!accept(uri, selectedEdit?.file)) return
        selectedEdit = null
        closing = true
        onConsume()
    }

    val consume: () -> Unit = {
        if (!closing) {
            discard()
            onConsume()
        }
    }

    fun discard() {
        closing = true
        selectedEdit?.file?.delete()
        selectedEdit = null
    }
}

internal val LocalSharedImageHandoff = staticCompositionLocalOf<SharedImageHandoff?> { null }

internal data class SharedChatChoice(val label: String, val target: SharedImageTarget.Chat) {
    val key get() = (if (target.group) "group:" else "direct:") + target.id
}

internal fun sharedImageDirectChoices(rows: List<ConversationDto>): List<SharedChatChoice> =
    rows.asSequence()
        .filter { validSharedImageDestination(it.id) }
        .map { SharedChatChoice(it.displayName.ifBlank { "未命名用户" }, SharedImageTarget.Chat(it.id, false)) }
        .distinctBy(SharedChatChoice::key)
        .toList()

internal fun sharedImageGroupChoices(rows: List<GroupRoomDto>): List<SharedChatChoice> =
    rows.asSequence()
        .filter { it.isMember && validSharedImageDestination(it.id) }
        .map { SharedChatChoice(it.name.ifBlank { "未命名群聊" }, SharedImageTarget.Chat(it.id, true)) }
        .distinctBy(SharedChatChoice::key)
        .toList()

internal fun filterSharedImageChoices(rows: List<SharedChatChoice>, query: String): List<SharedChatChoice> {
    val needle = query.trim()
    return if (needle.isEmpty()) rows else rows.filter { it.label.contains(needle, ignoreCase = true) }
}

private sealed interface ChoiceList {
    data object Loading : ChoiceList
    data object Unavailable : ChoiceList
    data class Loaded(val rows: List<SharedChatChoice>) : ChoiceList
}

private suspend fun <T> loadChoiceList(
    request: suspend () -> Response<List<T>>,
    map: (List<T>) -> List<SharedChatChoice>,
): ChoiceList = try {
    withTimeoutOrNull(9_000) {
        val response = request()
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            return@withTimeoutOrNull ChoiceList.Unavailable
        }
        response.body()?.let { ChoiceList.Loaded(map(it)) } ?: ChoiceList.Unavailable
    } ?: ChoiceList.Unavailable
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    ChoiceList.Unavailable
}

@Composable
internal fun SharedImageChooser(
    image: StagedSharedImage,
    chat: ChatApi,
    cancel: () -> Unit,
    choose: (SharedImageTarget) -> Unit,
) {
    var directs by remember(image.id) { mutableStateOf<ChoiceList>(ChoiceList.Loading) }
    var groups by remember(image.id) { mutableStateOf<ChoiceList>(ChoiceList.Loading) }
    var query by remember(image.id) { mutableStateOf("") }
    var retryDirect by remember(image.id) { mutableIntStateOf(0) }
    var retryGroup by remember(image.id) { mutableIntStateOf(0) }
    var selected by remember(image.id) { mutableStateOf(false) }
    LaunchedEffect(image.id, chat, retryDirect) {
        directs = ChoiceList.Loading
        directs = loadChoiceList(chat::getConversations, ::sharedImageDirectChoices)
    }
    LaunchedEffect(image.id, chat, retryGroup) {
        groups = ChoiceList.Loading
        groups = loadChoiceList(chat::getGroups, ::sharedImageGroupChoices)
    }

    val select: (SharedImageTarget) -> Unit = { target ->
        if (!selected) {
            selected = true
            // The receiving route still requires explicit preview/accept; this only selects it.
            choose(target)
        }
    }
    val directMatches = remember(directs, query) {
        filterSharedImageChoices((directs as? ChoiceList.Loaded)?.rows.orEmpty(), query)
    }
    val groupMatches = remember(groups, query) {
        filterSharedImageChoices((groups as? ChoiceList.Loaded)?.rows.orEmpty(), query)
    }
    LiquidDialog(onDismissRequest = cancel, emphasis = ModalGlassEmphasis.Reading) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            val previous = window?.attributes?.softInputMode
            if (window != null && previous != null) window.setSoftInputMode(
                (previous and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            )
            onDispose { if (window != null && previous != null) window.setSoftInputMode(previous) }
        }

        // The constrained lazy list is the only scroller. Search and footer remain visible
        // when results are long or the IME shrinks the window.
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            val compact = maxHeight < 320.dp
            val shortWindow = maxHeight < 224.dp
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp)) {
                if (!shortWindow) {
                    Text("分享图片到深度社区", Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium)
                }
                if (!compact) {
                    Text("选择目的地后先预览，不会直接发送或发布。",
                        style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(80) },
                    label = { Text("搜索私聊或群聊") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val listState = rememberLazyListState()
                LaunchedEffect(query.trim()) { listState.scrollToItem(0) }
                FeatheredLazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                ) {
                    choiceSection("direct", "私聊", directs, directMatches, query, { retryDirect++ }, select)
                    choiceSection("group", "群聊", groups, groupMatches, query, { retryGroup++ }, select)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = cancel) { Text("取消") }
                    TextButton(onClick = { select(SharedImageTarget.Post) }) { Text("放入帖子草稿") }
                }
            }
        }
    }
}

private fun LazyListScope.choiceSection(
    id: String,
    label: String,
    state: ChoiceList,
    matches: List<SharedChatChoice>,
    query: String,
    retry: () -> Unit,
    onChoose: (SharedImageTarget) -> Unit,
) {
    item(key = "$id-heading", contentType = "heading") {
        Text(label,
            modifier = Modifier.padding(start = 10.dp, top = 7.dp, bottom = 2.dp).semantics { heading() },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    if (matches.isEmpty()) {
        item(key = "$id-status", contentType = "status") {
            when (state) {
                ChoiceList.Loading -> Text("正在读取${label}…", Modifier.padding(10.dp),
                    style = MaterialTheme.typography.bodySmall)
                ChoiceList.Unavailable -> TextButton(onClick = retry) { Text("重试${label}列表") }
                is ChoiceList.Loaded -> Text(
                    if (query.isBlank()) "暂无可选${label}" else "没有匹配的${label}",
                    Modifier.padding(10.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    } else {
        items(matches, key = SharedChatChoice::key, contentType = { "recipient" }) { choice ->
            TextButton(onClick = { onChoose(choice.target) }, modifier = Modifier.fillMaxWidth()) {
                Text(choice.label, Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
