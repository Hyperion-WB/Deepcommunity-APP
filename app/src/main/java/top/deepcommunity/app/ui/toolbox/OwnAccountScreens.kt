package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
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
import top.deepcommunity.app.core.notification.NoticePreviewPreference
import top.deepcommunity.app.core.notification.LiveUpdateSettings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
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
    var detailedPreview by remember(context) { mutableStateOf(NoticePreviewPreference.enabled(context)) }
    var liveEnabled by remember(context) { mutableStateOf(LiveUpdateSettings.enabled(context)) }
    var liveDiagnostic by remember(context) { mutableStateOf(LiveUpdateSettings.diagnostics(context)) }
    var systemNotifications by remember(context) { mutableStateOf(DeepNotificationHelper.canNotify(context)) }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemNotifications = DeepNotificationHelper.canNotify(context)
                localBackground = BackgroundGroupChecks.enabled(context)
                detailedPreview = NoticePreviewPreference.enabled(context)
                LiveUpdateSettings.onResume(context)
                liveEnabled = LiveUpdateSettings.enabled(context)
                liveDiagnostic = LiveUpdateSettings.diagnostics(context)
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
            text = {
                val colors = MaterialTheme.colorScheme
                TimeInput(
                    picker, modifier = Modifier.fillMaxWidth(),
                    colors = TimePickerDefaults.colors(
                        timeSelectorSelectedContainerColor = colors.primaryContainer,
                        timeSelectorSelectedContentColor = colors.onPrimaryContainer,
                        timeSelectorUnselectedContainerColor = colors.surfaceContainerHigh,
                        timeSelectorUnselectedContentColor = colors.onSurface
                    )
                )
            },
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

    var confirmExit by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var exitAfterSave by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val dirty = prefs != ui.saved
    androidx.compose.runtime.LaunchedEffect(exitAfterSave, ui.busy, dirty, ui.error) {
        if (exitAfterSave && !ui.busy) {
            exitAfterSave = false
            if (!dirty && ui.error == null) onBackClick()
        }
    }
    val leave: () -> Unit = {
        if (!dirty) onBackClick() else if (!ui.busy) confirmExit = true
    }
    androidx.activity.compose.BackHandler(dirty && timeChoice == null, onBack = leave)
    if (dirty && confirmExit) GlassAlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text("放弃未保存的通知偏好？") },
        text = {
            Column {
                Text(ui.error ?: "返回后将丢失本次修改。")
                TextButton(enabled = !ui.busy && prefs?.canSave() == true, onClick = {
                    confirmExit = false
                    vm.save()
                    exitAfterSave = true
                }) { Text("保存并返回") }
            }
        },
        dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("继续编辑") } },
        confirmButton = { TextButton(onClick = onBackClick) { Text("放弃修改") } }
    )
    ToolboxPageScaffold(title = "通知偏好", subtitle = "提醒与静音", onBackClick = leave) {
        if (prefs == null && ui.busy) {
            ToolboxLoadingBox()
        } else {
            val scroll = rememberScrollState()
            Column(
                Modifier.fillMaxSize().navigationBarsPadding().featheredVerticalScroll(scroll).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NoticePanel(Icons.Outlined.PhoneAndroid, "系统实况通知", "仅此设备 · Android 标准") {
                        NoticeSwitch("跟踪自己的画图任务", liveEnabled, true) { value ->
                            LiveUpdateSettings.setEnabled(context, value)
                            liveEnabled = LiveUpdateSettings.enabled(context)
                            liveDiagnostic = LiveUpdateSettings.diagnostics(context)
                        }
                        NoticeFootnote("仅跟踪最近一次自己发起的画图任务，状态来自服务端，完成或取消后自动关闭。普通聊天不触发。")
                        NoticeDivider()
                        val capability = when {
                            !liveDiagnostic.notificationsAllowed -> "系统通知未允许"
                            !liveDiagnostic.versionSupported -> "当前版本仅支持普通任务通知"
                            !liveDiagnostic.promotionAllowed -> "系统未允许实况提升，将使用普通通知"
                            liveDiagnostic.taskActive && liveDiagnostic.actuallyPromoted -> "系统已标记当前任务为实况通知"
                            liveDiagnostic.taskActive -> "当前任务以普通通知呈现"
                            else -> "系统允许实况，等待真实任务验证"
                        }
                        Text(capability, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurface)
                        NoticeFootnote("状态栏、锁屏及流体云的实际呈现由系统和设备决定。")
                        DeepButton(
                            text = if (liveDiagnostic.versionSupported) "管理系统实况权限" else "管理系统通知权限",
                            onClick = { LiveUpdateSettings.openSystemSettings(context) },
                            isPrimary = false
                        )
                        TextButton(onClick = { liveDiagnostic = LiveUpdateSettings.diagnostics(context) }) {
                            Text("刷新系统状态")
                        }
                    }
                    if (prefs == null) {
                        NoticePanel(Icons.Outlined.NotificationsNone, "通知偏好未加载") {
                            Text(ui.error ?: "暂无通知偏好", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            DeepButton("重试", onClick = { vm.load() }, isPrimary = false)
                            Spacer(Modifier.height(8.dp))
                        }
                    } else {
                        NoticePanel(Icons.Outlined.NotificationsNone, "通知类型", "网页与 App 同步") {
                            NoticeSwitch("评论与回复", prefs.replies, !ui.busy) { v -> vm.edit { it.copy(replies = v) } }
                            NoticeDivider()
                            NoticeSwitch("@ 提及", prefs.mentions, !ui.busy) { v -> vm.edit { it.copy(mentions = v) } }
                            NoticeDivider()
                            NoticeSwitch("群公告提醒", prefs.announcements, !ui.busy) { v -> vm.edit { it.copy(announcements = v) } }
                            NoticeDivider()
                            NoticeSwitch("菜园提醒", prefs.farm, !ui.busy) { v -> vm.edit { it.copy(farm = v) } }
                            NoticeFootnote("关掉提醒不会删除收件箱里的消息。")
                        }
                        NoticePanel(Icons.Outlined.NotificationsOff, "定时静音", "北京时间 · 网页与 App 同步") {
                            NoticeSwitch("定时静音（北京时间）", prefs.quiet, !ui.busy) { v -> vm.edit { it.copy(quiet = v) } }
                            AnimatedVisibility(
                                visible = prefs.quiet,
                                enter = expandVertically(tween(190), expandFrom = Alignment.Top) + fadeIn(tween(140)),
                                exit = shrinkVertically(tween(150), shrinkTowards = Alignment.Top) + fadeOut(tween(90))
                            ) {
                                Column {
                                    NoticeTimeActions(prefs.start, prefs.end, enabled = prefs.quiet && !ui.busy,
                                        onStart = { timeChoice = NoticeTimeChoice(prefs.start, true) },
                                        onEnd = { timeChoice = NoticeTimeChoice(prefs.end, false) })
                                    NoticeFootnote("可跨午夜，聊天的未读数会保留。")
                                }
                            }
                        }
                        NoticePanel(Icons.Outlined.PhoneAndroid, "系统与后台", "仅此设备") {
                            NoticeSwitch("详细消息预览", detailedPreview, true) { value ->
                                NoticePreviewPreference.setEnabled(context, value)
                                detailedPreview = NoticePreviewPreference.enabled(context)
                            }
                            NoticeFootnote("解锁后显示昵称、群名与消息摘要；锁屏默认只显示未读数。系统通知历史可能保留已显示的内容。")
                            NoticeDivider()
                            NoticeSwitch("后台补查群聊通知", localBackground, systemNotifications || localBackground) { value ->
                                BackgroundGroupChecks.setEnabled(context, value)
                                localBackground = BackgroundGroupChecks.enabled(context)
                            }
                            NoticeFootnote("系统有空时合并补查，可能延迟；仅能确认未读数时不显示消息内容。")
                            if (!systemNotifications) {
                                Text("系统通知已关闭", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.height(8.dp))
                                DeepButton(
                                    text = "打开系统通知设置",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                                        }
                                    },
                                    isPrimary = false
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        val message = if (!prefs.canSave()) "开始与结束时间不能相同。" else ui.error ?: ui.message
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (message != null) Text(message,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (!prefs.canSave() || ui.error != null) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface)
                            DeepButton(
                                text = "保存偏好", onClick = vm::save,
                                enabled = prefs.canSave() && prefs != ui.saved,
                                isLoading = ui.busy
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticePanel(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    GlassBox(modifier = Modifier.fillMaxWidth(), shape = DeepCorners.Card, borderWidth = .8.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassBox(
                    modifier = Modifier.size(34.dp), shape = DeepCorners.Media,
                    backgroundColor = colors.primaryContainer.copy(alpha = .88f)
                ) {
                    Icon(icon, null, modifier = Modifier.align(Alignment.Center).size(18.dp),
                        tint = colors.onPrimaryContainer)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() }, color = colors.onSurface)
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                }
            }
            NoticeDivider()
            content()
        }
    }
}

@Composable
private fun NoticeTimeActions(
    start: String, end: String, enabled: Boolean, onStart: () -> Unit, onEnd: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val inline = noticeTimesInline(maxWidth.value, LocalDensity.current.fontScale)
        val from = "开始 · " + start
        val to = "结束 · " + end
        if (inline) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeepButton(from, onStart, Modifier.weight(1f), enabled = enabled, isPrimary = false, height = 48.dp)
                DeepButton(to, onEnd, Modifier.weight(1f), enabled = enabled, isPrimary = false, height = 48.dp)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DeepButton(from, onStart, enabled = enabled, isPrimary = false, height = 48.dp)
                DeepButton(to, onEnd, enabled = enabled, isPrimary = false, height = 48.dp)
            }
        }
    }
}

@Composable
private fun NoticeSwitch(title: String, value: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).padding(end = 12.dp, top = 4.dp, bottom = 4.dp).clearAndSetSemantics { },
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        GlassSwitch(checked = value, enabled = enabled, onCheckedChange = onChange,
            modifier = Modifier.semantics { contentDescription = title })
    }
}

@Composable
private fun NoticeDivider() {
    HorizontalDivider(color = DeepTheme.extended.border, thickness = .5.dp)
}

@Composable
private fun NoticeFootnote(text: String) {
    Text(text, modifier = Modifier.padding(top = 5.dp, bottom = 8.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        FeatheredLazyColumn(state = list, modifier = Modifier.weight(1f).navigationBarsPadding(),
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
