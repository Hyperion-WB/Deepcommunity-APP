package top.deepcommunity.app.ui.chat

import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Rect
import android.os.Build
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import top.deepcommunity.app.core.media.sessionMedia
import coil.request.repeatCount
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import java.net.URI
import top.deepcommunity.app.core.common.Constants

import top.deepcommunity.app.data.model.commentImagePath

/** Use the same bounded HTTP thumbnail as the gallery. GIFs/stickers stay on their
 * animation path and third-party URLs are never sent to the thumbnail endpoint. */
internal fun timelineMediaUrl(raw: String, sticker: Boolean = false): String {
    if(sticker) return raw
    val path = runCatching {
        val base = URI(Constants.BASE_URL)
        val url = base.resolve(URI(raw))
        url.rawPath?.takeIf {
            url.scheme == base.scheme && url.host.equals(base.host,true) &&
            url.port == base.port && url.userInfo == null && url.rawFragment == null
        }
    }.getOrNull() ?: return raw
    if(path.endsWith(".gif",true) || path.startsWith("/uploads/stickers/",true)) return raw
    return galleryImagePath(path)?.let(::galleryThumbnail) ?: raw
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatTimelineMedia(
    fullUrl: String,
    frame: ChatMediaFrame,
    playVisibleSticker: Boolean = false,
    onOpen: (() -> Unit)? = null,
    onActions: (() -> Unit)? = null,
    onOpenWithAnchor: ((() -> Rect?) -> Unit)? = null,
    alignEnd: Boolean = false,
    cacheSessionMedia: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    var coordinates by remember(fullUrl) { mutableStateOf<LayoutCoordinates?>(null) }
    val anchor: () -> Rect? = {
        coordinates?.takeIf { it.isAttached }?.boundsInWindow()?.takeIf { it.width > 2 && it.height > 2 }?.let {
            val screen = IntArray(2).also(view::getLocationOnScreen)
            val window = IntArray(2).also(view::getLocationInWindow)
            it.translate((screen[0] - window[0]).toFloat(), (screen[1] - window[1]).toFloat())
        }
    }
    val sticker = frame == ChatMediaFrame.Sticker
    val animate = (onOpen != null || onOpenWithAnchor != null) && sticker && Build.VERSION.SDK_INT >= 28 &&
        android.animation.ValueAnimator.areAnimatorsEnabled() &&
        fullUrl.commentImagePath()?.let { it.startsWith("/uploads/stickers/") && it.endsWith(".webp", true) } == true
    // Prefetch can precede visibility. Start one animation per composition, not a new
    // image request on every crossing of the viewport edge.
    var entered by remember(fullUrl, animate) { mutableStateOf(false) }
    LaunchedEffect(playVisibleSticker, animate, fullUrl) {
        if (animate && playVisibleSticker) entered = true
    }
    val density = LocalDensity.current
    val decodeWidth = with(density) { frame.widthDp.dp.roundToPx().coerceAtLeast(1) }
    val decodeHeight = with(density) { frame.heightDp.dp.roundToPx().coerceAtLeast(1) }
    val mediaUrl = remember(fullUrl,sticker) { timelineMediaUrl(fullUrl,sticker) }
    val request = remember(context, mediaUrl, animate, decodeWidth, decodeHeight, cacheSessionMedia) {
        ImageRequest.Builder(context).data(mediaUrl).crossfade(false).apply {
            if (!sticker && cacheSessionMedia) sessionMedia(context)
            if (sticker) setParameter("dc.sticker.decode", if (animate) "timeline-animation" else "timeline-static")
            if (animate) size(480).decoderFactory(ImageDecoderDecoder.Factory()).repeatCount(1)
            else size(decodeWidth, decodeHeight)
        }.build()
    }
    var failed by remember(fullUrl) { mutableStateOf(false) }
    var loaded by remember(fullUrl) { mutableStateOf(false) }
    var aspectRatio by remember(fullUrl) { mutableStateOf<Float?>(null) }
    val visibleSize = chatFittedMediaSize(frame.widthDp.toFloat(), frame.heightDp.toFloat(), aspectRatio)
    val canOpen = onOpen != null || onOpenWithAnchor != null
    Box(
        modifier = modifier.size(frame.widthDp.dp, frame.heightDp.dp),
        contentAlignment = if (alignEnd) Alignment.TopEnd else Alignment.TopStart,
    ) {
        Box(
            modifier = Modifier.size(visibleSize.width.dp, visibleSize.height.dp)
                .clip(if (sticker) RoundedCornerShape(2.dp) else DeepCorners.Media)
                .then(if (onOpenWithAnchor != null) Modifier.onGloballyPositioned { coordinates = it } else Modifier)
                .then(if (canOpen) Modifier.combinedClickable(
                    onClickLabel = "查看图片", onClick = { if (onOpenWithAnchor != null) onOpenWithAnchor(anchor) else onOpen?.invoke() },
                    onLongClickLabel = if (onActions != null) "消息操作" else null, onLongClick = onActions
                ) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (!loaded) Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .38f)),
                contentAlignment = Alignment.Center
            ) {
                if (failed) Text("图片未加载", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Icon(Icons.Outlined.Image, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .55f), modifier = Modifier.size(21.dp))
            }
            if (!animate || entered) AsyncImage(
                model = request,
                contentDescription = if (sticker) "表情" else "图片",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                onState = { state ->
                    failed = state is AsyncImagePainter.State.Error
                    loaded = state is AsyncImagePainter.State.Success
                    if (state is AsyncImagePainter.State.Success && !sticker) {
                        val intrinsic = state.painter.intrinsicSize
                        if (intrinsic.width.isFinite() && intrinsic.height.isFinite() && intrinsic.height > 0f) {
                            aspectRatio = intrinsic.width / intrinsic.height
                        }
                    }
                }
            )
        }
    }
}
