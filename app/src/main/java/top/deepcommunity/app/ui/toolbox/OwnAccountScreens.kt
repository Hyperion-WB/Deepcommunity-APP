package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.GlassProgress
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.notification.BackgroundGroupChecks
import top.deepcommunity.app.core.notification.DeepNotificationHelper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.semantics.contentDescription
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.data.api.AuthApi
import top.deepcommunity.app.data.api.UserApi
import top.deepcommunity.app.data.model.OwnReport
import top.deepcommunity.app.data.model.UserNoticePreferences
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class PreferencesState(
    val saved: UserNoticePreferences? = null,
    val current: UserNoticePreferences? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class NoticePreferencesViewModel @Inject constructor(
    private val auth: AuthApi,
    private val users: UserApi
) : ViewModel() {
    private val mutable = MutableStateFlow(PreferencesState(busy = true))
    val state = mutable.asStateFlow()

    init { load(initial = true) }

    fun load(initial: Boolean = false) {
        if (mutable.value.busy && !initial) return
        mutable.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val reply = auth.getCurrentUser()
                val user = reply.body()?.takeIf { reply.isSuccessful } ?: error("Profile unavailable")
                val prefs = user.notificationPrefs ?: UserNoticePreferences()
                mutable.value = PreferencesState(saved = prefs, current = prefs)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(busy = false, error = "通知偏好未能加载，请重试。") } }
        }
    }

    fun edit(transform: (UserNoticePreferences) -> UserNoticePreferences) {
        mutable.update { old ->
            val value = old.current
            if (old.busy || value == null) old else old.copy(current = transform(value), error = null, message = null)
        }
    }

    fun save() {
        val state = mutable.value
        val prefs = state.current ?: return
        if (state.busy || prefs == state.saved || !prefs.canSave()) return
        mutable.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val reply = users.updateNoticePreferences(prefs)
                val value = reply.body()?.takeIf { reply.isSuccessful } ?: error("Save failed")
                mutable.value = PreferencesState(saved = value, current = value, message = "已保存，网页端也会同步。")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(busy = false, error = "保存失败，改动仍在，可重试。") } }
        }
    }
}

private data class NoticeTimeChoice(val value: String, val start: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoticePreferencesScreen(onBackClick: () -> Unit, vm: NoticePreferencesViewModel = hiltViewModel()) {
    val ui by vm.state.collectAsState()
    val prefs = ui.current
    val context = LocalContext.current

    var timeChoice by remember { mutableStateOf<NoticeTimeChoice?>(null) }
    val owner = LocalLifecycleOwner.current
    var localBackground by remember(context) { mutableStateOf(BackgroundGroupChecks.enabled(context)) }
    var systemNotifications by remember(context) { mutableStateOf(DeepNotificationHelper.canNotify(context)) }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemNotifications = DeepNotificationHelper.canNotify(context)
                localBackground = BackgroundGroupChecks.enabled(context)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    timeChoice?.let { choice ->
        val parts = choice.value.split(':')
        val picker = rememberTimePickerState(
            initialHour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 22,
            initialMinute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0,
            is24Hour = true
        )
        GlassAlertDialog(
            onDismissRequest = { timeChoice = null },
            title = { Text(if (choice.start) "静音开始时间" else "静音结束时间") },
            text = { TimeInput(picker, modifier = Modifier.fillMaxWidth()) },
            dismissButton = { TextButton(onClick = { timeChoice = null }) { Text("取消") } },
            confirmButton = {
                TextButton(onClick = {
                    val time = String.format(Locale.ROOT, "%02d:%02d", picker.hour, picker.minute)
                    vm.edit { if (choice.start) it.copy(start = time) else it.copy(end = time) }
                    timeChoice = null
                }) { Text("确定") }
            }
        )
    }

    ToolboxPageScaffold(title = "通知偏好", subtitle = "网页偏好同步 · 后台补查仅此设备", onBackClick = onBackClick) {
        if (prefs == null) {
            if (ui.busy) ToolboxLoadingBox()
            else Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ui.error ?: "暂无通知偏好")
                TextButton(onClick = { vm.load() }) { Text("重试") }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp)) {
                Text("关掉提醒不会删除收件箱里的消息。", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        NoticeSwitch("评论与回复", prefs.replies, !ui.busy) { v -> vm.edit { it.copy(replies = v) } }
                        NoticeSwitch("@ 提及", prefs.mentions, !ui.busy) { v -> vm.edit { it.copy(mentions = v) } }
                        NoticeSwitch("群公告提醒", prefs.announcements, !ui.busy) { v -> vm.edit { it.copy(announcements = v) } }
                        NoticeSwitch("菜园提醒", prefs.farm, !ui.busy) { v -> vm.edit { it.copy(farm = v) } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        NoticeSwitch("定时静音（北京时间）", prefs.quiet, !ui.busy) { v -> vm.edit { it.copy(quiet = v) } }
                        AnimatedVisibility(
                            visible = prefs.quiet,
                            enter = expandVertically(tween(190), expandFrom = Alignment.Top) + fadeIn(tween(140)),
                            exit = shrinkVertically(tween(150), shrinkTowards = Alignment.Top) + fadeOut(tween(90))
                        ) {
                            Column(Modifier.padding(bottom = 12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(modifier = Modifier.weight(1f), contentPadding = PaddingValues(8.dp),
                                        enabled = prefs.quiet && !ui.busy,
                                        onClick = { timeChoice = NoticeTimeChoice(prefs.start, true) }
                                    ) { Text("开始 " + prefs.start) }
                                    OutlinedButton(modifier = Modifier.weight(1f), contentPadding = PaddingValues(8.dp),
                                        enabled = prefs.quiet && !ui.busy,
                                        onClick = { timeChoice = NoticeTimeChoice(prefs.end, false) }
                                    ) { Text("结束 " + prefs.end) }
                                }
                                Text("可跨午夜，聊天的未读数会保留。", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassBox(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NoticeSwitch("后台补查群聊通知", localBackground, systemNotifications || localBackground) { value ->
                            BackgroundGroupChecks.setEnabled(context, value)
                            localBackground = BackgroundGroupChecks.enabled(context)
                        }
                        Text("系统有空时合并补查，可能延迟，不显示消息内容。此设置只在当前设备生效。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!systemNotifications) TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("打开系统通知设置") }
                    }
                }
                Spacer(Modifier.height(16.dp))
                val message = if (!prefs.canSave()) "开始与结束时间不能相同。" else ui.error ?: ui.message
                if (message != null) Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (!prefs.canSave() || ui.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                Button(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !ui.busy && prefs.canSave() && prefs != ui.saved, onClick = vm::save) {
                    Text(if (ui.busy) "保存中…" else "保存偏好")
                }
            }
        }
    }
}

@Composable
private fun NoticeSwitch(title: String, value: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        GlassSwitch(checked = value, enabled = enabled, onCheckedChange = onChange,
            modifier = Modifier.semantics { contentDescription = title })
    }
    HorizontalDivider()
}

data class OwnReportsState(
    val entries: List<OwnReport> = emptyList(),
    val page: Int = 1,
    val busy: Boolean = true,
    val hasNext: Boolean = false,
    val error: String? = null,
    val retryPage: Int = 1
)

@HiltViewModel
class OwnReportsViewModel @Inject constructor(private val users: UserApi) : ViewModel() {
    private val mutable = MutableStateFlow(OwnReportsState())
    val state = mutable.asStateFlow()
    init { load(1, initial = true) }

    fun load(page: Int, initial: Boolean = false) {
        if (page < 1 || (mutable.value.busy && !initial)) return
        mutable.update { it.copy(busy = true, error = null, retryPage = page) }
        viewModelScope.launch {
            try {
                val response = users.getOwnReports(page, 20)
                val entries = response.body()?.takeIf { response.isSuccessful } ?: error("Reports unavailable")
                mutable.update { old ->
                    if (entries.isEmpty() && page > old.page) old.copy(hasNext = false, busy = false)
                    else OwnReportsState(entries.distinctBy { it.id }, page, busy = false, hasNext = entries.size == 20)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(busy = false, error = "举报记录未能加载，请重试。") } }
        }
    }
}

private fun reportTime(raw: String): String = runCatching {
    OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
}.getOrElse { raw.replace('T', ' ').take(16) }

@Composable
fun OwnReportsScreen(onBackClick: () -> Unit, openPost: (String) -> Unit, vm: OwnReportsViewModel = hiltViewModel()) {
    val ui by vm.state.collectAsState()
    val list = rememberLazyListState()
    LaunchedEffect(ui.page) { list.scrollToItem(0) }
    ToolboxPageScaffold(title = "我的举报", subtitle = "仅显示你提交的记录", onBackClick = onBackClick,
        onRefreshClick = { vm.load(ui.page) }) {
        if (ui.busy) GlassProgress(Modifier.fillMaxWidth())
        ui.error?.let { problem ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(problem, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { vm.load(ui.retryPage) }, enabled = !ui.busy) { Text("重试") }
            }
        }
        if (!ui.busy && ui.entries.isEmpty() && ui.page == 1 && ui.error == null) ToolboxEmptyBox("你还没有提交过举报")
        LazyColumn(state = list, modifier = Modifier.weight(1f).navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ui.entries, key = { it.id }) { entry ->
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(entry.reason, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Text(entry.statusLabel, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        }
                        val kind = when (entry.targetType) { "post" -> "帖子"; "comment" -> "评论"; "user" -> "用户"; else -> "社区内容" }
                        Text("$kind · 提交于 ${reportTime(entry.createdAt)}", style = MaterialTheme.typography.bodySmall)
                        if (entry.description.isNotBlank()) Text(entry.description, style = MaterialTheme.typography.bodyMedium)
                        if (entry.resolution.isNotBlank()) Text("处理说明：${entry.resolution}", style = MaterialTheme.typography.bodyMedium)
                        entry.handledAt?.let { Text("处理于 ${reportTime(it)}", style = MaterialTheme.typography.bodySmall) }
                        if (entry.targetType == "post" && entry.targetId.isNotBlank()) {
                            TextButton(onClick = { openPost(entry.targetId) }) { Text("查看帖子") }
                        }
                    }
                }
            }
            if (ui.page > 1 || ui.hasNext) item(key = "page-controls") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = !ui.busy && ui.page > 1, onClick = { vm.load(ui.page - 1) }) { Text("上一页") }
                    Text("第 ${ui.page} 页")
                    TextButton(enabled = !ui.busy && ui.hasNext, onClick = { vm.load(ui.page + 1) }) { Text("下一页") }
                }
            }
        }
    }
}
