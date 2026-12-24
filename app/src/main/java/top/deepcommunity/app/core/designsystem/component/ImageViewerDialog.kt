package top.deepcommunity.app.core.designsystem.component

import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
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
import kotlin.math.roundToInt
import kotlin.math.abs

/**
 * 行业顶级沉浸式图片浏览器组件
 * 支持双指缩放、双击放大、下拉退出；长按或点顶部操作只打开菜单。
 */
@Composable
fun ImageViewerDialog(
    imageUrl: String?,
    motionAnchor: (() -> Rect?)? = null,
    onAddToMyStickers: ((String) -> Unit)? = null,
    onLocate: (() -> Unit)? = null,
    onDismissRequest: () -> Unit
) {
    if (imageUrl.isNullOrBlank()) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val fullUrl = if (imageUrl.startsWith("http")) imageUrl else Constants.BASE_URL.trimEnd('/') + "/" + imageUrl.trimStart('/')

    var scale by remember(fullUrl) { mutableFloatStateOf(1f) }
    var offset by remember(fullUrl) { mutableStateOf(Offset.Zero) }
    var dragY by remember(fullUrl) { mutableFloatStateOf(0f) }
    var viewport by remember(fullUrl) { mutableStateOf(ViewerSize(0f, 0f)) }
    var source by remember(fullUrl) { mutableStateOf(ViewerSize(0f, 0f)) }
    var motionJob by remember(fullUrl) { mutableStateOf<Job?>(null) }
    var actions by remember(fullUrl) { mutableStateOf(MediaViewerActions()) }
    val addToStickers by rememberUpdatedState(onAddToMyStickers)
    val stickerAllowed = addToStickers != null && fullUrl.commentImagePath() != null
    var closing by remember(fullUrl) { mutableStateOf(false) }
    val dismiss by rememberUpdatedState(onDismissRequest)
    val motion by rememberUpdatedState(rememberThemeMotionAllowed())
    val shared = motionAnchor != null && motion
    var screenOrigin by remember(fullUrl) { mutableStateOf(Offset.Unspecified) }
    var transitionAnchor by remember(fullUrl) { mutableStateOf(if (shared) motionAnchor?.invoke() else null) }
    val transfer = remember(fullUrl) { Animatable(if (shared) 0f else 1f) }
    LaunchedEffect(shared, screenOrigin != Offset.Unspecified, source.width > 0f) {
        if (!shared) transfer.snapTo(1f)
        else if (!closing && screenOrigin != Offset.Unspecified && source.width > 0f && transfer.value < 1f) {
            transfer.animateTo(1f, tween(255))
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
        if (!closing) actions = actions.open()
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
        if (!shared) { dismiss(); return }
        closing = true
        motionJob?.cancel()
        transitionAnchor = if (screenOrigin != Offset.Unspecified) motionAnchor?.invoke() else null
        motionJob = coroutineScope.launch {
            transfer.animateTo(0f, tween(if (transitionAnchor != null) 215 else 135))
            dismiss()
        }
    }
    fun constrain(candidate: ViewerPoint, nextScale: Float): Offset =
        restrictViewerPan(candidate, viewport, source, nextScale).let { Offset(it.x, it.y) }
    fun settleDrag(close: Boolean) {
        if (close && shared) { closeViewer(); return }
        motionJob?.cancel()
        if (close) closing = true
        if (!motion) {
            dragY = 0f
            if (close) dismiss()
            return
        }
        motionJob = coroutineScope.launch {
            Animatable(dragY).animateTo(if (close) viewport.height else 0f, tween(if (close) 160 else 220)) {
                dragY = value
            }
            if (close) dismiss()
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
        if (shared) SideEffect {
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
                .onSizeChanged {
                    viewport = ViewerSize(it.width.toFloat(), it.height.toFloat())
                    offset = constrain(ViewerPoint(offset.x, offset.y), scale)
                    dragY = dragY.coerceAtMost(viewport.height)
                }
                .drawBehind {
                    val progress = dragY / viewport.height.coerceAtLeast(1f)
                    drawRect(Color.Black.copy(alpha = (1f - progress).coerceIn(0f, 1f) * transfer.value))
                }
                .pointerInput(fullUrl) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (!closing && !actions.showMenu && dragY == 0f) {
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
                                        Animatable(initial).animateTo(target, tween(205)) { applyZoom(value) }
                                    }
                                } else applyZoom(target)
                            }
                        },
                        onLongPress = { press ->
                            if (dragY == 0f && isOnViewerMedia(
                                    ViewerPoint(press.x, press.y), viewport, source,
                                    ViewerPoint(offset.x, offset.y), scale,
                                )) openActions()
                        },
                        onTap = { tap ->
                            val fitted = fitViewerImage(viewport, source)
                            val outside = abs(tap.x - viewport.width / 2f) > fitted.width / 2f ||
                                abs(tap.y - viewport.height / 2f) > fitted.height / 2f
                            if (outside && scale <= 1.01f && dragY == 0f && !closing && !actions.showMenu) closeViewer()
                        }
                    )
                }
                .pointerInput(fullUrl) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var hadPinch = false
                        var mode = 0 // undecided, pan/zoom, or downward dismiss
                        var accumulated = Offset.Zero
                        do {
                            val event = awaitPointerEvent()
                            val pointers = event.changes.count { it.pressed }
                            if (pointers == 0) {
                                if (mode == 2 && !closing) settleDrag(dragY >= (viewport.height * .18f).coerceAtLeast(112.dp.toPx()))
                                break
                            }
                            if (closing || actions.showMenu) continue
                            val movement = event.calculatePan()
                            if (pointers > 1) {
                                hadPinch = true
                                if (mode != 1) {
                                    motionJob?.cancel()
                                    dragY = 0f
                                    mode = 1
                                }
                            } else if (mode == 0 && !hadPinch) {
                                accumulated += movement
                                if (accumulated.getDistance() > viewConfiguration.touchSlop) {
                                    motionJob?.cancel()
                                    mode = if (scale > 1.01f) 1
                                        else if (accumulated.y > abs(accumulated.x)) 2 else -1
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
                                dragY = (dragY + movement.y * .78f).coerceAtLeast(0f)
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
                    .offset { IntOffset(0, dragY.roundToInt()) }
                    .graphicsLayer {
                        val anchor = transitionAnchor
                        val fitted = fitViewerImage(viewport, source)
                        val fraction = transfer.value
                        if (shared && anchor != null && screenOrigin != Offset.Unspecified && fitted.width > 0f && fitted.height > 0f) {
                            val towardAnchor = 1f - fraction
                            val startScale = minOf(anchor.width / fitted.width, anchor.height / fitted.height).coerceIn(.015f, 1f)
                            scaleX = scale * fraction + startScale * towardAnchor
                            scaleY = scaleX
                            translationX = offset.x * fraction + (anchor.center.x - screenOrigin.x - viewport.width / 2f) * towardAnchor
                            translationY = offset.y * fraction + (anchor.center.y - screenOrigin.y - viewport.height / 2f - dragY) * towardAnchor
                            alpha = (fraction * 8f).coerceIn(0f, 1f)
                        } else {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                            alpha = fraction
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = fullUrl,
                    contentDescription = "查看大图",
                    contentScale = ContentScale.Fit,
                    onSuccess = {
                        val drawable = it.result.drawable
                        source = ViewerSize(drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
                        offset = constrain(ViewerPoint(offset.x, offset.y), scale)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 顶部液态毛玻璃浮动操作条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .graphicsLayer { alpha = transfer.value }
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

                if(onLocate!=null) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha=0.2f)),contentAlignment=Alignment.Center) {
                        GlassIconButton(onClick={ if(!closing) onLocate() }) {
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
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context).data(imageUrl).allowHardware(false).build()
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
