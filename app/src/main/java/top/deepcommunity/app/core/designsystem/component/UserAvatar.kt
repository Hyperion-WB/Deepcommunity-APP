package top.deepcommunity.app.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import top.deepcommunity.app.core.media.AvatarFaceOnly
import top.deepcommunity.app.core.media.bindArtworkOwner
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/**
 * 社区高质感统一头像组件
 * 自动处理绝对/相对 URL 拼接、加载中骨架、加载失败降级为首字母极简头像
 */
@Composable
fun UserAvatar(
    avatarUrl: String?,
    displayName: String?,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    borderWidth: Dp = 0.5.dp,
    // Explicitly supplied by verified profile surfaces only. Group/chat avatars remain plain.
    frameCode: String? = null,
) {
    val frameUrl = remember(frameCode) { avatarFrameArtUrl(frameCode) }
    if (frameUrl == null) {
        AvatarFace(avatarUrl, displayName, modifier, size, borderWidth)
        return
    }
    val context = LocalContext.current
    val art = remember(frameUrl, context) { ImageRequest.Builder(context).data(frameUrl).crossfade(false).build() }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        AvatarFace(avatarUrl, displayName, Modifier, size * .735f, if (frameCode == "year_2027") 0.dp else borderWidth)
        AsyncImage(model = art, contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

@Composable
private fun AvatarFace(avatarUrl: String?, displayName: String?, modifier: Modifier, size: Dp, borderWidth: Dp) {
    val fullUrl = remember(avatarUrl) { fullAvatarUrl(avatarUrl) }
    val context = LocalContext.current
    val faceRequest = remember(fullUrl, context) { fullUrl?.let {
        ImageRequest.Builder(context).data(it).tag(AvatarFaceOnly::class.java, AvatarFaceOnly).bindArtworkOwner(context).crossfade(false).build()
    } }
    var loaded by remember(fullUrl) { mutableStateOf(false) }
    val initial = (displayName?.trim()?.firstOrNull() ?: 'D').uppercaseChar().toString()
    Box(
        modifier = modifier.size(size).clip(CircleShape)
            .border(borderWidth, DeepTheme.extended.border, CircleShape)
            .background(DeepTheme.extended.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        if (!loaded) DefaultFallbackAvatar(initial, size)
        if (!fullUrl.isNullOrBlank()) {
            AsyncImage(
                model = faceRequest, contentDescription = displayName,
                modifier = Modifier.size(size), contentScale = ContentScale.Crop,
                onSuccess = { loaded = true }, onError = { loaded = false }
            )
        }
    }
}

@Composable
private fun DefaultFallbackAvatar(initial: String, size: Dp) {
    Text(
        text = initial,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        fontSize = (size.value * 0.44f).sp,
        fontWeight = FontWeight.Bold
    )
}

private fun fullAvatarUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    return if (url.startsWith("http://") || url.startsWith("https://")) {
        url
    } else {
        Constants.BASE_URL.trimEnd('/') + "/" + url.trimStart('/')
    }
}
