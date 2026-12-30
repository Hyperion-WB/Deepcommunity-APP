package top.deepcommunity.app.ui.post

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import top.deepcommunity.app.core.media.rememberSessionArtwork
import top.deepcommunity.app.core.common.Constants

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookWritingFields(state: CreatePostUiState, editor: CreatePostViewModel, pickCover: () -> Unit) {
    val work = state.bookDraft ?: return
    val enabled = !state.busy
    val selected = state.authorSerials.firstOrNull { it.id == work.bookId }
    var showSerials by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("好文分享 · 作品", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("short" to "短篇", "long" to "新建长篇", "chapter" to "继续连载").forEach { (kind, text) ->
                    FilterChip(selected = kind == work.kind, enabled = enabled,
                        onClick = { editor.chooseWorkKind(kind) }, label = { Text(text) })
                }
            }
            if (work.kind == "chapter") {
                if (state.loadingSerials) Text("正在读取我的作品…")
                else if (state.serialsError != null) {
                    Text(state.serialsError, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = editor::loadAuthorSerials) { Text("重试") }
                } else {
                    Box {
                        TextButton(enabled = enabled && state.authorSerials.any { !it.completed },
                            onClick = { showSerials = true }) {
                            Text(selected?.title ?: "选择要续写的作品", maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        GlassContextMenu(title = "选择连载", expanded = showSerials && enabled, onDismissRequest = { showSerials = false }) {
                            state.authorSerials.forEach { book ->
                                DropdownMenuItem(
                                    text = { Text(book.title + if (book.completed) "（已完结）" else "",
                                        maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                    enabled = !book.completed,
                                    onClick = { showSerials = false; editor.chooseAuthorSerial(book.id) },
                                )
                            }
                        }
                    }
                    if (selected?.completed == true) Text("作品已完结，请先在书架恢复连载。")
                    else if (state.serialsLoaded && state.authorSerials.none { !it.completed }) Text("没有连载中的长篇，可以先新建一本。")
                    else if (selected?.nextChapter != null) Text("预计第 ${selected.nextChapter} 章，章号以发布后为准。")
                }
            } else {
                if (work.kind == "long") OutlinedTextField(
                    value = work.title, onValueChange = editor::setBookTitle, enabled = enabled, singleLine = true,
                    label = { Text("书名") }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = work.description, onValueChange = editor::setBookDescription, enabled = enabled,
                    label = { Text("作品简介（选填）") }, modifier = Modifier.fillMaxWidth(), maxLines = 5,
                )
                work.coverImage?.takeIf(String::isNotBlank)?.let { url ->
                    val full = if (url.startsWith("https://")) url else Constants.BASE_URL + url.removePrefix("/")
                    AsyncImage(rememberSessionArtwork(full), contentDescription = "所选作品封面",
                        modifier = Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(enabled = enabled, onClick = pickCover) {
                        Text(if (state.isUploadingImage) "上传中…" else if (work.coverImage == null) "选封面" else "更换封面")
                    }
                    if (work.coverImage != null) TextButton(enabled = enabled, onClick = editor::clearBookCover) { Text("移除封面") }
                }
            }
            Text("作品来源", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("original" to "原创", "repost" to "转载").forEach { (value, text) ->
                    FilterChip(selected = work.sourceType == value, enabled = enabled,
                        onClick = { editor.setBookSource(value) }, label = { Text(text) })
                }
            }
            if (work.sourceType == "repost") OutlinedTextField(
                value = work.sourceNote, onValueChange = editor::setBookSourceNote, enabled = enabled,
                label = { Text("原始出处（必填）") }, modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = work.sourceAck, onCheckedChange = editor::setBookSourceAck, enabled = enabled)
                Text("我已知晓，内容由我自行发布；转载或引用产生的版权及法律责任由我承担。",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
