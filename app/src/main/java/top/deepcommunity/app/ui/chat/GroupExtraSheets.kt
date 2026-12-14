package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import top.deepcommunity.app.core.designsystem.component.MarkdownContent
import top.deepcommunity.app.data.model.OfficialStickerSeries
import top.deepcommunity.app.data.model.StickerItemDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupAnnouncementSheet(ui: ChatUiState, vm: ChatViewModel, close: () -> Unit) {
    var selection by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = ui.announcements.firstOrNull { it.id == selection } ?: ui.announcements.firstOrNull()
    val announcementList = rememberLazyListState()
    LaunchedEffect(selected?.id) { if (selected != null) announcementList.scrollToItem(0) }
    GlassBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().heightIn(max = 660.dp).padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("群公告", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(enabled = !ui.loadingAnnouncements, onClick = vm::loadAnnouncements) { Text("刷新") }
                TextButton(onClick = close) { Text("关闭") }
            }
            if (ui.loadingAnnouncements) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.announcementError?.let { Text(it, Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error) }
            if (selected == null) {
                if (ui.groupAnnouncement.isBlank()) {
                    if (!ui.loadingAnnouncements && ui.announcementError == null) Text("暂无群公告", Modifier.padding(vertical = 20.dp))
                } else LazyColumn(contentPadding = PaddingValues(vertical = 14.dp)) {
                    item { MarkdownContent(markdown = ui.groupAnnouncement) }
                }
            }
            if (selected != null) LazyColumn(state = announcementList, contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = selected.id + "-body") {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val author = selected.nickname ?: selected.username.orEmpty()
                            Text((if (author.isBlank()) "" else "$author · ") + selected.createdAt.take(10),
                                style = MaterialTheme.typography.labelMedium)
                            MarkdownContent(markdown = selected.content)
                            if (!selected.isRead) TextButton(enabled = ui.readingAnnouncement == null,
                                onClick = { vm.markAnnouncementRead(selected.id) }) { Text("标为已读") }
                        }
                    }
                }
                if (ui.announcements.size > 1) item(key = "history-heading") {
                    Text("公告历史", style = MaterialTheme.typography.titleSmall)
                }
                items(ui.announcements.filter { it.id != selected.id }, key = { it.id }) { announcement ->
                    Surface(onClick = { selection = announcement.id }, shape = RoundedCornerShape(13.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(announcement.content.lineSequence().firstOrNull { it.isNotBlank() }?.trimStart('#', ' ').orEmpty(),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(announcement.createdAt.take(10) + if (announcement.isRead) "" else " · 未读",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OfficialStickerGrid(
    series: List<OfficialStickerSeries>, loading: Boolean, error: String?, retry: () -> Unit,
    onStickerClick: (StickerItemDto) -> Unit
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val current = series.firstOrNull { it.id == selectedId } ?: series.firstOrNull()
    Column(Modifier.fillMaxSize()) {
        if (loading && series.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        } else if (error != null && series.isEmpty()) Column(Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(error, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = retry) { Text("重试") }
        } else if (current == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无官方表情", style = MaterialTheme.typography.bodySmall)
        } else {
            if (series.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                series.forEach { pack ->
                    FilterChip(selected = pack.id == current.id, onClick = { selectedId = pack.id },
                        label = { Text(pack.name, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                }
            }
            key(current.id) {
                LazyVerticalGrid(columns = GridCells.Fixed(5), modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(current.items, key = { it.id }, contentType = { "official sticker" }) { sticker ->
                        Surface(onClick = { onStickerClick(sticker) }, shape = RoundedCornerShape(10.dp)) {
                            AsyncImage(model = sticker.finalThumbUrl, contentDescription = current.name + "的官方表情",
                                modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(4.dp), contentScale = ContentScale.Fit)
                        }
                    }
                }
            }
        }
    }
}
