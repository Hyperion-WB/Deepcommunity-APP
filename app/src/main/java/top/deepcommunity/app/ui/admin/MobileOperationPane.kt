package top.deepcommunity.app.ui.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FilterList
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu
import top.deepcommunity.app.core.designsystem.component.GlassContextAction
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import top.deepcommunity.app.data.api.MobileOpsPage

@Composable
internal fun MobileOperationPane(controller: MobileModerationController, onDenied: () -> Unit) {
    var fields by remember { mutableStateOf(OpsFilter()) }
    var filter by remember { mutableStateOf(OpsFilter()) }
    var cursorChain by remember { mutableStateOf<List<Long?>>(listOf(null)) }
    var displayed by remember { mutableStateOf<MobileOpsPage?>(null) }
    var showingPage by remember { mutableIntStateOf(0) }
    var nonce by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var invalid by remember { mutableStateOf<String?>(null) }
    var invalidCursor by remember { mutableStateOf(false) }
    var filtersOpen by remember { mutableStateOf(false) }
    var actionsOpen by remember { mutableStateOf(false) }

    LaunchedEffect(filter, cursorChain, nonce) {
        loading = true
        error = null
        invalidCursor = false
        try {
            displayed = controller.operationLog(filter, cursorChain.last())
            showingPage = cursorChain.size
        } catch (cancel: CancellationException) { throw cancel }
        catch (e: Exception) {
            if (e.isAuthorizationDenied()) onDenied()
            else {
                invalidCursor = (e as? MobileAdminError)?.status == 409
                error = e.mobileAdminMessage("操作记录未能加载。")
            }
        } finally { loading = false }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("操作日志", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            AdminGlassAction(onClick = { filtersOpen = !filtersOpen; if (!filtersOpen) actionsOpen = false }) { Text(if (filtersOpen) "收起筛选" else "筛选") }
        }
        if (loading) GlassProgress(Modifier.fillMaxWidth())
        error?.let { message ->
            MobileAdminRetry(message, if (invalidCursor) "重回第一页" else "重试") {
                if (invalidCursor) cursorChain = listOf(null)
                nonce++
            }
        }
        val page = displayed
        FeatheredLazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp)) {
            item("filters") {
                AnimatedVisibility(filtersOpen, enter = expandVertically(tween(210)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(170)) + fadeOut(tween(110))) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val label = fields.action?.let { page?.labels?.get(it) } ?: "所有操作"
                        Box {
                            AdminGlassAction(onClick = { actionsOpen = true }) { Text("$label ▾") }
                            GlassContextMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }, title = "操作类型") {
                                val choices = listOf(null to "所有操作") + page?.labels.orEmpty().toList()
                                choices.forEach { (key, value) ->
                                    GlassContextAction(text = value, icon = {
                                        Icon(if (key == fields.action) Icons.Outlined.Check else Icons.Outlined.FilterList, null)
                                    }, onClick = { fields = fields.copy(action = key); actionsOpen = false })
                                }
                            }
                        }
                        OutlinedTextField(fields.operator, { fields = fields.copy(operator = it.take(64)); invalid = null },
                            Modifier.fillMaxWidth(), singleLine = true, label = { Text("操作者用户名") })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(fields.from, { fields = fields.copy(from = it.take(10)); invalid = null },
                                Modifier.weight(1f), singleLine = true, label = { Text("开始日期") }, placeholder = { Text("YYYY-MM-DD") })
                            OutlinedTextField(fields.until, { fields = fields.copy(until = it.take(10)); invalid = null },
                                Modifier.weight(1f), singleLine = true, label = { Text("结束日期") }, placeholder = { Text("YYYY-MM-DD") })
                        }
                        MobileAdminHint("日期与日志时间均按北京时间。")
                        invalid?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                        Row {
                            AdminGlassAction(enabled = !loading, onClick = {
                                fields = OpsFilter(); filter = OpsFilter(); cursorChain = listOf(null); invalid = null; nonce++
                            }) { Text("清空") }
                            AdminGlassAction(enabled = !loading, onClick = {
                                invalid = fields.validation()
                                if (invalid == null) { filter = fields; cursorChain = listOf(null); nonce++; filtersOpen = false }
                            }) { Text("应用筛选") }
                        }
                    }
                }
            }
            if (!loading && error == null && page?.items?.isEmpty() == true) item("empty") { MobileAdminHint("没有符合条件的操作记录。") }
            if (error != null && page != null) item("previous") { MobileAdminHint("下方保留的是上次成功加载的记录。") }
            items(page?.items.orEmpty().distinctBy { it.id }, key = { it.id }) { row ->
                MobileAdminListRow(page?.labels?.get(row.action) ?: "其他操作", listOfNotNull(
                    row.operator?.let { "@$it" } ?: "账号已不可用", adminDisplayTime(row.at)
                ).joinToString(" · "))
            }
            val next = page?.items?.lastOrNull()?.id?.toLongOrNull()?.takeIf { it > 0 }
            if (page != null && (showingPage > 1 || (page.hasMore && next != null))) item("next") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AdminGlassAction(enabled = !loading && error == null && cursorChain.size > 1,
                        onClick = { cursorChain = cursorChain.dropLast(1) }) { Text("上一页") }
                    MobileAdminHint("第 $showingPage 页")
                    AdminGlassAction(enabled = !loading && error == null && page.hasMore && next != null,
                        onClick = { if (next != null) cursorChain = cursorChain + next }) { Text("下一页") }
                }
            }
        }
    }
}
