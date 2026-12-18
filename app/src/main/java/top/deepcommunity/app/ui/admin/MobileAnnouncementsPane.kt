package top.deepcommunity.app.ui.admin

import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.data.api.MobileAnnouncement
import top.deepcommunity.app.data.api.MobileAnnouncementWrite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileAnnouncementsPane(controller: MobileModerationController, mayWrite: Boolean, onDenied: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<MobileAnnouncement>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var generation by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf<Boolean?>(null) }
    var selected by remember { mutableStateOf<MobileAnnouncement?>(null) }
    var create by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<MobileAnnouncementWrite?>(null) }
    var confirmToggle by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("info") }

    LaunchedEffect(generation) {
        loading = true
        error = null
        try { items = controller.listAnnouncements() }
        catch (cancel: CancellationException) { throw cancel }
        catch (e: Exception) {
            if (e.isAuthorizationDenied()) onDenied() else error = e.mobileAdminMessage("公告未能加载。")
        } finally { loading = false }
    }

    fun act(work: suspend () -> Unit) {
        if (!mayWrite || busy || loading) return
        busy = true
        error = null
        scope.launch {
            try { work() }
            catch (cancel: CancellationException) { throw cancel }
            catch (e: Exception) {
                if (e.isAuthorizationDenied()) onDenied() else error = e.mobileAdminMessage("操作结果未能确认，请先刷新。")
            } finally { busy = false }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("公告管理", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            AdminGlassAction(enabled = !loading && !busy, onClick = { generation++ }) { Text("刷新") }
            if (mayWrite) AdminGlassAction(enabled = !loading && !busy, onClick = {
                title = ""; body = ""; level = "info"; error = null; create = true
            }) { Text("新建公告") }
        }
        if (!mayWrite) MobileAdminHint("当前角色可以查看公告，不能更改发布状态。")
        if (loading) GlassProgress(Modifier.fillMaxWidth())
        notice?.let { MobileAdminHint(it, important = true) }
        if (selected == null && !create) error?.let { MobileAdminRetry(it) { generation++ } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "全部", true to "已上线", false to "未上线").forEach { (value, label) ->
                AdminGlassFilter(selected = filter == value, onClick = { filter = value }, label = { Text(label) })
            }
        }
        val visible = remember(items, filter) { items.orEmpty().filter { filter == null || it.active == filter } }
        FeatheredLazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)) {
            if (!loading && items != null && visible.isEmpty()) item("empty") { MobileAdminHint("没有符合条件的公告。") }
            items(visible, key = { it.id }) { ann ->
                val label = if (ann.active) "已上线" else "未上线"
                MobileAdminListRow(ann.title.ifBlank { ann.content.take(52) },
                    listOfNotNull(label, announcementLevelName(ann.level), adminDisplayTime(ann.at)).joinToString(" · ")) {
                    error = null; confirmToggle = false; selected = ann
                }
            }
        }
    }

    val current = selected
    if (current != null || create) {
        GlassBottomSheet(onDismissRequest = { if (!busy) { selected = null; create = false; pending = null } }) {
            Column(Modifier.fillMaxWidth().fillMaxHeight(.80f).navigationBarsPadding().imePadding()
                .padding(horizontal = 18.dp, vertical = 7.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (create) "新建全站公告" else "公告详情", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    AdminGlassAction(enabled = !busy, onClick = { selected = null; create = false; pending = null }) { Text("关闭") }
                }
                if (busy) GlassProgress(Modifier.fillMaxWidth())
                error?.let { message -> Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                FeatheredLazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (create) {
                        val proposal = pending
                        if (proposal == null) {
                            item("title") {
                                OutlinedTextField(title, { input ->
                                    if (input.codePointCount(0, input.length) <= TITLE_LIMIT) title = input
                                }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text("公告标题") })
                            }
                            item("body") {
                                OutlinedTextField(body, { if (it.length <= ANNOUNCEMENT_BODY_LIMIT) body = it }, Modifier.fillMaxWidth(),
                                    enabled = !busy, minLines = 3, maxLines = 8, label = { Text("公告正文") })
                            }
                            item("level") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("info", "update", "warning").forEach {
                                        AdminGlassFilter(selected = level == it, onClick = { level = it }, label = { Text(announcementLevelName(it)) })
                                    }
                                }
                            }
                            item("actions") {
                                Row {
                                    listOf(false to "预览草稿", true to "预览发布").forEach { (active, label) ->
                                        AdminGlassAction(enabled = mayWrite && !busy && (title.isNotBlank() || body.isNotBlank()),
                                            onClick = { pending = MobileAnnouncementWrite(title.trim(), body.trim(), level, active); error = null }) {
                                            Text(label)
                                        }
                                    }
                                }
                            }
                        } else {
                            item("preview-head") {
                                MobileAdminHint(if (proposal.active) "确认后将向全站用户发布。" else "确认后保存为未上线公告，公众不可见。")
                            }
                            item("preview") {
                                if (proposal.title.isNotBlank()) Text(proposal.title, style = MaterialTheme.typography.titleMedium)
                                if (proposal.content.isNotBlank()) Text(proposal.content)
                                MobileAdminHint(announcementLevelName(proposal.level))
                            }
                            item("save") {
                                Row {
                                    AdminGlassAction(enabled = !busy, onClick = { pending = null }) { Text("继续编辑") }
                                    AdminGlassAction(enabled = !busy && mayWrite, onClick = {
                                        act {
                                            val saved = controller.createAnnouncement(proposal)
                                            items = (listOf(saved) + items.orEmpty()).distinctBy { it.id }.take(50)
                                            notice = if (saved.active) "全站公告已发布。" else "已保存为未上线公告。"
                                            pending = null; create = false
                                        }
                                    }) { Text(if (proposal.active) "确认发布" else "确认保存") }
                                }
                            }
                        }
                    } else if (current != null) {
                        item("announcement") {
                            if (current.title.isNotBlank()) Text(current.title, style = MaterialTheme.typography.titleMedium)
                            MobileAdminHint(if (current.active) "已上线" else "未上线")
                            Text(current.content)
                        }
                        if (mayWrite) item("toggle") {
                            if (confirmToggle) {
                                MobileAdminHint(if (current.active) "确认后不再向全站用户展示此公告。" else "确认后此公告将对全站用户可见。")
                                Row {
                                    AdminGlassAction(enabled = !busy, onClick = { confirmToggle = false }) { Text("取消") }
                                    AdminGlassAction(enabled = !busy, onClick = {
                                        act {
                                            val active = controller.toggleAnnouncement(current.id, current.active)
                                            val updated = current.copy(active = active)
                                            items = items?.map { if (it.id == current.id) updated else it }
                                            selected = updated
                                            confirmToggle = false
                                            notice = if (active) "公告已上线。" else "公告已下线。"
                                        }
                                    }) { Text(if (current.active) "确认下线" else "确认上线") }
                                }
                            } else {
                                AdminGlassAction(enabled = !busy, onClick = { confirmToggle = true; error = null }) {
                                    Text(if (current.active) "下线公告" else "上线公告")
                                }
                            }
                        }
                    }
                    item("footer") { Text("", Modifier.padding(bottom = 12.dp)) }
                }
            }
        }
    }
}
