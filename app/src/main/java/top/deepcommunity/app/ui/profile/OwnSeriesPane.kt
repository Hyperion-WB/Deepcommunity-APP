package top.deepcommunity.app.ui.profile

import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import top.deepcommunity.app.core.designsystem.component.viewportTopFeather
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Refresh
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.ListSkeleton
import top.deepcommunity.app.data.api.OwnSeriesDto

private sealed interface SeriesSheet {
    data class Edit(val id: String?) : SeriesSheet
    data class Add(val id: String) : SeriesSheet
    data class Delete(val id: String) : SeriesSheet
    data class Chapter(val id: String, val postId: String) : SeriesSheet
    data class Remove(val id: String, val postId: String) : SeriesSheet
}

@Composable
internal fun OwnSeriesPane(state: OwnShelfState, viewModel: OwnShelfViewModel, onOpenPost: (String) -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheet by remember { mutableStateOf<SeriesSheet?>(null) }
    val listState = rememberLazyListState()
    val active = state.series?.firstOrNull { it.id == selectedId }
    val busy = state.saving || state.loadingSeries || state.loadingCollections
    val open: (SeriesSheet?) -> Unit = {
        viewModel.clearActionError()
        sheet = it
    }
    BackHandler(enabled = active != null && sheet == null) { selectedId = null }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (active == null) {
                Text("我的专栏", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { open(SeriesSheet.Edit(null)) }, enabled = !busy && state.series != null) {
                    Icon(Icons.Outlined.Add, null)
                    Text("新建专栏")
                }
                GlassIconButton(onClick = { viewModel.loadSeries(reset = true) }, enabled = !busy) {
                    Icon(Icons.Outlined.Refresh, "刷新我的专栏")
                }
            } else {
                TextButton(onClick = { selectedId = null }) { Text("‹ 全部专栏") }
                TextButton(onClick = {
                    viewModel.loadPublished()
                    open(SeriesSheet.Add(active.id))
                }, enabled = !busy) { Text("加入文章") }
            }
        }
        state.actionError?.takeIf { sheet == null }?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        state.seriesError?.let { ShelfRetry(it, onRetry = { viewModel.loadSeries(reset = true) }) }
        if ((state.series != null && state.loadingSeries) || state.saving) GlassProgress(Modifier.fillMaxWidth())
        if (state.series == null && state.seriesError == null) {
            ListSkeleton()
        } else if (active == null) {
            LazyColumn(
                state = listState, modifier = Modifier.fillMaxSize().viewportTopFeather { listState.canScrollBackward },
                verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                if (state.series?.isEmpty() == true) item("empty") {
                    ShelfHint("还没有专栏。可以把已发布的文章整理成一份按章节阅读的目录。")
                }
                items(state.series.orEmpty(), key = { "series:${it.id}" }, contentType = { "own-series" }) { series ->
                    ShelfRow(series.title, "${series.items.size} 篇", icon = Icons.Outlined.AutoStories) {
                        viewModel.clearActionError()
                        selectedId = series.id
                    }
                }
                if (state.hasMoreSeries) item("more") {
                    TextButton(onClick = { viewModel.loadSeries() }, enabled = !busy) { Text("加载更多专栏") }
                }
            }
        } else {
            key(active.id) {
                val chapterPosition = rememberLazyListState()
                LazyColumn(
                    state = chapterPosition,
                    modifier = Modifier.fillMaxSize().viewportTopFeather { chapterPosition.canScrollBackward }, verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    item("info") {
                        Column {
                            Text(active.title, style = MaterialTheme.typography.titleMedium)
                            if (active.description.isNotBlank()) {
                                Text(active.description, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row {
                                TextButton(onClick = { open(SeriesSheet.Edit(active.id)) }, enabled = !busy) { Text("编辑信息") }
                                TextButton(onClick = { open(SeriesSheet.Delete(active.id)) }, enabled = !busy) { Text("删除专栏") }
                            }
                        }
                    }
                    if (active.items.isEmpty()) item("no-chapters") { ShelfHint("暂无章节。点「加入文章」添加自己已发布的文章。") }
                    itemsIndexed(active.items, key = { _, chapter -> "chapter:${chapter.postId}" }) { i, chapter ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                ShelfRow("${i + 1}. ${chapter.title}") { onOpenPost(chapter.postId) }
                            }
                            GlassIconButton(onClick = { open(SeriesSheet.Chapter(active.id, chapter.postId)) }, enabled = !busy) {
                                Icon(Icons.Outlined.MoreHoriz, "${chapter.title} 的章节操作")
                            }
                        }
                    }
                }
            }
        }
    }

    val step = sheet ?: return
    val id = when (step) {
        is SeriesSheet.Edit -> step.id
        is SeriesSheet.Add -> step.id
        is SeriesSheet.Delete -> step.id
        is SeriesSheet.Chapter -> step.id
        is SeriesSheet.Remove -> step.id
    }
    val manage = state.series?.firstOrNull { it.id == id }
    val sheetTitle = when (step) {
        is SeriesSheet.Edit -> if (step.id == null) "新建专栏" else "编辑专栏"
        is SeriesSheet.Add -> "选择已发布文章"
        is SeriesSheet.Delete -> "删除专栏"
        is SeriesSheet.Chapter -> "章节操作"
        is SeriesSheet.Remove -> "移出专栏"
    }
    var title by remember(step) { mutableStateOf(manage?.title.orEmpty()) }
    var description by remember(step) { mutableStateOf(manage?.description.orEmpty()) }
    var query by remember(step) { mutableStateOf("") }
    val candidates = remember(step, manage?.items, state.published, query) {
        if (step is SeriesSheet.Add && manage != null) {
            val already = manage.items.mapTo(HashSet()) { it.postId }
            val term = query.trim()
            state.published.orEmpty().filter { it.id !in already && (term.isEmpty() || it.title.contains(term, ignoreCase = true)) }
        } else emptyList()
    }
    ShelfSheet(
        sheetTitle, state, dismiss = { open(null) },
        back = { if (step is SeriesSheet.Remove) open(SeriesSheet.Chapter(step.id, step.postId)) else open(null) },
        resetKey = step,
    ) {
        if (id != null && manage == null) item("missing") { ShelfHint("这个专栏已不在列表中，请返回后重试。") }
        else when (step) {
            is SeriesSheet.Edit -> {
                item("title") {
                    OutlinedTextField(title, {
                        if (it.profileCodePointLength() <= SERIES_TITLE_MAX) title = it
                    }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text("专栏标题") },
                        supportingText = { Text("2～100 个字") })
                }
                item("description") {
                    OutlinedTextField(description, {
                        if (it.profileCodePointLength() <= SERIES_DESCRIPTION_MAX) description = it
                    }, Modifier.fillMaxWidth(), enabled = !busy, minLines = 2, maxLines = 6,
                        label = { Text("简介（选填）") })
                }
                item("save") {
                    TextButton(onClick = { viewModel.saveSeries(manage, title, description) { open(null) } },
                        enabled = !busy && normalizedSeriesTitle(title) != null) { Text("保存专栏") }
                }
            }
            is SeriesSheet.Add -> if (manage != null) {
                item("search") {
                    OutlinedTextField(query, { query = it.take(100) }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("搜索文章标题") })
                }
                if (state.loadingPublished) item("loading") { GlassProgress(Modifier.fillMaxWidth()) }
                state.publishedError?.let { item("failure") { ShelfRetry(it, viewModel::loadPublished) } }
                if (state.published != null && candidates.isEmpty()) item("empty") {
                    ShelfHint(if (query.isBlank()) "没有可加入的已发布文章。" else "没有匹配的文章。")
                }
                items(candidates, key = { it.id }) { post ->
                    ShelfRow(post.title, enabled = !busy) { viewModel.addChapter(manage, post) { open(null) } }
                }
            }
            is SeriesSheet.Delete -> if (manage != null) {
                item("hint") { ShelfHint("删除「${manage.title}」只会移除目录，不会删除原文章。") }
                item("delete") {
                    TextButton(onClick = {
                        viewModel.deleteSeries(manage) { selectedId = null; open(null) }
                    }, enabled = !busy) { Text("确认删除专栏", color = MaterialTheme.colorScheme.error) }
                }
            }
            is SeriesSheet.Chapter -> if (manage != null) {
                val i = manage.items.indexOfFirst { it.postId == step.postId }
                val chapter = manage.items.getOrNull(i)
                if (chapter == null) item("gone") { ShelfHint("目录已更新，这一章节不在专栏中。") }
                else {
                    item("current") {
                        Text("${i + 1}. ${chapter.title}", style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    val supportsReorder = manage.items.size <= SERIES_CHAPTER_LIMIT
                    item("up") { ShelfRow("上移一位", enabled = !busy && supportsReorder && i > 0) { viewModel.moveChapter(manage, i, i - 1) } }
                    item("down") {
                        ShelfRow("下移一位", enabled = !busy && supportsReorder && i < manage.items.lastIndex) {
                            viewModel.moveChapter(manage, i, i + 1)
                        }
                    }
                    item("remove") { ShelfRow("移出专栏", enabled = !busy) { open(SeriesSheet.Remove(manage.id, chapter.postId)) } }
                }
            }
            is SeriesSheet.Remove -> if (manage != null) {
                val chapter = manage.items.firstOrNull { it.postId == step.postId }
                if (chapter == null) item("gone") { ShelfHint("这篇文章已不在专栏中。") }
                else {
                    item("hint") { ShelfHint("把「${chapter.title}」从目录移除？原文章不会被删除。") }
                    item("confirm") {
                        TextButton(onClick = { viewModel.removeChapter(manage, chapter) { open(null) } },
                            enabled = !busy) { Text("确认移出", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        Unit
    }
}
