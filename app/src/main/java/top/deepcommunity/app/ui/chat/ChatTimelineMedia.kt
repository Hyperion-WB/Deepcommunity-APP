package top.deepcommunity.app.ui.chat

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import coil.request.repeatCount
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.data.model.commentImagePath

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatTimelineMedia(
    fullUrl: String,
    frame: ChatMediaFrame,
    playVisibleSticker: Boolean = false,
    onOpen: (() -> Unit)? = null,
    onActions: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sticker = frame == ChatMediaFrame.Sticker
    val animate = onOpen != null && sticker && Build.VERSION.SDK_INT >= 28 &&
        android.animation.ValueAnimator.areAnimatorsEnabled() &&
        fullUrl.commentImagePath()?.let { it.startsWith("/uploads/stickers/") && it.endsWith(".webp", true) } == true
    // Prefetch can precede visibility. Start one animation per composition, not a new
    // image request on every crossing of the viewport edge.
    var entered by remember(fullUrl, animate) { mutableStateOf(false) }
    LaunchedEffect(playVisibleSticker, animate, fullUrl) {
        if (animate && playVisibleSticker) entered = true
    }
    val request = remember(context, fullUrl, animate) {
        ImageRequest.Builder(context).data(fullUrl).crossfade(false).apply {
            if (animate) size(480).decoderFactory(ImageDecoderDecoder.Factory()).repeatCount(1)
        }.build()
    }
    var failed by remember(fullUrl) { mutableStateOf(false) }
    var loaded by remember(fullUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier.size(frame.widthDp.dp, frame.heightDp.dp)
            .clip(if (sticker) RoundedCornerShape(2.dp) else DeepCorners.Media)
            .then(if (onOpen != null) Modifier.combinedClickable(
                onClickLabel = "查看图片", onClick = onOpen,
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
            }
        )
    }
}
