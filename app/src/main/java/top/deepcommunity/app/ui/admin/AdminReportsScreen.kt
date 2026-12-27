package top.deepcommunity.app.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.hilt.navigation.compose.hiltViewModel
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import okhttp3.OkHttpClient
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.data.model.AdminReportDto
import top.deepcommunity.app.data.model.REPORT_NOTE_LIMIT
import top.deepcommunity.app.data.model.REPORT_PAGE_SIZE
import top.deepcommunity.app.data.model.ReportDecision
import top.deepcommunity.app.data.model.ReportPermission
import top.deepcommunity.app.data.model.ReportQueue
import top.deepcommunity.app.data.model.moderationEffect
import top.deepcommunity.app.data.model.optionalReportNote
import top.deepcommunity.app.data.model.reportEvidenceUrl
import top.deepcommunity.app.data.model.reportPostId
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold
import top.deepcommunity.app.ui.toolbox.ToolboxSegmentedTabs

@Composable
fun AdminReportsScreen(
    onBackClick: () -> Unit,
    onOpenPost: (String) -> Unit,
    onFullWebsite: () -> Unit,
    viewModel: AdminReportsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val queueScroll = rememberLazyListState()
    LaunchedEffect(state.queue, state.offset) { queueScroll.requestScrollToItem(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        val narrowDetail = !wide && state.selectedId != null
        BackHandler(enabled = narrowDetail || state.deciding) {
            if (!state.deciding) viewModel.closeDetail()
        }
        ToolboxPageScaffold(
            title = if (narrowDetail) "举报详情" else "举报处置",
            subtitle = if (state.permission == ReportPermission.Read) "当前账号仅可查看" else "仅管理人员可见",
            onBackClick = {
                if (!state.deciding) {
                    if (narrowDetail) viewModel.closeDetail() else onBackClick()
                }
            },
            onRefreshClick = if (state.accessMessage != null || state.deciding) null
                else if (narrowDetail) viewModel::refreshDetail else viewModel::refreshPage
        ) {
            val gate = state.accessMessage
            if (gate != null) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("无法打开举报处置", style = MaterialTheme.typography.titleMedium)
                    Text(gate, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth().imePadding()) {
                    ReportQueuePane(state, viewModel, queueScroll, Modifier.weight(.9f))
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReportReviewPane(state, viewModel, onOpenPost, onFullWebsite, Modifier.weight(1.1f))
                }
            } else if (narrowDetail) {
                ReportReviewPane(state, viewModel, onOpenPost, onFullWebsite, Modifier.weight(1f).imePadding())
            } else {
                ReportQueuePane(state, viewModel, queueScroll, Modifier.weight(1f))
            }
        }
    }

    val prompt = state.confirmation
    val detail = state.detail
    if (prompt != null && detail?.id == prompt.reportId && state.canDecide) AdminGlassDialog(
        onDismissRequest = viewModel::cancelDecision,
        title = { Text("${prompt.action.label} · 举报 #${prompt.reportId}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(moderationEffect(detail.targetType, prompt.action))
                Text("确认后由服务器处理并记录审计；不会自动重复提交。")
                if (prompt.reason.isNotBlank()) {
                    Text("处置理由：${prompt.reason}", maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        confirmButton = {
            AdminGlassAction(onClick = viewModel::confirmDecision) {
                Text(if (prompt.action == ReportDecision.RemoveContent) "确认下架" else "确认驳回",
                    color = if (prompt.action == ReportDecision.RemoveContent) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { AdminGlassAction(onClick = viewModel::cancelDecision) { Text("取消") } }
    )
}

@Composable
private fun ReportQueuePane(state: AdminReportsUiState, vm: AdminReportsViewModel,
    list: LazyListState, modifier: Modifier
) {
    Column(modifier.fillMaxSize().navigationBarsPadding()) {
        ToolboxSegmentedTabs(
            ReportQueue.entries.map { it.label }, state.queue.ordinal,
            { vm.selectQueue(ReportQueue.entries[it]) },
            Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 12.dp)
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            val label = state.pendingCount?.let { "共 $it 条待处理" }
            Text(if (state.queue == ReportQueue.Pending) label ?: "待处理举报" else state.queue.label,
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            AdminGlassAction(enabled = state.offset > 0 && !state.pageLoading && !state.deciding,
                onClick = { vm.stepPage(false) }) { Text("上一页") }
            Text("第 ${state.offset / REPORT_PAGE_SIZE + 1} 页", style = MaterialTheme.typography.labelMedium)
            AdminGlassAction(enabled = state.hasMore && !state.pageLoading && !state.deciding,
                onClick = { vm.stepPage(true) }) { Text("下一页") }
        }
        if (state.pageLoading) GlassProgress(Modifier.fillMaxWidth().padding(horizontal = 15.dp))
        state.pageError?.let { error ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium)
                AdminGlassAction(onClick = vm::refreshPage) { Text("重试") }
            }
        }
        if (!state.pageLoading && state.pageError == null && state.rows.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f).padding(16.dp), contentAlignment = Alignment.Center) {
                Text("这一页没有${state.queue.label}的举报", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else FeatheredLazyColumn(
            state = list, modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.rows, key = { it.id }) { row ->
                AdminGlassCard(
                    onClick = { vm.openReport(row.id) }, enabled = !state.deciding,
                    modifier = Modifier.fillMaxWidth(), selected = state.selectedId == row.id,
                ) {
                    Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("#${row.id} · ${reportKind(row.targetType)} · ${row.reasonLabel ?: row.reasonType}",
                            style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(row.description.ifBlank { "未附详细说明" }, style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${row.statusLabel ?: state.queue.label} · ${reportStamp(row.createdAt)}",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportReviewPane(
    state: AdminReportsUiState, vm: AdminReportsViewModel, onOpenPost: (String) -> Unit, onFullWebsite: () -> Unit, modifier: Modifier
) {
    val id = state.selectedId
    val report = state.detail
    var evidence by remember(id) { mutableStateOf<String?>(null) }
    val detailScroll = rememberLazyListState()
    LaunchedEffect(id) { detailScroll.requestScrollToItem(0) }
    if (id == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("选中一条举报以查看详情", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    FeatheredLazyColumn(
        modifier.fillMaxSize().navigationBarsPadding(), state = detailScroll,
        contentPadding = PaddingValues(horizontal = 17.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        if (state.detailLoading || state.deciding) item {
            GlassProgress(Modifier.fillMaxWidth())
            Text(if (state.deciding) "正在提交处置…" else "正在核对详情…",
                Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelMedium)
        }
        state.resultMessage?.let { message -> item {
            Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        } }
        state.detailError?.let { error -> item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                AdminGlassAction(onClick = vm::refreshDetail) { Text("刷新详情") }
            }
        } }
        if (report != null && report.id == id) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("举报 #$id", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                    val status = ReportQueue.entries.firstOrNull { it.wire == report.status }
                    Text("${reportKind(report.targetType)} · ${report.statusLabel ?: status?.label ?: "未知状态"}",
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    Text("提交于 ${reportStamp(report.createdAt)}", style = MaterialTheme.typography.bodySmall)
                    report.reporterUsername?.takeIf { it.isNotBlank() }?.let {
                        Text("举报人 @$it", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                AdminGlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(report.reasonLabel ?: report.reasonType, Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall)
                        Text(report.description.ifBlank { "未附详细说明" }, style = MaterialTheme.typography.bodyMedium)
                        if (report.imageUrl != null) {
                            val safeImage = reportEvidenceUrl(report.imageUrl)
                            if (safeImage != null) AdminGlassAction(onClick = { evidence = safeImage }) { Text("查看站内举报截图") }
                            else Text("这张截图的来源不能确认，未加载。", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                val post = reportPostId(report)
                if (post != null) AdminGlassAction(enabled = !state.deciding, onClick = { onOpenPost(post) }) { Text("打开被举报的帖子") }
                else if (report.targetType == "comment") {
                    Text("当前接口未提供该评论所属帖子的地址。", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            if (report.status != ReportQueue.Pending.wire) item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    HorizontalDivider()
                    Text("处理记录", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    report.handledAt?.let { Text("处理于 ${reportStamp(it)}", style = MaterialTheme.typography.bodySmall) }
                    Text(report.resolveNote.ifBlank { "无处理备注" }, style = MaterialTheme.typography.bodyMedium)
                    Text("此举报已归档，不可重复处置。", style = MaterialTheme.typography.labelMedium)
                }
            } else if (state.permission == ReportPermission.Read) item {
                Text("当前账号仅可查看，不能执行举报处置。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (report.targetType in setOf("post", "comment")) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.note, onValueChange = vm::editNote, enabled = state.canDecide,
                        label = { Text("处置理由（选填）") },
                        supportingText = {
                            val length = state.note.trim().codePointCount(0, state.note.trim().length)
                            Text("$length / $REPORT_NOTE_LIMIT 字 · 前 160 字可能随回执发给当事人")
                        },
                        isError = optionalReportNote(state.note) == null, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 6
                    )
                    val ready = state.canDecide && optionalReportNote(state.note) != null
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                        AdminGlassAction(enabled = ready, onClick = { vm.stageDecision(ReportDecision.Reject) }) { Text("驳回举报") }
                        AdminGlassAction(enabled = ready, danger = true,
                            onClick = { vm.stageDecision(ReportDecision.RemoveContent) }) { Text("下架内容") }
                    }
                }
            } else item {
                Text("仅帖子和评论支持直接下架，其他类型请在后台核对可用操作。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                AdminGlassAction(onClick = onFullWebsite) { Text("打开完整后台") }
            }
        }
    }
    evidence?.takeIf { report?.id == id && it == reportEvidenceUrl(report?.imageUrl) }?.let { url ->
        ReportEvidenceDialog(url, onClose = { evidence = null })
    }
}

@Composable
private fun ReportEvidenceDialog(url: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val loader = remember(context) {
        val network = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).build()
        ImageLoader.Builder(context).okHttpClient(network).build()
    }
    DisposableEffect(loader) { onDispose { loader.shutdown() } }
    val request = remember(context, url) {
        ImageRequest.Builder(context).data(url)
            .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build()
    }
    var failed by remember(url) { mutableStateOf(false) }
    AdminGlassDialog(
        onDismissRequest = onClose,
        title = { Text("举报截图") },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        text = {
            if (failed) Text("这张截图暂时无法加载。")
            else AsyncImage(model = request, imageLoader = loader, contentDescription = "举报人提供的截图",
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 420.dp),
                contentScale = ContentScale.Fit, onError = { failed = true })
        },
        confirmButton = { AdminGlassAction(onClick = onClose) { Text("关闭") } }
    )
}

private fun reportKind(kind: String): String = when (kind) {
    "post" -> "帖子"
    "comment" -> "评论"
    else -> "其他目标"
}

private fun reportStamp(raw: String): String = raw.take(16).replace('T', ' ').ifBlank { "时间未提供" }
