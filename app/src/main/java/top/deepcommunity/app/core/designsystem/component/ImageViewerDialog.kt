package top.deepcommunity.app.core.designsystem.component

import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MyLocation
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.imageLoader
import top.deepcommunity.app.core.media.sessionMedia
import top.deepcommunity.app.core.media.artworkThumbnailUrl
import top.deepcommunity.app.core.media.artworkWarmBudget
import top.deepcommunity.app.core.media.warmArtwork
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import coil.request.SuccessResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.data.model.commentImagePath
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import java.io.IOException
import kotlin.math.abs

/**
 * 行业顶级沉浸式图片浏览器组件
 * 支持双指缩放、双击放大、下拉退出；长按或点顶部操作只打开菜单。
 */
data class ViewerMedia(val url: String, val locateId: String? = null, val cacheAllowed: Boolean = true)

internal fun viewerMediaSnapshot(media: List<ViewerMedia>, url: String, locateId: String?, allowed: Boolean): List<ViewerMedia> {
    val selected = ViewerMedia(viewerFullUrl(url), locateId, allowed)
    val normalized = media.map { it.copy(url = viewerFullUrl(it.url)) }
        .groupBy { it.url to it.locateId }.values.map { group ->
            val item = group.first()
            val selectedItem = item.url == selected.url && item.locateId == selected.locateId
            item.copy(cacheAllowed = group.all { it.cacheAllowed } && (!selectedItem || selected.cacheAllowed))
        }
    return normalized.takeIf { pages -> pages.any { it.url == selected.url && it.locateId == selected.locateId } }
        ?: listOf(selected)
}

@Composable
fun ImageViewerDialog(
    imageUrl: String?,
    motionAnchor: (() -> Rect?)? = null,
    onAddToMyStickers: ((String) -> Unit)? = null,
    onLocate: (() -> Unit)? = null,
    media: List<ViewerMedia> = emptyList(),
    initialLocateId: String? = null,
    onLocateMedia: ((String) -> Unit)? = null,
    cacheSessionMedia: Boolean = false,
    initialCacheAllowed: Boolean = true,
    onDismissRequest: () -> Unit
) {
    if (imageUrl.isNullOrBlank()) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val pages = remember(imageUrl, initialLocateId) {
        viewerMediaSnapshot(media, imageUrl, initialLocateId, initialCacheAllowed)
    }
    val initialPage = remember(pages, imageUrl, initialLocateId) {
        pages.indexOfFirst { it.url == viewerFullUrl(imageUrl) && it.locateId == initialLocateId }.coerceAtLeast(0)
    }
    var page by rememberSaveable(imageUrl, initialLocateId) {
        androidx.compose.runtime.mutableIntStateOf(initialPage)
    }
    if (page !in pages.indices) page = initialPage
    val fullUrl = pages[page].url
    val pageCacheAllowed = cacheSessionMedia && pages[page].cacheAllowed
    var dragX by remember(imageUrl) { mutableFloatStateOf(0f) }
    var paging by remember(imageUrl) { mutableStateOf(false) }
    val locateCurrent by rememberUpdatedState(onLocateMedia)

    var scale by remember(page, fullUrl) { mutableFloatStateOf(1f) }
    var offset by remember(page, fullUrl) { mutableStateOf(Offset.Zero) }
    var dragY by remember(imageUrl) { mutableFloatStateOf(0f) }
    var viewport by remember(imageUrl) { mutableStateOf(ViewerSize(0f, 0f)) }
    var source by remember(page, fullUrl) { mutableStateOf(ViewerSize(0f, 0f)) }
    var loadFailed by remember(page, fullUrl) { mutableStateOf(false) }
    var loaded by remember(page, fullUrl) { mutableStateOf(false) }
    var previewReady by remember(page, fullUrl) { mutableStateOf(false) }
    var motionJob by remember(imageUrl) { mutableStateOf<Job?>(null) }
    var actions by remember(page, fullUrl) { mutableStateOf(MediaViewerActions()) }
    val addToStickers by rememberUpdatedState(onAddToMyStickers)
    val stickerAllowed = addToStickers != null && fullUrl.commentImagePath() != null
    var closing by remember(imageUrl) { mutableStateOf(false) }
    var attempt by remember(page, fullUrl) { androidx.compose.runtime.mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    // Previously the viewer waited for a full original and warmed just one
    // neighboring original in RAM. Show an already cached derivative immediately,
    // and warm only the two neighbouring derivatives; untouched originals are never fetched.
    val derivative = remember(fullUrl, pageCacheAllowed) {
        if (pageCacheAllowed) artworkThumbnailUrl(fullUrl) else null
    }
    val preview = remember(context, derivative) {
        derivative?.let { ImageRequest.Builder(context).data(it).sessionMedia(context)
            .size(320, 320).networkCachePolicy(CachePolicy.DISABLED).crossfade(false).build() }
    }
    val original = remember(context, fullUrl, attempt, pageCacheAllowed) {
        ImageRequest.Builder(context).data(fullUrl).apply {
            if (pageCacheAllowed) sessionMedia(context)
        }.crossfade(false).build()
    }
    LaunchedEffect(owner, pages, page, closing, paging, cacheSessionMedia) {
        if (!cacheSessionMedia || closing || paging || pages.size < 2) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(100)
            for (index in viewerNeighbors(page, pages.size)) {
                if (artworkWarmBudget(context) <= 0) break
                if (!pages[index].cacheAllowed) continue
                val thumbnail = viewerPrefetchSource(pages[index].url)?.let(::artworkThumbnailUrl) ?: continue
                warmArtwork(context, thumbnail)
            }
        }
    }
    val dismiss by rememberUpdatedState(onDismissRequest)
    val motion by rememberUpdatedState(rememberThemeMotionAllowed())
    val shared = motionAnchor != null && motion
    var screenOrigin by remember(imageUrl) { mutableStateOf(Offset.Unspecified) }
    var transitionAnchor by remember(imageUrl) { mutableStateOf(if (shared) motionAnchor?.invoke() else null) }
    val transfer = remember(imageUrl) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion, shared, screenOrigin != Offset.Unspecified, source.width > 0f) {
        if (!motion) transfer.snapTo(1f)
        else if (!shared && !closing) transfer.animateTo(1f, tween(260, easing = DeepMotion.glide))
        else if (!closing && screenOrigin != Offset.Unspecified && source.width > 0f && transfer.value < 1f) {
            transfer.animateTo(1f, tween(325, easing = DeepMotion.glide))
        }
    }
    LaunchedEffect(shared) {
        if (shared) {
            delay(450)
            if (source.width <= 0f && !closing) {
                transitionAnchor = null
                transfer.animateTo(1f, tween(125))
            }
        }
    }
    fun openActions() {
        if (!closing && !paging) actions = actions.open()
    }
    fun chooseAction(choice: MediaViewerChoice) {
        if (closing) return
        val picked = actions.select(choice, stickerAllowed)
        actions = picked.state
        when (picked.effect) {
            MediaViewerChoice.SaveToGallery -> coroutineScope.launch {
                try { saveImageToGallery(context, fullUrl) }
                finally { actions = actions.copy(saving = false) }
            }
            MediaViewerChoice.AddToMyStickers -> addToStickers?.invoke(fullUrl)
            MediaViewerChoice.Cancel, null -> Unit
        }
    }
    fun closeViewer() {
        if (closing) return
        if (!motion) { dismiss(); return }
        closing = true
        motionJob?.cancel()
        transitionAnchor = if (shared && page == initialPage && dragY == 0f && screenOrigin != Offset.Unspecified) motionAnchor?.invoke() else null
        motionJob = coroutineScope.launch {
            transfer.animateTo(0f, tween(if (transitionAnchor != null) 300 else 230, easing = DeepMotion.glide))
            dismiss()
        }
    }
    fun constrain(candidate: ViewerPoint, nextScale: Float): Offset =
        restrictViewerPan(candidate, viewport, source, nextScale).let { Offset(it.x, it.y) }
    fun settleDrag(close: Boolean) {
        motionJob?.cancel()
        if (close) closing = true
        if (!motion) {
            dragY = 0f
            if (close) dismiss()
            return
        }
        motionJob = coroutineScope.launch {
            Animatable(dragY).animateTo(if (close) viewport.height else 0f, if (close) tween(285, easing = DeepMotion.glide) else spring(dampingRatio = .85f, stiffness = 340f)) {
                dragY = value
            }
            if (close) dismiss()
        }
    }

    fun switchPage(direction: Int) {
        val next = page + direction
        if (closing || paging || actions.showMenu || actions.saving || next !in pages.indices) return
        motionJob?.cancel()
        if (!motion) { dragX = 0f; page = next; return }
        paging = true
        motionJob = coroutineScope.launch {
            try {
                Animatable(dragX).animateTo(-direction * viewport.width, tween(205, easing = DeepMotion.glide)) { dragX = value }
                dragX = direction * viewport.width
                transitionAnchor = null
                page = next
                Animatable(dragX).animateTo(0f, spring(dampingRatio = .91f, stiffness = 360f)) { dragX = value }
            } finally { dragX = 0f; paging = false }
        }
    }
    fun settlePage() {
        motionJob?.cancel()
        if (!motion) { dragX = 0f; return }
        motionJob = coroutineScope.launch {
            Animatable(dragX).animateTo(0f, spring(dampingRatio = .85f, stiffness = 340f)) { dragX = value }
        }
    }

    Dialog(
        onDismissRequest = ::closeViewer,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        val viewerView = LocalView.current
        SideEffect {
            (viewerView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setDimAmount(0f)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (shared) Modifier.onGloballyPositioned {
                    val screen = IntArray(2).also(viewerView::getLocationOnScreen)
                    val window = IntArray(2).also(viewerView::getLocationInWindow)
                    screenOrigin = it.positionInWindow() + Offset((screen[0] - window[0]).toFloat(), (screen[1] - window[1]).toFloat())
                } else Modifier)
                .graphicsLayer { clip = true }
                .semantics {
                    customActions = buildList {
                        if (page > 0) add(CustomAccessibilityAction("上一张图片") { switchPage(-1); true })
                        if (page < pages.lastIndex) add(CustomAccessibilityAction("下一张图片") { switchPage(1); true })
                    }
                }
                .onSizeChanged {
                    viewport = ViewerSize(it.width.toFloat(), it.height.toFloat())
                    offset = constrain(ViewerPoint(offset.x, offset.y), scale)
                    dragY = dragY.coerceAtMost(viewport.height)
                }
                .drawBehind {
                    val progress = dragY / viewport.height.coerceAtLeast(1f)
                    drawRect(Color.Black.copy(alpha = (1f - progress).coerceIn(0f, 1f) * transfer.value))
                }
                .pointerInput(page, fullUrl) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (!closing && !paging && !actions.showMenu && dragY == 0f && dragX == 0f) {
                                motionJob?.cancel()
                                val target = if (scale > 1.05f) 1f else 2.5f
                                val origin = ViewerPoint(offset.x, offset.y)
                                val initial = scale
                                val center = ViewerPoint(tap.x - viewport.width / 2f, tap.y - viewport.height / 2f)
                                fun applyZoom(value: Float) {
                                    scale = value
                                    offset = constrain(viewerFocalPan(origin, center, ViewerPoint(0f, 0f), value / initial), value)
                                }
                                if (motion) {
                                    motionJob = coroutineScope.launch {
                                        Animatable(initial).animateTo(target, tween(315, easing = DeepMotion.glide)) { applyZoom(value) }
                                    }
                                } else applyZoom(target)
                            }
                        },
                        onLongPress = { press ->
                            if (!paging && dragX == 0f && dragY == 0f && isOnViewerMedia(
                                    ViewerPoint(press.x, press.y), viewport, source,
                                    ViewerPoint(offset.x, offset.y), scale,
                                )) openActions()
                        },
                        onTap = { tap ->
                            val fitted = fitViewerImage(viewport, source)
                            val outside = abs(tap.x - viewport.width / 2f) > fitted.width / 2f ||
                                abs(tap.y - viewport.height / 2f) > fitted.height / 2f
                            if (outside && scale <= 1.01f && dragY == 0f && dragX == 0f && !closing && !paging && !actions.showMenu) closeViewer()
                        }
                    )
                }
                .pointerInput(page, fullUrl) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                        var hadPinch = false
                        var mode = 0 // undecided, pan/zoom, down-dismiss, horizontal paging, ignored
                        var accumulated = Offset.Zero
                        do {
                            val event = awaitPointerEvent()
                            event.changes.firstOrNull { it.id == down.id }?.let { velocity.addPosition(it.uptimeMillis, it.position) }
                            val pointers = event.changes.count { it.pressed }
                            if (pointers == 0) {
                                val speed = velocity.calculateVelocity()
                                if (mode == 2 && !closing) settleDrag(viewerDragCommits(dragY, speed.y, viewport.height, 112.dp.toPx(), 900.dp.toPx()))
                                if (mode == 3 && !closing) {
                                    val direction = if (dragX < 0f) 1 else -1
                                    if (page + direction in pages.indices && viewerDragCommits(abs(dragX), -direction * speed.x, viewport.width, 70.dp.toPx(), 900.dp.toPx())) switchPage(direction)
                                    else settlePage()
                                }
                                break
                            }
                            if (closing || paging || actions.showMenu || actions.saving || transfer.value < .98f) continue
                            val movement = event.calculatePan()
                            if (pointers > 1) {
                                hadPinch = true
                                if (mode != 1) {
                                    motionJob?.cancel()
                                    dragY = 0f
                                    dragX = 0f
                                    mode = 1
                                }
                            } else if (mode == 0 && !hadPinch) {
                                accumulated += movement
                                if (accumulated.getDistance() > viewConfiguration.touchSlop) {
                                    motionJob?.cancel()
                                    mode = viewerGestureMode(scale, accumulated.x, accumulated.y, pages.size > 1)
                                }
                            }
                            if (mode == 1) {
                                val zoom = if (pointers > 1) event.calculateZoom() else 1f
                                val next = (scale * zoom).coerceIn(1f, 4.5f)
                                val at = event.calculateCentroid(useCurrent = false)
                                val center = if (at == Offset.Unspecified) ViewerPoint(0f, 0f)
                                    else ViewerPoint(at.x - viewport.width / 2f, at.y - viewport.height / 2f)
                                offset = constrain(viewerFocalPan(ViewerPoint(offset.x, offset.y), center,
                                    ViewerPoint(movement.x, movement.y), next / scale), next)
                                scale = next
                            } else if (mode == 2) {
                                dragY = (dragY + movement.y).coerceIn(0f, viewport.height)
                            } else if (mode == 3) {
                                // At either edge provide resistance, rather than flipping to a nonexistent image.
                                val candidate = dragX + movement.x
                                dragX = if ((candidate > 0f && page == 0) || (candidate < 0f && page == pages.lastIndex))
                                    (dragX + movement.x * .28f).coerceIn(-viewport.width * .18f, viewport.width * .18f)
                                else candidate.coerceIn(-viewport.width, viewport.width)
                            }
                            if (mode != 0) event.changes.forEach { it.consume() }
                        } while (true)
                    }
                }
        ) {
            // 图片本体
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val anchor = transitionAnchor
                        val fitted = fitViewerImage(viewport, source)
                        val fraction = transfer.value
                        if (shared && anchor != null && screenOrigin != Offset.Unspecified && fitted.width > 0f && fitted.height > 0f) {
                            val towardAnchor = 1f - fraction
                            val startScale = minOf(anchor.width / fitted.width, anchor.height / fitted.height).coerceIn(.015f, 1f)
                            scaleX = scale * fraction + startScale * towardAnchor
                            scaleY = scaleX
                            translationX = dragX + offset.x * fraction + (anchor.center.x - screenOrigin.x - viewport.width / 2f) * towardAnchor
                            translationY = dragY * fraction + offset.y * fraction + (anchor.center.y - screenOrigin.y - viewport.height / 2f) * towardAnchor
                            alpha = (fraction * 8f).coerceIn(0f, 1f)
                        } else {
                            val shrink = if (motion) (1f - dragY / viewport.height.coerceAtLeast(1f) * .22f).coerceIn(.78f, 1f) else 1f
                            scaleX = scale * shrink
                            scaleY = scale * shrink
                            translationX = offset.x + dragX
                            translationY = offset.y + dragY
                            alpha = fraction
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (!loaded && preview != null) AsyncImage(
                    model = preview, contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    onSuccess = { previewReady = true }, onError = { previewReady = false }
                )
                key(page, fullUrl, attempt) { AsyncImage(
                    model = original,
                    contentDescription = "查看大图",
                    contentScale = ContentScale.Fit,
                    onError = { loadFailed = true },
                    onSuccess = {
                        loadFailed = false
                        loaded = true
                        val drawable = it.result.drawable
                        source = ViewerSize(drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
                        offset = constrain(ViewerPoint(offset.x, offset.y), scale)
                    },
                    modifier = Modifier.fillMaxSize()
                ) }
                if (!loaded) {
                    if (loadFailed) androidx.compose.material3.FilledTonalButton(
                        onClick = { loadFailed = false; attempt++ },
                        modifier = if (previewReady) Modifier.align(Alignment.BottomCenter).padding(12.dp) else Modifier
                    ) { Text(if (previewReady) "原图加载失败 · 重试" else "图片加载失败 · 重新加载") }
                    else if (!previewReady) GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(28.dp), color = Color.White)
                }
            }

            // 顶部液态毛玻璃浮动操作条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .graphicsLayer { alpha = transfer.value * (1f - dragY / viewport.height.coerceAtLeast(1f)).coerceIn(0f, 1f) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 关闭按钮
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    GlassIconButton(onClick = ::closeViewer) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "关闭",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (pages.size > 1) Text("${page + 1} / ${pages.size}", color = Color.White, style = MaterialTheme.typography.labelLarge)
                if(onLocate!=null || (locateCurrent != null && pages[page].locateId != null)) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha=0.2f)),contentAlignment=Alignment.Center) {
                        GlassIconButton(onClick={ if(!closing && !paging) { val id = pages[page].locateId; if (id != null && locateCurrent != null) locateCurrent?.invoke(id) else onLocate?.invoke() } }) {
                            Icon(Icons.Outlined.MyLocation, contentDescription="定位到聊天记录", tint=Color.White,modifier=Modifier.size(20.dp))
                        }
                    }
                }
                // 顶部操作与长按共用菜单，不直接写入相册。
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (actions.saving) {
                        GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = Color.White)
                    } else {
                        GlassIconButton(onClick = ::openActions) {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = "保存与收藏选项",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (actions.showMenu && !closing) {
        LiquidDialog(
            onDismissRequest = { actions = actions.dismiss() },
            emphasis = ModalGlassEmphasis.Reading,
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("图片操作", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface)
                LiquidDialogButton("保存到相册", primary = true, onClick = {
                    chooseAction(MediaViewerChoice.SaveToGallery)
                })
                if (stickerAllowed) LiquidDialogButton("添加到我的表情", primary = false, onClick = {
                    chooseAction(MediaViewerChoice.AddToMyStickers)
                })
                LiquidDialogButton("取消", primary = false, onClick = {
                    chooseAction(MediaViewerChoice.Cancel)
                })
            }
        }
    }
}

/**
 * 将网络图片保存至 Android 手机系统相册
 */

private suspend fun saveImageToGallery(context: Context, imageUrl: String) {
    val status = try {
        withContext(Dispatchers.IO) {
            val loader = context.imageLoader
            val request = ImageRequest.Builder(context).data(imageUrl).size(coil.size.Size.ORIGINAL).allowHardware(false).build()
            val result = (loader.execute(request) as? SuccessResult)?.drawable
            val bitmap = (result as? BitmapDrawable)?.bitmap
                ?: return@withContext "保存失败：无法解析图片"
            val png = bitmap.hasAlpha()
            val format = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val filename = "Deep_${System.currentTimeMillis()}.${if (png) "png" else "jpg"}"
            val resolver = context.contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, if (png) "image/png" else "image/jpeg")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/DeepCommunity")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("album insert failed")
                try {
                    val output = resolver.openOutputStream(uri) ?: throw IOException("album stream unavailable")
                    output.use {
                        if (!bitmap.compress(format, 95, it)) throw IOException("album encode failed")
                    }
                    val finished = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    if (resolver.update(uri, finished, null, null) != 1) throw IOException("album publish failed")
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val written = MediaStore.Images.Media.insertImage(resolver, bitmap, filename, "深度社区保存图片")
                if (written.isNullOrBlank()) throw IOException("album insert failed")
            }
            "图片已保存到相册"
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        "保存失败：无法写入相册"
    }
    Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
}

private fun viewerFullUrl(raw: String): String = if (raw.startsWith("http")) raw else Constants.BASE_URL.trimEnd('/') + "/" + raw.trimStart('/')

internal fun viewerNeighbors(page: Int, count: Int): List<Int> =
    if (page !in 0 until count) emptyList() else listOf(page + 1, page - 1).filter { it in 0 until count }

internal fun viewerPrefetchSource(url: String): String? {
    val path = url.commentImagePath() ?: return null
    if (path.startsWith("/uploads/stickers/") || path.substringAfterLast('.').lowercase() !in
        setOf("png", "jpg", "jpeg", "webp")) return null
    return Constants.BASE_URL.trimEnd('/') + path
}
