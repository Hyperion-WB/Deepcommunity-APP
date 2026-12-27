package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.compose.animation.core.tween
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassSearchField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.model.ChatHistoryHit
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository
import top.deepcommunity.app.data.repository.ChatRepository
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold
import javax.inject.Inject
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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
) {
    // Membership and transport errors currently share one repository failure.
    // Clear potentially no-longer-authorized rows and retry from page one,
    // rather than attempting pagination with a cursor that we just discarded.
    internal fun groupSearchFailure(message: String): HistorySearchState = copy(
        rows = emptyList(), busy = false, error = message,
        failedOnMore = false, hasMore = false,
        contextId = null, contextRows = emptyList(), contextBusy = false, contextError = null
    )
}

@HiltViewModel
class HistorySearchViewModel @Inject constructor(
    private val api: ChatApi,
    private val rooms: ChatRepository,
    private val tokens: TokenManager,
    private val auth: AuthRepository,
    saved: SavedStateHandle
) : ViewModel() {
    private val conversation = checkNotNull(saved.get<String>("conversation"))
    val group = saved.get<Boolean>("group") ?: false
    private val mutable = MutableStateFlow(HistorySearchState())
    val state = mutable.asStateFlow()
    private var searching: Job? = null
    private var loadingContext: Job? = null
    internal val generation = tokens.chatSessionGeneration
    private val originalGeneration = generation.value
    private val originalOwner = auth.getSavedUser()?.id

    internal fun groupSearchSessionCurrent() = tokens.isLoggedIn.value &&
        generation.value == originalGeneration && originalOwner != null && auth.getSavedUser()?.id == originalOwner

    init {
        if (group) viewModelScope.launch {
            generation.collect {
                if (!groupSearchSessionCurrent()) {
                    searching?.cancel()
                    loadingContext?.cancel()
                    mutable.value = HistorySearchState()
                }
            }
        }
    }

    private fun groupBearer(): String {
        check(groupSearchSessionCurrent())
        return "Bearer " + (tokens.getAccessToken()?.takeIf(String::isNotBlank) ?: error("Session unavailable"))
    }

    fun search(query: HistoryQuery, more: Boolean = false) {
        if (group && !groupSearchSessionCurrent()) return
        val clean = query.normalized(group) ?: return
        val previous = mutable.value
        if (more && (!group || previous.busy || !previous.hasMore || previous.query != clean)) return
        val before = if (more) previous.rows.lastOrNull()?.id ?: return else null
        searching?.cancel()
        mutable.update { s -> s.copy(query = clean, rows = if (more || s.query == clean) s.rows else emptyList(),
            busy = true, error = null, failedOnMore = false, hasMore = more && s.hasMore) }
        searching = viewModelScope.launch {
            try {
                val matches = if (group) rooms.searchMemberRoom(
                    groupBearer(), conversation, clean.text, clean.sender, clean.kind, before, null, 25,
                    dayFrom = clean.dayFrom, dayUntil = clean.dayUntil, current = ::groupSearchSessionCurrent,
                ) else api.searchDirectHistory(conversation, clean.text, null, 50).let { result ->
                    result.body()?.takeIf { result.isSuccessful } ?: error("Unable to search")
                }
                currentCoroutineContext().ensureActive()
                if (group && !groupSearchSessionCurrent()) return@launch
                mutable.update { s -> s.copy(rows = ((if (more) s.rows else emptyList()) + matches).distinctBy { it.id },
                    busy = false, hasMore = group && matches.size == 25 && matches.lastOrNull()?.id != before) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                if (group) {
                    if (!groupSearchSessionCurrent()) {
                        mutable.value = HistorySearchState()
                        return@launch
                    }
                    loadingContext?.cancel()
                    mutable.update { it.groupSearchFailure("未能验证或读取当前群聊，请重试。") }
                } else {
                    mutable.update { it.copy(busy = false, error = "消息搜索失败，请重试。", failedOnMore = false) }
                }
            }
        }
    }

    fun context(id: String) {
        if (group && !groupSearchSessionCurrent()) return
        loadingContext?.cancel()
        mutable.update { it.copy(contextId = id, contextRows = emptyList(), contextBusy = true, contextError = null) }
        loadingContext = viewModelScope.launch {
            try {
                val items = if (group) rooms.searchMemberRoom(groupBearer(), conversation, "",
                    around = id, limit = 16, current = ::groupSearchSessionCurrent)
                    else api.searchDirectHistory(conversation, "", id, 16).let { r ->
                        r.body()?.takeIf { r.isSuccessful } ?: error("Context unavailable")
                    }
                currentCoroutineContext().ensureActive()
                if (group && !groupSearchSessionCurrent()) return@launch
                mutable.update { it.copy(contextRows = items.sortedBy { item -> item.sequence }, contextBusy = false) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                if (group && !groupSearchSessionCurrent()) {
                    mutable.value = HistorySearchState()
                    return@launch
                }
                mutable.update { it.copy(contextBusy = false, contextError = "未能加载上下文，请重试。") }
            }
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
    val generation by vm.generation.collectAsState()
    if (vm.group && !remember(generation) { vm.groupSearchSessionCurrent() }) {
        ToolboxPageScaffold(title = "查找群聊记录", onBackClick = onBackClick) {
            Text("当前账号已变化，请返回后重新打开群聊。", Modifier.padding(16.dp))
        }
        return
    }
    var query by rememberSaveable { mutableStateOf("") }
    var sender by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("all") }
    var dayFrom by rememberSaveable { mutableStateOf<String?>(null) }
    var dayUntil by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingDays by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    val filters = HistoryQuery(query, sender, kind, dayFrom, dayUntil)
    val canSearch = filters.normalized(vm.group) != null

    fun submit() {
        if (!canSearch) return
        focus.clearFocus()
        vm.search(filters)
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
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all" to "全部", "image" to "图片", "link" to "链接").forEach { (value, label) ->
                        FilterChip(selected = kind == value, onClick = { kind = value }, label = { Text(label) })
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val hasDates = dayFrom != null || dayUntil != null
                    FilterChip(selected = hasDates, onClick = {
                        focus.clearFocus()
                        pickingDays = true
                    }, label = { Text(when {
                        dayFrom != null && dayFrom == dayUntil -> dayFrom.orEmpty()
                        dayFrom != null && dayUntil != null -> "$dayFrom 至 $dayUntil"
                        dayFrom != null -> "$dayFrom 之后"
                        dayUntil != null -> "$dayUntil 之前"
                        else -> "日期不限"
                    }) })
                    if (hasDates) TextButton(onClick = { dayFrom = null; dayUntil = null }) { Text("清除日期") }
                }
            }
        }
        if (state.busy) GlassProgress(Modifier.fillMaxWidth())
        state.error?.let { message ->
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                TextButton(enabled = !state.busy, onClick = { state.query?.let { vm.search(it, state.failedOnMore) } }) { Text("重试") }
            }
        }
        if (state.rows.isEmpty() && state.error == null && !state.busy) {
            val prompt = when {
                state.query != null -> "没有找到匹配的消息。"
                vm.group -> "输入关键词，或选择发送人、类型或日期。"
                else -> "输入关键词后开始搜索。"
            }
            Text(prompt, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        }
        FeatheredLazyColumn(state = list, modifier = Modifier.weight(1f).navigationBarsPadding(),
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
    if (pickingDays && vm.group) {
        val dates = rememberDateRangePickerState(
            initialSelectedStartDateMillis = historyPickerMillis(dayFrom),
            initialSelectedEndDateMillis = historyPickerMillis(dayUntil)
        )
        DatePickerDialog(
            onDismissRequest = { pickingDays = false },
            confirmButton = {
                TextButton(enabled = dates.selectedStartDateMillis != null, onClick = {
                    dayFrom = pickedHistoryDay(dates.selectedStartDateMillis)
                    dayUntil = pickedHistoryDay(dates.selectedEndDateMillis ?: dates.selectedStartDateMillis)
                    pickingDays = false
                }) { Text("应用") }
            },
            dismissButton = { TextButton(onClick = { pickingDays = false }) { Text("取消") } }
        ) {
            DateRangePicker(
                state = dates,
                title = { Text("选择日期范围", Modifier.padding(start = 24.dp, top = 14.dp)) },
                modifier = Modifier.heightIn(max = 500.dp)
            )
        }
    }
    state.contextId?.let { match ->
        GlassBottomSheet(onDismissRequest = vm::closeContext) {
            Text("消息上下文", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleMedium)
            if (state.contextBusy) GlassProgress(Modifier.fillMaxWidth().padding(16.dp))
            state.contextError?.let {
                Text(it, Modifier.padding(horizontal = 20.dp))
                TextButton(onClick = { vm.context(match) }, modifier = Modifier.padding(start = 12.dp)) { Text("重试") }
            }
            if (!state.contextBusy && state.contextError == null && state.contextRows.isEmpty()) {
                Text("这条消息已不存在或不可见。", Modifier.padding(20.dp))
            }
            FeatheredLazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp), contentPadding = PaddingValues(16.dp),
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
    val raw = hit.displayPreview()
    val preview = remember(raw) { formatHistorySearchPreview(raw) }
    Text(preview, style = MaterialTheme.typography.bodyMedium, maxLines = 5, overflow = TextOverflow.Ellipsis)
}

/** Keep history rows as native jump targets. No links are clickable in excerpts. */
private val historyInline = Regex("""\*\*([^*\r\n]{1,160})\*\*|\*([^*\r\n]{1,160})\*|`([^`\r\n]{1,160})`|\[([^]\r\n]{1,160})]\(([^)\r\n]{1,512})\)""")

private fun formatHistorySearchPreview(value: String) = buildAnnotatedString {
    val source = value.take(1200)
    var cursor = 0
    historyInline.findAll(source).forEach { match ->
        append(source.substring(cursor, match.range.first))
        val bold = match.groups[1]?.value
        val italic = match.groups[2]?.value
        val code = match.groups[3]?.value
        val linkLabel = match.groups[4]?.value
        when {
            bold != null -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(bold) }
            italic != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italic) }
            code != null -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(code) }
            linkLabel != null -> append(linkLabel)
        }
        cursor = match.range.last + 1
    }
    append(source.substring(cursor))
}
