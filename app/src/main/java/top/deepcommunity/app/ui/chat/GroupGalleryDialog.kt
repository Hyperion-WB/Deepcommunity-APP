package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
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
import coil.request.ImageRequest
import top.deepcommunity.app.core.media.sessionMedia
import top.deepcommunity.app.core.media.cacheableGalleryPhoto
import androidx.compose.ui.platform.LocalContext
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.GlassAlertDialog
import top.deepcommunity.app.core.designsystem.component.GlassChoicePill
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.ImageViewerDialog
import top.deepcommunity.app.core.designsystem.component.ViewerMedia
import top.deepcommunity.app.data.model.GroupGalleryItem
import top.deepcommunity.app.data.model.GroupGalleryPage

internal fun galleryImagePath(raw: String): String? =
    raw.takeIf { it.length <= 500 && Regex("""/uploads/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_.-]+\.(webp|png|jpe?g|gif)""", RegexOption.IGNORE_CASE).matches(it) &&
        !it.startsWith("/uploads/stickers/", true) && it.split('/').none { part -> part == "." || part == ".." } }

internal fun galleryThumbnail(path: String): String =
    Constants.BASE_URL.trimEnd('/') + "/api/users/avatar?path=" + URLEncoder.encode(path, "UTF-8") + "&w=320&private=true"

internal fun galleryLocalDate(raw: String, zone: ZoneId = ZoneId.systemDefault()): String =
    runCatching { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(Instant.parse(raw).atZone(zone)) }
        .getOrDefault("时间未知")

internal data class GalleryFilter(val author: String = "", val from: String = "", val until: String = "") {
    fun validation(): String? {
        if (author.length > 64) return "昵称或用户名最多 64 字"
        val first = if (from.isBlank()) null else (runCatching { LocalDate.parse(from) }.getOrNull() ?: return "开始日期格式为 YYYY-MM-DD")
        val last = if (until.isBlank()) null else (runCatching { LocalDate.parse(until) }.getOrNull() ?: return "结束日期格式为 YYYY-MM-DD")
        return if (first != null && last != null && first > last) "开始日期不能晚于结束日期" else null
    }
}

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
internal fun GroupGalleryDialog(viewModel: ChatViewModel, title: String, account: String?, revision: Long,
    recalledIds: Set<String>, recallRevision: Long, onDismiss: () -> Unit) {
    var kind by remember(viewModel.convId, account) { mutableStateOf("all") }
    var cursors by remember(viewModel.convId, account) { mutableStateOf(listOf<String?>(null)) }
    var index by remember(viewModel.convId, account) { mutableIntStateOf(0) }
    var page by remember(viewModel.convId, account) { mutableStateOf(GroupGalleryPage()) }
    var artistScope by remember(viewModel.convId, account) { mutableStateOf(false) }
    var reload by remember(viewModel.convId, account) { mutableIntStateOf(0) }
    var busy by remember(viewModel.convId, account) { mutableStateOf(true) }
    var error by remember(viewModel.convId, account) { mutableStateOf<String?>(null) }
    var selected by remember(viewModel.convId, account) { mutableStateOf<GalleryTile?>(null) }
    var filtersOpen by remember(viewModel.convId, account) { mutableStateOf(false) }
    var draft by remember(viewModel.convId, account) { mutableStateOf(GalleryFilter()) }
    var applied by remember(viewModel.convId, account) { mutableStateOf(GalleryFilter()) }
    var filterError by remember(viewModel.convId, account) { mutableStateOf<String?>(null) }
    var favoriteBusy by remember(viewModel.convId, account) { mutableStateOf(setOf<String>()) }
    var favoriteError by remember(viewModel.convId, account) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun resetPage() {
        cursors = listOf(null); index = 0; page = GroupGalleryPage(); busy = true; selected = null
        reload++
    }
    fun toggleFavorite(item: GroupGalleryItem) {
        if (busy || item.messageId in favoriteBusy || item.kind != "artist" || item.status != "done") return
        favoriteBusy = favoriteBusy + item.messageId
        favoriteError = null
        scope.launch {
            try {
                when(val result = viewModel.galleryFavorite(item, !item.favorited)) {
                    is Resource.Success -> {
                        page = page.copy(items = page.items.map { if(it.messageId==item.messageId) it.copy(favorited=result.data) else it })
                        if(kind=="favorites" && !result.data) resetPage() else reload++
                    }
                    is Resource.Error -> { favoriteError = result.message; reload++ }
                    Resource.Loading -> { favoriteError = "收藏状态未确认，正在重新查询"; reload++ }
                }
            } finally { favoriteBusy = favoriteBusy - item.messageId }
        }
    }
    val cursor = cursors.getOrNull(index)
    val foreground by viewModel.routeActive.collectAsState()
    val latestRevision by rememberUpdatedState(revision)
    val latestRecallRevision by rememberUpdatedState(recallRevision)
    var verifiedRecallRevision by remember(viewModel.convId, account) { mutableLongStateOf(-1L) }
    // Only a different query / identity cancels the current request. New
    // media or manual refresh marks a conflated trailing read instead.
    LaunchedEffect(viewModel.convId, account, kind, index, cursor, applied, foreground) {
        if (!foreground || account == null) return@LaunchedEffect
        snapshotFlow { reload to latestRevision }.collectGalleryRefreshes {
            busy = true; error = null
            val requestedRecallRevision = latestRecallRevision
            when (val result = viewModel.galleryPage(kind, cursor, applied.author.takeIf { it.isNotBlank() }, applied.from.takeIf { it.isNotBlank() }, applied.until.takeIf { it.isNotBlank() })) {
                is Resource.Success -> {
                    page = result.data
                    artistScope = result.data.artistScope
                    verifiedRecallRevision = requestedRecallRevision
                    // New photos can shift a still-authorized selected image off
                    // the current page. The open viewer's immutable snapshot stays.
                }
                is Resource.Error -> {
                    // Only explicit denial/session invalidation revokes a
                    // previously authorized page. Transient network errors keep
                    // known tiles and the viewer, without starting extra fetches.
                    if (galleryAccessDenied(result.code)) {
                        page = GroupGalleryPage(); selected = null
                    }
                    error = result.message
                }
                Resource.Loading -> { error = "图片暂不可用" }
            }
            busy = false
        }
    }
    val linkedArtworkVerified = verifiedRecallRevision == recallRevision
    val tiles = remember(page, recalledIds, linkedArtworkVerified) { page.items.filter {
        it.messageId !in recalledIds && (it.kind != "artist" || linkedArtworkVerified)
    }.flatMap { item ->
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
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val filters = if (artistScope) listOf("all" to "全部", "chat" to "聊天", "artist" to "AI画作", "mine" to "我的", "favorites" to "收藏") else listOf("all" to "全部", "chat" to "聊天")
                    filters.forEach { (key,label) ->
                        GlassChoicePill(selected = kind == key, emphasized = kind == key, compact = true, onClick = {
                            if (kind != key) { kind=key; resetPage() }
                        }) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                    TextButton(onClick={draft=applied;filterError=null;filtersOpen=true}) {
                        Text(if(applied!=GalleryFilter()) "筛选（已生效）" else "按生成者 / 日期筛选")
                    }
                    if(applied!=GalleryFilter()) TextButton(onClick={draft=GalleryFilter();applied=draft;filterError=null;resetPage()}) { Text("清除") }
                }
                favoriteError?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall,maxLines=2) }
                if (error != null && tiles.isNotEmpty()) Text(error.orEmpty(), color=MaterialTheme.colorScheme.error,
                    style=MaterialTheme.typography.labelSmall, maxLines=2)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (error != null && tiles.isEmpty()) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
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
                                        if (tile.path != null) {
                                            val context = LocalContext.current
                                            val model = remember(context, tile.path, tile.item.kind) {
                                                ImageRequest.Builder(context).data(galleryThumbnail(tile.path)).apply {
                                                    if (cacheableGalleryPhoto(tile.item.kind)) sessionMedia(context)
                                                }.crossfade(false).build()
                                            }
                                            AsyncImage(model=model, contentDescription=tile.item.author+" 的图片",
                                                contentScale=ContentScale.Crop, modifier=Modifier.fillMaxSize())
                                        } else Text(galleryStatus(tile.item.status), Modifier.align(Alignment.Center), style=MaterialTheme.typography.labelMedium)
                                        if (tile.item.kind=="artist") Surface(Modifier.align(Alignment.TopStart).padding(4.dp), shape=RoundedCornerShape(6.dp),
                                            color=MaterialTheme.colorScheme.surface.copy(alpha=.88f)) {
                                            Text("AI画作", Modifier.padding(4.dp), style=MaterialTheme.typography.labelSmall)
                                        }
                                        if (artistScope && tile.item.kind=="artist" && tile.item.status=="done" && tile.path!=null) {
                                            GlassIconButton(modifier=Modifier.align(Alignment.TopEnd),enabled=!busy && tile.item.messageId !in favoriteBusy,
                                                onClick={toggleFavorite(tile.item)}) {
                                                Icon(if(tile.item.favorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                    if(tile.item.favorited) "取消收藏" else "收藏画作",
                                                    tint=if(tile.item.favorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                    Text(tile.item.author + if(tile.item.mine) "（我）" else "", maxLines=1, overflow=TextOverflow.Ellipsis,
                                        style=MaterialTheme.typography.labelMedium)
                                    Text(galleryLocalDate(tile.item.createdAt), maxLines=1, style=MaterialTheme.typography.labelSmall)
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
    if(filtersOpen) GlassAlertDialog(onDismissRequest={filtersOpen=false},title={Text("筛选群图片")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value=draft.author,onValueChange={if(it.length<=64)draft=draft.copy(author=it)},singleLine=true,
                label={Text("生成者昵称 / 用户名")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=draft.from,onValueChange={if(it.length<=10)draft=draft.copy(from=it)},singleLine=true,
                label={Text("开始日期（可选）")},placeholder={Text("2026-12-01")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=draft.until,onValueChange={if(it.length<=10)draft=draft.copy(until=it)},singleLine=true,
                label={Text("结束日期（可选）")},placeholder={Text("2026-12-25")},modifier=Modifier.fillMaxWidth())
            Text("日期使用北京时间（包含当天）",style=MaterialTheme.typography.labelSmall)
            filterError?.let { Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall) }
        }},
        confirmButton={TextButton(onClick={
            val clean=GalleryFilter(draft.author.trim(),draft.from.trim(),draft.until.trim())
            filterError=clean.validation()
            if(filterError==null) { applied=clean; filtersOpen=false; resetPage() }
        }) { Text("应用筛选") }},
        dismissButton={TextButton(onClick={filtersOpen=false}){Text("取消")}})
    val viewerTiles = remember(selected) { if (selected == null) emptyList() else tiles.filter { it.path != null } }
    val viewerMedia = remember(viewerTiles) { viewerTiles.mapNotNull { tile ->
        tile.path?.let { ViewerMedia(Constants.BASE_URL.trimEnd('/') + it, tile.item.messageId,
            cacheAllowed = cacheableGalleryPhoto(tile.item.kind)) }
    } }
    val openedRecallRevision = remember(selected) { recallRevision }
    val recalledViewer = selected != null && (viewerRecallAffectsSnapshot(
        selected?.item?.messageId, viewerMedia.mapNotNull { it.locateId }, recalledIds) ||
        linkedArtistSnapshotInvalidated(viewerTiles.any { it.item.kind == "artist" } || selected?.item?.kind == "artist",
            openedRecallRevision, recallRevision))
    LaunchedEffect(recalledViewer) { if (recalledViewer) selected = null }
    if (!recalledViewer) ImageViewerDialog(imageUrl=selected?.path?.let { Constants.BASE_URL.trimEnd('/') + it },
        media=viewerMedia, cacheSessionMedia = true, initialCacheAllowed = cacheableGalleryPhoto(selected?.item?.kind), initialLocateId=selected?.item?.messageId, onLocateMedia=::locate,
        onDismissRequest={selected=null})
}
