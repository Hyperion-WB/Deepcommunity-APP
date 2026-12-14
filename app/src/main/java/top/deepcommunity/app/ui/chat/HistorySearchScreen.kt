package top.deepcommunity.app.ui.chat

import androidx.compose.animation.core.tween
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassSearchField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.model.ChatHistoryHit
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold
import javax.inject.Inject
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class HistoryQuery(val text: String = "", val sender: String = "", val kind: String = "all")

data class HistorySearchState(
    val query: HistoryQuery? = null,
    val rows: List<ChatHistoryHit> = emptyList(),
    val busy: Boolean = false,
    val error: String? = null,
    val failedOnMore: Boolean = false,
    val hasMore: Boolean = false,
    val contextId: String? = null,
    val contextRows: List<ChatHistoryHit> = emptyList(),
    val contextBusy: Boolean = false,
    val contextError: String? = null
)

@HiltViewModel
class HistorySearchViewModel @Inject constructor(
    private val api: ChatApi,
    saved: SavedStateHandle
) : ViewModel() {
    private val conversation = checkNotNull(saved.get<String>("conversation"))
    val group = saved.get<Boolean>("group") ?: false
    private val mutable = MutableStateFlow(HistorySearchState())
    val state = mutable.asStateFlow()
    private var searching: Job? = null
    private var loadingContext: Job? = null

    fun search(query: HistoryQuery, more: Boolean = false) {
        val clean = query.copy(text = query.text.trim().take(50), sender = query.sender.trim().take(64))
        if (clean.text.isBlank() && (!group || (clean.sender.isBlank() && clean.kind == "all"))) return
        val previous = mutable.value
        if (more && (!group || previous.busy || !previous.hasMore || previous.query != clean)) return
        val before = if (more) previous.rows.lastOrNull()?.id ?: return else null
        searching?.cancel()
        mutable.update { s -> s.copy(query = clean, rows = if (more || s.query == clean) s.rows else emptyList(),
            busy = true, error = null, failedOnMore = false, hasMore = more && s.hasMore) }
        searching = viewModelScope.launch {
            try {
                val result = if (group) api.searchRoomHistory(conversation, clean.text, clean.sender, clean.kind, before, null, 25)
                    else api.searchDirectHistory(conversation, clean.text, null, 50)
                val matches = result.body()?.takeIf { result.isSuccessful } ?: error("Unable to search")
                mutable.update { s -> s.copy(rows = ((if (more) s.rows else emptyList()) + matches).distinctBy { it.id },
                    busy = false, hasMore = group && matches.size == 25 && matches.lastOrNull()?.id != before) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                mutable.update { it.copy(busy = false, error = "消息搜索失败，请重试。", failedOnMore = more) }
            }
        }
    }

    fun context(id: String) {
        loadingContext?.cancel()
        mutable.update { it.copy(contextId = id, contextRows = emptyList(), contextBusy = true, contextError = null) }
        loadingContext = viewModelScope.launch {
            try {
                val r = if (group) api.searchRoomHistory(conversation, "", "", "all", null, id, 16)
                    else api.searchDirectHistory(conversation, "", id, 16)
                val items = r.body()?.takeIf { r.isSuccessful } ?: error("Context unavailable")
                mutable.update { it.copy(contextRows = items.sortedBy { item -> item.sequence }, contextBusy = false) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(contextBusy = false, contextError = "未能加载上下文，请重试。") } }
        }
    }

    fun closeContext() {
        loadingContext?.cancel()
        mutable.update { it.copy(contextId = null, contextRows = emptyList(), contextBusy = false, contextError = null) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySearchScreen(onBackClick: () -> Unit, vm: HistorySearchViewModel = hiltViewModel()) {
    val state by vm.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var sender by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("all") }
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    val canSearch = query.isNotBlank() || (vm.group && (sender.isNotBlank() || kind != "all"))

    fun submit() {
        if (!canSearch) return
        focus.clearFocus()
        vm.search(HistoryQuery(query, sender, kind))
    }

    LaunchedEffect(state.query) { list.scrollToItem(0) }
    ToolboxPageScaffold(title = "查找聊天记录", subtitle = if (vm.group) "只搜索当前群聊" else "只搜索当前私聊", onBackClick = onBackClick) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSearchField(query, { query = it.take(50) }, hint = "关键词",
                    modifier = Modifier.weight(1f), onSearch = { submit() })
                Button(enabled = canSearch && !state.busy, onClick = { submit() }) { Text("搜索") }
            }
            if (vm.group) {
                OutlinedTextField(sender, { sender = it.take(64) }, label = { Text("发送人（可选）") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all" to "全部", "image" to "图片", "link" to "链接").forEach { (value, label) ->
                        FilterChip(selected = kind == value, onClick = { kind = value }, label = { Text(label) })
                    }
                }
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let { message ->
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                TextButton(enabled = !state.busy, onClick = { state.query?.let { vm.search(it, state.failedOnMore) } }) { Text("重试") }
            }
        }
        if (state.rows.isEmpty() && state.error == null && !state.busy) {
            Text(if (state.query == null) "输入关键词后开始搜索。" else "没有找到匹配的消息。",
                Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        }
        LazyColumn(state = list, modifier = Modifier.weight(1f).navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.rows, key = { it.id }) { hit ->
                Surface(onClick = { vm.context(hit.id) }, shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.animateItem(fadeInSpec = tween(135), fadeOutSpec = null, placementSpec = tween(185))) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SearchHit(hit)
                    }
                }
            }
            if (state.hasMore) item(key = "older") {
                TextButton(enabled = !state.busy, onClick = { state.query?.let { vm.search(it, true) } }) { Text("查找更早消息") }
            }
        }
    }
    state.contextId?.let { match ->
        GlassBottomSheet(onDismissRequest = vm::closeContext) {
            Text("消息上下文", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleMedium)
            if (state.contextBusy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            state.contextError?.let {
                Text(it, Modifier.padding(horizontal = 20.dp))
                TextButton(onClick = { vm.context(match) }, modifier = Modifier.padding(start = 12.dp)) { Text("重试") }
            }
            if (!state.contextBusy && state.contextError == null && state.contextRows.isEmpty()) {
                Text("这条消息已不存在或不可见。", Modifier.padding(20.dp))
            }
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.contextRows, key = { it.id }) { hit ->
                    Surface(color = if (hit.id == match) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.animateItem(fadeInSpec = tween(135), fadeOutSpec = null, placementSpec = tween(185))) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { SearchHit(hit) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchHit(hit: ChatHistoryHit) {
    Text(hit.nickname.ifBlank { hit.username.ifBlank { "群成员" } } + " · " + runCatching { OffsetDateTime.parse(hit.createdAt).atZoneSameInstant(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("MM-dd HH:mm")) }.getOrElse { hit.createdAt.take(16).replace('T', ' ') },
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    Text(hit.displayPreview(), style = MaterialTheme.typography.bodyMedium, maxLines = 5, overflow = TextOverflow.Ellipsis)
}
