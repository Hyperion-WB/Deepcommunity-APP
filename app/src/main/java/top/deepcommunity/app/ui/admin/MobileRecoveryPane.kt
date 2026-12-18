package top.deepcommunity.app.ui.admin

import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import top.deepcommunity.app.data.api.RecoverableAccount
import top.deepcommunity.app.data.api.RestoreCounts

private data class RecoveryRead(val status: RecoveryAccountStatus, val search: String = "", val page: Int = 0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileRecoveryPane(controller: MobileModerationController, onDenied: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var request by remember { mutableStateOf(RecoveryRead(RecoveryAccountStatus.Deleting)) }
    var shown by remember { mutableStateOf<RecoveryRead?>(null) }
    var rows by remember { mutableStateOf<List<RecoverableAccount>?>(null) }
    var fetchSeq by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var hasMore by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<RecoverableAccount?>(null) }
    var preview by remember { mutableStateOf<RestoreCounts?>(null) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var previewNotice by remember { mutableStateOf<String?>(null) }
    var previewSeq by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(request, fetchSeq) {
        loading = true
        error = null
        try {
            val result = controller.recoveryAccounts(request.status, request.search, request.page)
            rows = result.distinctBy { it.id }.filter { it.status == request.status.wire }
            hasMore = result.size == MOBILE_ADMIN_PAGE
            shown = request
        } catch (cancel: CancellationException) { throw cancel }
        catch (e: Exception) {
            if (e.isAuthorizationDenied()) onDenied() else error = e.mobileAdminMessage("账号列表未能加载。")
        } finally { loading = false }
    }

    LaunchedEffect(target?.id, previewSeq) {
        val current = target ?: return@LaunchedEffect
        preview = null
        previewError = null
        previewNotice = null
        busy = true
        try { preview = controller.previewRestore(current.id) }
        catch (cancel: CancellationException) { throw cancel }
        catch (e: Exception) {
            if (e.isAuthorizationDenied()) onDenied() else previewError = e.mobileAdminMessage("未能预览恢复影响。")
        } finally { busy = false }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        MobileAdminHint("仅显示可进入恢复流程的账号。确认前先核对帖子去向。")
        note?.let { MobileAdminHint(it, important = true) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecoveryAccountStatus.entries.forEach { kind ->
                AdminGlassFilter(selected = request.status == kind, onClick = {
                    request = RecoveryRead(kind, query.trim())
                }, label = { Text(kind.label) })
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it.take(64) }, Modifier.weight(1f), singleLine = true, label = { Text("搜索用户名或昵称") })
            AdminGlassAction(enabled = !loading, onClick = {
                request = RecoveryRead(request.status, query.trim())
                fetchSeq++
            }) { Text("查询") }
        }
        if (loading) GlassProgress(Modifier.fillMaxWidth())
        error?.let { MobileAdminRetry(it) { fetchSeq++ } }
        if (shown != null && shown != request && error != null) MobileAdminHint("下方是上一批结果，请刷新后再操作。")
        FeatheredLazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 18.dp)) {
            if (!loading && shown == request && rows?.isEmpty() == true) item("empty") { MobileAdminHint("当前条件下没有可恢复的账号。") }
            items(rows.orEmpty(), key = { it.id }) { person ->
                val subtitle = listOfNotNull("@${person.username}",
                    adminDisplayTime(person.purgeAfter)?.let { "缓冲期至 $it" }).joinToString(" · ")
                MobileAdminListRow(person.nickname?.takeIf(String::isNotBlank) ?: person.username, subtitle,
                    if (loading || shown != request) null else ({
                        note = null; preview = null; previewError = null; previewNotice = null; target = person
                    }))
            }
            if (shown == request && (request.page > 0 || hasMore)) item("pagination") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AdminGlassAction(onClick = { request = request.copy(page = request.page - 1) }, enabled = !loading && request.page > 0) { Text("上一页") }
                    MobileAdminHint("第 ${request.page + 1} 页")
                    AdminGlassAction(onClick = { request = request.copy(page = request.page + 1) }, enabled = !loading && hasMore) { Text("下一页") }
                }
            }
        }
    }

    val current = target ?: return
    GlassBottomSheet(onDismissRequest = { if (!busy) target = null }) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.66f).navigationBarsPadding().padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("恢复 @${current.username}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 2)
                AdminGlassAction(enabled = !busy, onClick = { target = null }) { Text("关闭") }
            }
            if (busy) GlassProgress(Modifier.fillMaxWidth())
            FeatheredLazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 15.dp)) {
                previewError?.let { item("error") { MobileAdminRetry(it, "重读预览") { if (!busy) previewSeq++ } } }
                previewNotice?.let { item("change") { MobileAdminHint(it, important = true) } }
                preview?.let { expected ->
                    item("counts") {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            MobileAdminHint("以下为服务器预览，确认前会再核对一次。")
                            Text("恢复公开：${expected.published} 篇")
                            Text("保留原定发布时间：${expected.scheduled} 篇")
                            Text("转成草稿：${expected.draft} 篇")
                            MobileAdminHint("已过期或无法核实的定时帖转成草稿，不会被提前公开或自动补发。")
                        }
                    }
                    item("confirm") {
                        AdminGlassAction(enabled = !busy && previewError == null, onClick = {
                            if (busy) return@AdminGlassAction
                            busy = true
                            scope.launch {
                                try {
                                    when (val result = controller.confirmRestore(current.id, expected)) {
                                        is RestoreDecision.Changed -> {
                                            preview = result.counts
                                            previewNotice = "帖子去向有变化，未执行恢复。请根据更新后的预览重新确认。"
                                        }
                                        is RestoreDecision.Restored -> {
                                            note = "@${current.username} 已恢复。公开 ${result.counts.published} 篇，保留定时 ${result.counts.scheduled} 篇，转草稿 ${result.counts.draft} 篇。"
                                            rows = rows?.filterNot { it.id == current.id }
                                            target = null
                                            fetchSeq++
                                        }
                                    }
                                } catch (cancel: CancellationException) { throw cancel }
                                catch (e: Exception) {
                                    if (e.isAuthorizationDenied()) onDenied()
                                    else previewError = e.mobileAdminMessage("恢复结果未能确认，请重新读取预览。")
                                } finally { busy = false }
                            }
                        }) { Text("确认恢复账号") }
                    }
                }
            }
        }
    }
}
