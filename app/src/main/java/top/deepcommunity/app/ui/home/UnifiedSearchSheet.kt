package top.deepcommunity.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import top.deepcommunity.app.core.designsystem.component.GlassOperationSheet
import top.deepcommunity.app.core.designsystem.component.GlassSearchField
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.core.designsystem.component.stableSheetBodyDp
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.data.model.UnifiedSearchHit

/** Explicit, account-scoped search. Private results remain local to the open sheet. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UnifiedSearchSheet(
    state: UnifiedSearchState,
    onQuery: (String) -> Unit,
    onKind: (String) -> Unit,
    onSearch: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onOpen: (UnifiedSearchHit) -> Unit,
    onBackToResults: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bodyHeight = stableSheetBodyDp(LocalConfiguration.current.screenHeightDp, .83f, 280, 760).dp
    val resultScroll = key(state.kind, state.query) { rememberLazyListState() }
    val contextScroll = key(state.context?.hit?.id) { rememberLazyListState() }
    GlassOperationSheet(title = "全站搜索", onDismissRequest = onDismiss, sheetState = sheetState) { expanded, closeThen ->
        // Pin the same native sheet anchor while results, errors or context
        // load. height() still accepts the actual sheet's keyboard constraints.
        Column(Modifier.fillMaxWidth().then(if (expanded) Modifier.fillMaxHeight() else Modifier.height(bodyHeight))
            .navigationBarsPadding().padding(horizontal = 16.dp)) {
            val context = state.context
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (context == null) "全站搜索" else "消息上下文",
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { closeThen {} }) { Text("关闭") }
            }
            if (context != null) {
                Text(context.hit.title, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onBackToResults) { Text("返回结果") }
                    if (context.rows.isNotEmpty() && context.error == null) {
                        TextButton(onClick = { onOpen(context.hit) }) { Text("打开会话") }
                    }
                }
                key(context.hit.id) {
                    FeatheredLazyColumn(state = contextScroll, modifier = Modifier.fillMaxWidth().weight(1f)) {
                        if (context.loading) item { SearchWaiting() }
                        context.error?.let { message -> item { Text(message, Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        items(context.rows, key = { it.id }) { row ->
                            val anchor = row.id == context.hit.id
                            Column(Modifier.fillMaxWidth()
                                .background(if (anchor) MaterialTheme.colorScheme.primary.copy(alpha = .10f)
                                    else MaterialTheme.colorScheme.surface)
                                .padding(10.dp)) {
                                if (anchor) Text("搜索命中的消息", color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium)
                                Text(row.senderNickname?.takeIf { it.isNotBlank() } ?: row.senderUsername,
                                    fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(row.content, style = MaterialTheme.typography.bodyMedium)
                                Text(row.createdAt.take(19).replace("T", " "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                GlassSearchField(value = state.query, onValueChange = onQuery,
                    hint = "搜索文章、小说、用户及聊天记录…", modifier = Modifier.fillMaxWidth(),
                    onSearch = { onSearch(false) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                    unifiedKinds.forEach { (kind, label) ->
                        TextButton(onClick = { onKind(kind) }) {
                            Text(label, fontWeight = if (state.kind == kind) FontWeight.Bold else FontWeight.Normal,
                                color = if (state.kind == kind) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("聊天检索限最近90天可见记录", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { onSearch(false) }, enabled = !state.loading && validUnifiedQuery(state.query)) {
                        Text("搜索")
                    }
                }
                key(state.kind, state.query) {
                    FeatheredLazyColumn(state = resultScroll,
                        modifier = Modifier.fillMaxWidth().weight(1f)) {
                        if (state.page == 0 && !state.loading && state.error == null) item {
                            Text("输入至少两个字符，选择分类后搜索。", Modifier.padding(vertical = 16.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        state.groups.forEach { (kind, group) ->
                            if (state.kind == "all" && group.items.isNotEmpty()) item(key = "header:" + kind) {
                                Text(unifiedKinds[kind].orEmpty(), Modifier.padding(top = 10.dp),
                                    fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            }
                            items(group.items, key = { kind + ":" + it.target + ":" + it.id }) { hit ->
                                Column(Modifier.fillMaxWidth().clickable(enabled = !state.loading) { onOpen(hit) }
                                    .padding(vertical = 12.dp)) {
                                    Text(if (hit.target == "user") hit.excerpt.ifBlank { hit.title } else hit.title,
                                        fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    val subtitle = when (hit.target) {
                                        "user" -> "@" + hit.title
                                        "group", "private" -> listOf(hit.sender, hit.excerpt)
                                            .filter(String::isNotBlank).joinToString(" · ")
                                        else -> hit.excerpt
                                    }
                                    if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 3, overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (hit.target in listOf("group", "private")) {
                                        Text(hit.createdAt.take(19).replace("T", " "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            if (state.kind == "all" && group.hasMore) item(key = "more:" + kind) {
                                TextButton(onClick = { onKind(kind) }) { Text("查看全部" + unifiedKinds[kind].orEmpty() + "结果") }
                            }
                        }
                        if (state.loading) item { SearchWaiting() }
                        if (!state.loading && state.error != null) item {
                            Text(state.error, Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { onSearch(state.page > 0 && state.kind != "all" &&
                                state.groups[state.kind]?.hasMore == true) }) { Text("重试") }
                        }
                        if (state.page > 0 && state.groups.values.all { it.items.isEmpty() } && !state.loading) item {
                            Text("没有找到相关内容", Modifier.padding(vertical = 16.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!state.loading && state.error == null && state.kind != "all" &&
                            state.groups[state.kind]?.hasMore == true) item {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TextButton(onClick = { onSearch(true) }) { Text("加载更多") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchWaiting() {
    Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
        GlassWaitingMark(color = MaterialTheme.colorScheme.primary)
    }
}
