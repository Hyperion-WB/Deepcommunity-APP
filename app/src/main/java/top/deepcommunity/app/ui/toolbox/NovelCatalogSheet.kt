package top.deepcommunity.app.ui.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import top.deepcommunity.app.core.designsystem.component.GlassSearchField
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.awaitGlassShell
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.data.model.BookChapterDto
import top.deepcommunity.app.data.model.BookChapterPage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NovelCatalogSheet(
    current: BookChapterDto,
    bookTitle: String,
    canUseBookmarks: Boolean,
    load: suspend (ReaderCatalogRequest) -> BookChapterPage?,
    onDismiss: () -> Unit,
    onChapter: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    var request by remember { mutableStateOf(ReaderCatalogRequest()) }
    var page by remember { mutableStateOf<BookChapterPage?>(null) }
    var pending by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    val feedback = LocalHapticFeedback.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    fun search() {
        focus.clearFocus()
        request = request.search(draft, request.bookmarksOnly)
    }
    LaunchedEffect(request) {
        pending = true
        error = false
        if (page == null && request.requestId == 0) awaitGlassShell()
        val result = load(request)
        if (result != null) {
            page = result
            val which = if (request.around) result.chapters.indexOfFirst { it.id == current.id } else 0
            if (result.chapters.isNotEmpty()) list.requestScrollToItem((which - 2).coerceAtLeast(0))
        } else {
            error = true
        }
        pending = false
    }
    GlassBottomSheet(onDismissRequest = onDismiss, emphasis = ModalGlassEmphasis.Reading) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.72f).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("目录", style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() })
                    Text(bookTitle, style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = {
                    focus.clearFocus()
                    draft = ""
                    request = request.locate()
                }) { Text("定位当前章") }
            }
            if (canUseBookmarks) {
                GlassTabs(listOf("全部章节", "书签"), if (request.bookmarksOnly) 1 else 0, onSelect = {
                    if ((it == 1) != request.bookmarksOnly) {
                        focus.clearFocus()
                        page = null
                        request = request.search(draft, it == 1)
                    }
                })
            }
            GlassSearchField(draft, { draft = it.take(60) }, "搜索章名或章号", onSearch = ::search,
                showClear = draft.isNotEmpty() || request.query.isNotEmpty(), onClear = {
                    focus.clearFocus()
                    draft = ""
                    request = request.search("", request.bookmarksOnly)
                })
            if (error) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("目录未能加载", Modifier.weight(1f), color = colors.error,
                        style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { request = request.copy(requestId = request.requestId + 1) }) { Text("重试") }
                }
            }
            val data = page
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (data != null && data.chapters.isNotEmpty()) {
                    val marks = remember(data.bookmarkIds) { data.bookmarkIds.toSet() }
                    FeatheredLazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
                        items(data.chapters, key = { it.id }) { chapter ->
                            val selected = chapter.id == current.id
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 51.dp).clip(DeepCorners.Control)
                                    .background(if (selected) colors.primary.copy(alpha = .10f)
                                        else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable(onClick = { feedback.givePulse(Pulse.Selection); onChapter(chapter.id) }, enabled = !pending)
                                    .semantics { this.selected = selected }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(chapter.number.toString(), style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) colors.primary else colors.onSurfaceVariant)
                                Text(chapter.title.ifBlank { "第 ${chapter.number} 章" }, Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurface,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (selected || chapter.id in marks) {
                                    Text(if (selected) "正在读" else "书签", style = MaterialTheme.typography.labelSmall,
                                        color = colors.primary)
                                }
                            }
                        }
                    }
                } else if (!pending && !error) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(if (request.query.isNotBlank()) "没有匹配的章节"
                            else if (request.bookmarksOnly) "这本书还没有书签" else "暂无公开章节",
                            color = colors.onSurfaceVariant)
                    }
                }
                if (pending) GlassProgress(Modifier.align(if (data == null) Alignment.Center else Alignment.TopCenter))
            }
            val total = readerCatalogPageCount(data?.total ?: 0)
            if (data != null && total > 1) {
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = .6f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = !pending && data.page > 1,
                        onClick = { request = request.browse(data.page - 1) }) { Text("上一页") }
                    Text("${data.page} / $total", style = MaterialTheme.typography.labelMedium)
                    TextButton(enabled = !pending && data.page < total,
                        onClick = { request = request.browse(data.page + 1) }) { Text("下一页") }
                }
            }

        }
    }
}
