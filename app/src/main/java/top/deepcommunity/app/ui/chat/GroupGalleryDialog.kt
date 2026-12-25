package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import java.net.URLEncoder
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.GlassChoicePill
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.ImageViewerDialog
import top.deepcommunity.app.data.model.GroupGalleryItem
import top.deepcommunity.app.data.model.GroupGalleryPage

internal fun galleryImagePath(raw: String): String? =
    raw.takeIf { it.length <= 500 && Regex("""/uploads/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_.-]+\.(webp|png|jpe?g|gif)""", RegexOption.IGNORE_CASE).matches(it) &&
        !it.startsWith("/uploads/stickers/", true) && it.split('/').none { part -> part == "." || part == ".." } }

internal fun galleryThumbnail(path: String): String =
    Constants.BASE_URL.trimEnd('/') + "/api/users/avatar?path=" + URLEncoder.encode(path, "UTF-8") + "&w=320"

private fun galleryStatus(s: String): String = when (s) {
    "queued" -> "排队中"
    "running" -> "正在绘制"
    "uploading" -> "正在处理"
    "failed" -> "未完成"
    "done" -> "已完成"
    else -> "状态未知"
}

private data class GalleryTile(val item: GroupGalleryItem, val path: String?)

@Composable
internal fun GroupGalleryDialog(viewModel: ChatViewModel, title: String, account: String?, revision: Long, onDismiss: () -> Unit) {
    var kind by remember(viewModel.convId, account) { mutableStateOf("all") }
    var cursors by remember(viewModel.convId, account) { mutableStateOf(listOf<String?>(null)) }
    var index by remember(viewModel.convId, account) { mutableIntStateOf(0) }
    var page by remember(viewModel.convId, account) { mutableStateOf(GroupGalleryPage()) }
    var artistScope by remember(viewModel.convId, account) { mutableStateOf(false) }
    var reload by remember(viewModel.convId, account) { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember(viewModel.convId, account) { mutableStateOf<GalleryTile?>(null) }
    val cursor = cursors.getOrNull(index)
    LaunchedEffect(viewModel.convId, account, kind, index, cursor, reload, revision) {
        busy = true; error = null
        kotlinx.coroutines.delay(150)
        when (val result = viewModel.galleryPage(kind, cursor)) {
            is Resource.Success -> {
                page = result.data
                artistScope = result.data.artistScope
                if (selected?.let { target -> page.items.none { it.messageId == target.item.messageId && target.path != null && target.path in it.images } } == true) selected = null
            }
            is Resource.Error -> error = result.message
            Resource.Loading -> error = "图片暂不可用"
        }
        busy = false
    }
    val tiles = remember(page) { page.items.flatMap { item ->
        val valid = item.images.mapNotNull(::galleryImagePath).distinct()
        if (valid.isEmpty()) if (item.status != "done") listOf(GalleryTile(item, null)) else emptyList()
        else valid.map { GalleryTile(item, it) }
    } }
    fun locate(id: String) { selected = null; onDismiss(); viewModel.locateGalleryMessage(id) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.96f).fillMaxHeight(.82f), shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("群图片", style = MaterialTheme.typography.titleLarge)
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    }
                    GlassIconButton(enabled = !busy, onClick = { reload++ }) { Icon(Icons.Default.Refresh, "刷新图库") }
                    GlassIconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭图库") }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val filters = if (artistScope) listOf("all" to "全部", "chat" to "聊天", "artist" to "AI画作", "mine" to "我的") else listOf("all" to "全部", "chat" to "聊天")
                    filters.forEach { (key,label) ->
                        GlassChoicePill(selected = kind == key, emphasized = kind == key, compact = true, onClick = {
                            if (kind != key) { kind=key; cursors=listOf(null); index=0; page=GroupGalleryPage(); busy=true; selected=null }
                        }) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (error != null) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error.orEmpty()); TextButton(onClick = { reload++ }) { Text("重试") }
                    } else if (tiles.isEmpty() && busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else if (tiles.isEmpty()) Text("暂无图片记录", Modifier.align(Alignment.Center))
                    else key(kind,index) {
                        LazyVerticalGrid(columns=GridCells.Adaptive(112.dp), verticalArrangement=Arrangement.spacedBy(8.dp),
                            horizontalArrangement=Arrangement.spacedBy(8.dp), modifier=Modifier.fillMaxSize()) {
                            items(tiles, key={ it.item.messageId + ":" + (it.path ?: "status") }) { tile ->
                                Column {
                                    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { if (tile.path!=null) selected=tile else locate(tile.item.messageId) }) {
                                        if (tile.path != null) AsyncImage(model=galleryThumbnail(tile.path), contentDescription=tile.item.author+" 的图片",
                                            contentScale=ContentScale.Crop, modifier=Modifier.fillMaxSize())
                                        else Text(galleryStatus(tile.item.status), Modifier.align(Alignment.Center), style=MaterialTheme.typography.labelMedium)
                                        if (tile.item.kind=="artist") Surface(Modifier.align(Alignment.TopStart).padding(4.dp), shape=RoundedCornerShape(6.dp),
                                            color=MaterialTheme.colorScheme.surface.copy(alpha=.88f)) {
                                            Text("AI画作", Modifier.padding(4.dp), style=MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Text(tile.item.author + if(tile.item.mine) "（我）" else "", maxLines=1, overflow=TextOverflow.Ellipsis,
                                        style=MaterialTheme.typography.labelMedium)
                                    Text(tile.item.createdAt.take(16).replace('T',' '), maxLines=1, style=MaterialTheme.typography.labelSmall)
                                    TextButton(onClick={locate(tile.item.messageId)}, contentPadding=PaddingValues(0.dp)) { Text("定位原消息") }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween) {
                    TextButton(enabled=!busy && index>0,onClick={index--;page=GroupGalleryPage();busy=true}) { Text("较新") }
                    Text(if(busy) "加载中…" else "第 ${index+1} 页", style=MaterialTheme.typography.labelMedium)
                    TextButton(enabled=!busy && page.nextCursor!=null,onClick={
                        cursors=cursors.take(index+1)+page.nextCursor; index++;page=GroupGalleryPage();busy=true
                    }) { Text("较早") }
                }
            }
        }
    }
    ImageViewerDialog(imageUrl=selected?.path?.let { Constants.BASE_URL.trimEnd('/') + it },
        onDismissRequest={selected=null},onLocate=selected?.let { target -> { locate(target.item.messageId) } })
}
