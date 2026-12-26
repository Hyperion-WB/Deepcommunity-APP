package top.deepcommunity.app.ui.stickers

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyVerticalGrid
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import top.deepcommunity.app.core.designsystem.component.MicroIconSlot
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.decode.BitmapFactoryDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.repeatCount
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.OfficialStickerSeries
import top.deepcommunity.app.data.model.StickerItemDto

/** Leave space for the conversation header, reply, and live composer. */
internal fun stickerHeight(window: Float, reserve: Float, expanded: Boolean): Float {
    val room = (window - reserve).coerceAtLeast(minOf(window * .48f, 180f))
    val preferred = if (expanded) minOf(620f, window * .74f) else minOf(470f, window * .55f)
    return minOf(room, preferred).coerceAtLeast(0f)
}

private val stickerPageNames = listOf("常用", "我的表情", "官方表情")

internal fun stickerPage(index: Int): Int = index.coerceIn(stickerPageNames.indices)

@Composable
internal fun StickerPicker(
    selectedTab: Int,
    onTabChange: (Int) -> Unit,
    pickerState: SaveableStateHolder,
    windowHeight: Dp,
    reserve: Dp,
    emoji: List<String>,
    onEmojiClick: (String) -> Unit,
    shelf: StickerShelf,
    official: List<OfficialStickerSeries>,
    officialLoading: Boolean,
    officialError: String?,
    retryOfficial: () -> Unit,
    onStickerClick: (StickerItemDto) -> Unit,
    forComment: Boolean = false,
    fillPanel: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pager = rememberPagerState(initialPage = stickerPage(selectedTab)) { stickerPageNames.size }
    val selectPage by rememberUpdatedState(onTabChange)
    val externalPage by rememberUpdatedState(selectedTab)
    // Only committed page changes ask the screen for data. A canceled
    // swipe doesn't fetch, send a sticker or reset the selected pack.
    LaunchedEffect(pager, shelf) {
        snapshotFlow { pager.settledPage }.collect { settled ->
            if (settled != externalPage) selectPage(settled)
            if (settled == 1) shelf.load()
        }
    }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val compact = stickerHeight(windowHeight.value, reserve.value, false).dp
    val large = stickerHeight(windowHeight.value, reserve.value, true).dp
    val resizable = !fillPanel && large - compact >= 36.dp
    val height by animateDpAsState(if (expanded && resizable) large else compact,
        tween(210, easing = DeepMotion.glide), label = "sticker-space")
    val drag = remember { mutableFloatStateOf(0f) }
    val dragState = rememberDraggableState { drag.floatValue += it }
    val dark = DeepTheme.extended.dark
    val body = themedGlassBody(GlassPlane.Sheet, dark)
    Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().then(if (fillPanel) Modifier.fillMaxHeight() else Modifier.height(height))
        .clip(DeepCorners.Panel)
        // A sheet over an article must not imitate the fixed text behind it.
        // Retain the shared glass tint and reflections over a neutral backing.
        .then(if (forComment) Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = .36f)) else Modifier)
        .background(body)
        .glassFaceLighting(GlassPlane.Sheet, dark)
        .padding(horizontal = 9.dp, vertical = 6.dp).semantics { paneTitle = "表情面板" }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val names = if (compactStickerTabs(maxWidth.value, density.fontScale))
                    listOf("常用", "我的", "官方") else stickerPageNames
                GlassPagerTabs(names, pager)
            }
            if (resizable) GlassIconButton(
                modifier = Modifier.draggable(dragState, Orientation.Vertical,
                    onDragStarted = { drag.floatValue = 0f },
                    onDragStopped = {
                        val delta = drag.floatValue / density.density
                        if (kotlin.math.abs(delta) > 20f && expanded != (delta < 0)) {
                            expanded = delta < 0
                            haptic.givePulse(Pulse.Selection)
                        }
                    }),
                onClick = { expanded = !expanded }
            ) {
                Icon(if (expanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
                    if (expanded) "收起加高面板" else "展开更多行，可上滑", Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().weight(1f),
            beyondViewportPageCount = 1,
            key = { it }
        ) { page ->
            val active = pager.settledPage == page && !pager.isScrollInProgress
            Box(Modifier.fillMaxSize().clipToBounds().then(if (active) Modifier else Modifier.semantics { hideFromAccessibility() })) {
                pickerState.SaveableStateProvider(page) {
                    when (page) {
                        1 -> PersonalGrid(shelf, forComment, active, onStickerClick)
                        2 -> OfficialGrid(official, officialLoading, officialError, retryOfficial, forComment, active, onStickerClick)
                        else -> FeatheredLazyVerticalGrid(GridCells.Adaptive(48.dp), Modifier.fillMaxSize()) {
                            itemsIndexed(emoji, key = { i, glyph -> "$i:$glyph" }) { _, glyph ->
                                StickerTile(glyph, onClick = { onEmojiClick(glyph) }, enabled = active) {
                                    Text(glyph, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficialGrid(
    series: List<OfficialStickerSeries>, loading: Boolean, error: String?, retry: () -> Unit,
    forComment: Boolean, active: Boolean, choose: (StickerItemDto) -> Unit
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = series.firstOrNull { it.id == selectedId } ?: series.firstOrNull()
    if (selected == null) {
        ShelfStatus(loading, error ?: "暂无官方表情", retry.takeIf { active && error != null })
        return
    }
    var preview by remember(selected.id) { mutableStateOf<StickerItemDto?>(null) }
    val packState = rememberSaveableStateHolder()
    StickerGridViewport(
        toolbar = {
            // Names (e.g. D 小妹 第一期 / 第二期) come directly from the catalog.
            if (series.size > 1) {
                val names = remember(series) { series.map { it.name } }
                val pick: (Int) -> Unit = { if (active) selectedId = series[it].id }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val width = maxWidth.value / series.size
                    if (series.size <= 4 && width >= (names.maxOf { it.length } * 13 * LocalDensity.current.fontScale + 22)) {
                        GlassTabs(names, series.indexOf(selected), pick)
                    } else {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            series.forEachIndexed { index, pack ->
                                val chosen = selected.id == pack.id
                                GlassPillAction({ pick(index) }, enabled = active, tinted = chosen, compact = false) {
                                    Text(pack.name, Modifier.semantics { this.selected = chosen },
                                        style = MaterialTheme.typography.labelLarge, maxLines = 1,
                                        color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        packState.SaveableStateProvider(selected.id) {
            FeatheredLazyVerticalGrid(GridCells.Adaptive(58.dp), Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(selected.items, key = { _, item -> item.id }) { i, item ->
                    StickerTile("${selected.name} · 表情 ${i + 1}", onClick = { choose(item) }, enabled = active,
                        preview = { preview = item }) { Thumbnail(item) }
                }
            }
        }
    }
    preview?.takeIf { active }?.let { item ->
        StickerDialog(item.finalUrl, selected.name, if (forComment) "添加到评论" else "发送",
            onConfirm = { preview = null; choose(item) }, close = { preview = null })
    }
}

@Composable
private fun PersonalGrid(shelf: StickerShelf, forComment: Boolean, active: Boolean, choose: (StickerItemDto) -> Unit) {
    val state by shelf.state.collectAsState()
    val catalog = state.catalog
    if (catalog == null) {
        ShelfStatus(state.pending != null || state.error == null, state.error.orEmpty(),
            retry = if (active) ({ shelf.load(true) }) else null)
        return
    }
    val items = catalog.items
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var editing by rememberSaveable { mutableStateOf(false) }
    var preview by remember { mutableStateOf<StickerItemDto?>(null) }
    var pendingFile by remember { mutableStateOf<Uri?>(null) }
    val haptic = LocalHapticFeedback.current
    BackHandler(enabled = active && editing) { editing = false }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            if (uri.scheme == "content") pendingFile = uri else shelf.showError("无法读取照片，请重新选择")
        }
    }
    fun add() {
        if (!active || !state.canManage || state.full) return
        runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { shelf.showError("暂时无法打开系统相册") }
    }
    LaunchedEffect(items.isEmpty(), state.addedId, active) {
        if (!active) return@LaunchedEffect
        if (items.isEmpty()) editing = false
        state.addedId?.let {
            grid.scrollToItem(0)
            shelf.consumed(it)
            haptic.givePulse(Pulse.Confirm)
        }
    }
    val status = when {
        state.pending != null -> state.pending!!
        state.error != null -> state.error!!
        editing -> "点按要移除的表情"
        state.full -> "已满 · ${catalog.used}/${catalog.limit}"
        items.isEmpty() -> "点 ＋ 从相册添加"
        else -> "${catalog.used}/${catalog.limit} · 长按预览"
    }
    val colors = MaterialTheme.colorScheme
    StickerGridViewport(
        toolbar = {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(status, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.error != null) colors.error else colors.onSurfaceVariant,
                    overflow = TextOverflow.Ellipsis, maxLines = 2)
                if (state.pending != null) QuietActivityDots(true)
                else if (editing) GlassPillAction({ editing = false }, active, true, true) {
                    Text("完成", color = colors.onPrimary)
                } else if (items.size > 10 && !state.stale) {
                    GlassPillAction({ scope.launch { grid.animateScrollToItem(items.size) } }, active, false, true) {
                        Text("管理", style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.Outlined.ExpandMore, null, Modifier.size(17.dp))
                    }
                }
                GlassIconButton({ shelf.load(true) }, enabled = active && state.pending == null) {
                    Icon(Icons.Outlined.Refresh, "刷新个人表情", Modifier.size(19.dp))
                }
            }
        }
    ) {
        FeatheredLazyVerticalGrid(GridCells.Adaptive(58.dp), Modifier.fillMaxSize(), state = grid,
            verticalArrangement = Arrangement.spacedBy(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(items, key = { _, item -> item.id }) { i, item ->
                StickerTile((if (editing) "移除" else "") + "我的表情 ${i + 1}",
                    onClick = { if (editing) preview = item else choose(item) },
                    preview = { preview = item }, enabled = active && state.pending == null && !state.stale) {
                    Thumbnail(item)
                    if (editing) Icon(Icons.Outlined.RemoveCircle, null,
                        Modifier.align(Alignment.TopEnd).size(20.dp).background(colors.surface, DeepCorners.Pill),
                        tint = colors.error)
                }
            }
            item(key = "picker:add") {
                StickerTile("从相册添加表情", ::add, enabled = active && state.canManage && !state.full && !editing,
                    muted = !state.canManage || state.full || editing, glass = true) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(34.dp), tint = colors.primary)
                }
            }
            item(key = "picker:remove") {
                StickerTile(if (editing) "结束移除" else "选择要移除的表情", {
                    editing = !editing
                    if (editing) scope.launch { grid.animateScrollToItem(0) }
                }, enabled = active && state.canManage && items.isNotEmpty(),
                    muted = !state.canManage || items.isEmpty(), glass = true) {
                    Icon(if (editing) Icons.Outlined.Check else Icons.Outlined.Remove, null,
                        Modifier.size(34.dp), tint = if (editing) colors.primary else colors.error)
                }
            }
        }
    }
    pendingFile?.takeIf { active }?.let { uri ->
        StickerDialog(uri, "添加到我的表情", "添加", onConfirm = {
            pendingFile = null
            shelf.upload(uri)
        }, close = { pendingFile = null })
    }
    preview?.takeIf { target -> active && items.any { it.id == target.id } }?.let { target ->
        StickerDialog(target.finalUrl, if (editing) "从我的表情中移除？" else "我的表情",
            if (editing) "确认移除" else if (forComment) "添加到评论" else "发送",
            onConfirm = {
                preview = null
                if (editing) shelf.remove(target.id) else if (state.canManage) choose(target)
            }, close = { preview = null }, removing = editing,
            removeInstead = if (editing) null else ({ editing = true }))
    }
}

@Composable
private fun ShelfStatus(loading: Boolean, info: String, retry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().featheredVerticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (loading) QuietActivityDots(true, Modifier.semantics { contentDescription = "正在加载表情" })
        else {
            Text(info, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            if (retry != null) GlassPillAction(retry, true, false, false) { Text("重试") }
        }
    }
}

@Composable
private fun Thumbnail(item: StickerItemDto) {
    val context = LocalContext.current
    val url = item.finalThumbUrl
    // Prefer server posters. Legacy animated originals still decode as a
    // single bitmap; the long-press preview is the only animated image.
    val request = remember(context, url) {
        ImageRequest.Builder(context).data(url).crossfade(false)
            .setParameter("dc.sticker.decode", "poster")
            .decoderFactory(BitmapFactoryDecoder.Factory())
            .build()
    }
    AsyncImage(request, null, Modifier.fillMaxSize().padding(3.dp), contentScale = ContentScale.Fit)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickerTile(
    label: String, onClick: () -> Unit, preview: (() -> Unit)? = null, enabled: Boolean = true,
    glass: Boolean = false, muted: Boolean = false, content: @Composable BoxScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val contact = rememberGlassContact(source)
    val glyphPress = if (glass) rememberMicroIconPress(source, enabled) else null
    val drawGlyph = glass && LocalGlyphMotionEnabled.current
    val pressed by source.collectIsPressedAsState()
    val lift by animateFloatAsState(if (pressed) 1f else 0f, DeepMotion.press(pressed), label = "sticker-lift")
    val haptic = LocalHapticFeedback.current
    val dark = DeepTheme.extended.dark
    val body = if (glass) themedGlassBody(GlassPlane.Tool, dark) else MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth().aspectRatio(1f)
        .semantics { contentDescription = label }
        .combinedClickable(source, indication = null, enabled = enabled, role = Role.Button,
            onLongClickLabel = "预览表情", onLongClick = preview, onClick = {
                if (glass) haptic.givePulse(Pulse.Click)
                onClick()
            })
        .graphicsLayer {
            scaleX = if (drawGlyph) 1f else 1f + .065f * lift
            scaleY = if (drawGlyph) 1f else 1f + .065f * lift
            // Pager movement locks selection, not artwork. Fading all
            // tiles when the swipe begins/settles caused a two-step flash.
            alpha = if (muted) .48f else 1f
        }.clip(DeepCorners.Control)
        .then(if (glass) Modifier.background(body)
            .glassFaceLighting(GlassPlane.Tool, dark, tension = { lift })
            else Modifier)
        .glassContactLight(dark, { contact.value }, { lift }),
        contentAlignment = Alignment.Center) {
        if (glyphPress != null) MicroIconSlot(glyphPress) { content() } else content()
    }
}

/** Previewing or confirming a personal upload never sends a chat message. */
@Composable
private fun StickerDialog(
    model: Any, title: String, action: String, onConfirm: () -> Unit, close: () -> Unit,
    removing: Boolean = false, removeInstead: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val image = remember(model, context) {
        ImageRequest.Builder(context).data(model).size(512)
            .setParameter("dc.sticker.decode", "preview").apply {
            if (model is Uri) {
                diskCachePolicy(CachePolicy.DISABLED)
                memoryCachePolicy(CachePolicy.DISABLED)
            }
            if (Build.VERSION.SDK_INT >= 28) {
                decoderFactory(ImageDecoderDecoder.Factory())
                repeatCount(2)
            }
        }.build()
    }
    var ready by remember(model) { mutableStateOf<Boolean?>(null) }
    Dialog(onDismissRequest = close) {
        GlassBox(elevation = 15.dp) {
            Column(Modifier.fillMaxWidth().featheredVerticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Box(Modifier.fillMaxWidth().height(172.dp), contentAlignment = Alignment.Center) {
                    AsyncImage(image, "表情预览", Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                        onSuccess = { ready = true }, onError = { ready = false })
                    if (ready == false) Text("图片暂时无法预览", style = MaterialTheme.typography.bodySmall)
                    if (ready == null) QuietActivityDots(true)
                }
                val hint = when {
                    model is Uri -> "仅添加到个人表情，不会发送。原图不超过 8 MB，动图最多 120 帧。"
                    removing -> "已发出的消息与评论不受影响。"
                    else -> null
                }
                if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (removeInstead != null) GlassPillAction(removeInstead, true, false, true) {
                    Text("移除这张表情", color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DeepButton("取消", close, Modifier.weight(1f), isPrimary = false)
                    DeepButton(action, onConfirm, Modifier.weight(1f), enabled = ready == true || removing)
                }
            }
        }
    }
}
