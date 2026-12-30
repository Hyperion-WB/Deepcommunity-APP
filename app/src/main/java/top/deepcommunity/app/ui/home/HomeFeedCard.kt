package top.deepcommunity.app.ui.home

import top.deepcommunity.app.core.designsystem.component.glyphClickable
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import top.deepcommunity.app.core.designsystem.component.IconAccent
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.ui.navigation.postCardSharedMotion
import top.deepcommunity.app.ui.navigation.LocalPostCardMotion
import top.deepcommunity.app.ui.navigation.PostHeroPreview
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.outlined.Article
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import top.deepcommunity.app.core.media.sessionMedia
import top.deepcommunity.app.core.media.artworkThumbnailUrl
import coil.size.Precision
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.component.communityRow
import top.deepcommunity.app.core.designsystem.theme.AccentLike
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.data.model.PostItemDto
import kotlin.math.roundToInt

private val markup = Regex("<[^>]*>")

@Composable
internal fun HomeFeedCard(
    post: PostItemDto,
    compact: Boolean,
    onPost: () -> Unit,
    onLike: () -> Unit,
    onImage: (String) -> Unit,
    onAuthor: (String?, String?) -> Unit,
    modifier: Modifier = Modifier,
    showReplyTime: Boolean = false,
    coverPixels: Int = 640,
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember(post.id) { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) CompactFeedPolicy.PRESS_SCALE else 1f,
        animationSpec = DeepMotion.press(pressed),
        label = "feed-card-press"
    )
    val palette = MaterialTheme.colorScheme
    val paper = palette.surfaceVariant
    val accent = palette.primary
    val context = LocalContext.current
    val url = remember(post.coverImage, post.displayImage, post.imageUrls) { feedCoverUrl(post) }
    val snippet = remember(post.matchSnippet, post.summary, post.contentMd, post.contentHtml) {
        (post.matchSnippet ?: post.summary ?: post.contentMd ?: post.contentHtml)?.take(500)
            ?.replace(markup, "")?.trim()?.take(145).orEmpty()
    }
    val authorName = post.authorNickname ?: post.authorUsername ?: post.author?.nickname ?: "居民"
    val albumSize = post.imageUrls?.size ?: 0
    val derivative = remember(url, coverPixels) { url?.let { artworkThumbnailUrl(it, coverPixels) } }
    var useOriginal by remember(url, coverPixels) { mutableStateOf(false) }
    val thumbnail = remember(context, url, coverPixels, derivative, useOriginal) {
        url?.let {
            ImageRequest.Builder(context).data(if (useOriginal) it else derivative ?: it)
                .sessionMedia(context).size(coverPixels, coverPixels * 5 / 8).precision(Precision.INEXACT)
                .crossfade(false).build()
        }
    }
    // Only the small derivative is warmed. Wide cards upgrade to a crisp
    // derivative on visibility, but can paint the already-local preview immediately.
    val preview = remember(context, url, coverPixels) {
        if (coverPixels <= 320) null else url?.let(::artworkThumbnailUrl)?.let {
            ImageRequest.Builder(context).data(it).sessionMedia(context).size(320, 320)
                .networkCachePolicy(CachePolicy.DISABLED).crossfade(false).build()
        }
    }
    val hero = LocalPostCardMotion.current
    val peek = LocalPostPeek.current
    fun canTap() = peek?.controller?.selection == null
    Layout(
        modifier = modifier.fillMaxWidth().then(if (url != null) Modifier.postCardSharedMotion(post.id) else Modifier)
            // The hit bounds, nested actions and shared origin stay fixed;
            // only the drawn card reacts to the press.
            .postPeekSource(post, home = true)
            .clickable(interaction, indication = null, role = Role.Button) {
                // A stationary long press may hand an up event to the nested tap handler.
                // Read the live controller, not a cached composition flag.
                if (canTap()) {
                    hero?.capture?.invoke(PostHeroPreview(post.id, post.title, url))
                    onPost()
                }
            }
            .graphicsLayer { scaleX = press; scaleY = press }
            .communityRow()
            .drawWithCache {
                val gleam = Brush.linearGradient(
                    listOf(Color.White, Color.Transparent, accent.copy(alpha = .4f)),
                    end = Offset(size.width, size.height)
                )
                onDrawWithContent {
                    drawContent()
                    val strength = CompactFeedPolicy.sheen(press)
                    if (strength > 0f) drawRect(gleam, alpha = strength)
                }
            }
            .padding(12.dp),
        content = {
            if (thumbnail != null && url != null) {
                Box(Modifier.clip(DeepCorners.Media).background(MaterialTheme.colorScheme.surfaceVariant)
                    .glyphClickable { if (canTap()) onImage(url) }) {
                    var fullLoaded by remember(url, coverPixels) { mutableStateOf(false) }
                    if (!fullLoaded && preview != null)
                        AsyncImage(preview, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    AsyncImage(thumbnail, "封面图", Modifier.matchParentSize(), contentScale = ContentScale.Crop,
                        onSuccess = { fullLoaded = true }, onError = { error ->
                            fullLoaded = false
                            // Older public post uploads can already be R2-only; this
                            // endpoint may legitimately have no local thumbnail. Use
                            // the original URL the same post exposed before this update.
                            // Never substitute after access denial or general network error.
                            if (!useOriginal && derivative != null &&
                                generateSequence(error.result.throwable) { it.cause }
                                    .any { it is coil.network.HttpException && it.response.code == 404 }) {
                                useOriginal = true
                            }
                        })
                    if (albumSize > 1) Text(
                        "+${albumSize - 1}", color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                            .clip(DeepCorners.Detail).background(androidx.compose.ui.graphics.Color(0x9C000000))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            } else if (compact) {
                // No fake image or second click target: a readable editorial
                // tile uses the identical space as a photo.
                Box(
                    Modifier.clip(DeepCorners.Media).background(
                        Brush.linearGradient(listOf(accent.copy(alpha = .13f), paper))
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Article, null, Modifier.size(30.dp), tint = accent.copy(alpha = .76f))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = if (compact) 30.dp else 0.dp)
                        .glyphClickable { if (canTap()) onAuthor(post.effectiveAuthorUsername, post.effectiveAuthorId) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UserAvatar(post.finalAvatarUrl, authorName, size = 20.dp)
                    Text(authorName, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, lineHeight = 18.sp)
                    if (!compact) Text(post.createdAt.take(10), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, fontSize = 10.sp)
                }
                if (showReplyTime) ReplyTimeLabel(post.lastReplyAt, compact)
                val badge = when {
                    post.isPinned -> listOfNotNull("置顶", post.categoryName).joinToString(" · ")
                    post.isEssence -> listOfNotNull("精选", post.categoryName).joinToString(" · ")
                    else -> post.categoryName.orEmpty()
                }
                if (badge.isNotBlank()) Text(badge, color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, lineHeight = 16.sp)
                Text(
                    post.title, modifier = Modifier.postCardSharedMotion(post.id, "title"), color = MaterialTheme.colorScheme.onSurface,
                    fontSize = if (compact) 15.sp else 18.sp,
                    lineHeight = if (compact) 20.sp else 24.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (snippet.isNotBlank()) Text(snippet, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = if (compact) 12.sp else 14.sp,
                    lineHeight = if (compact) 17.sp else 20.sp,
                    maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis)
                if (compact) Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.heightIn(min = if (compact) 40.dp else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val iconSource = remember { MutableInteractionSource() }
                    val iconSignal = rememberMicroIconPress(iconSource)
                    Row(Modifier.clip(DeepCorners.Detail).clickable(
                        interactionSource = iconSource, indication = androidx.compose.foundation.LocalIndication.current,
                        role = Role.Button
                    ) {
                        ThemeManager.hapticIfEnabled(haptic)
                        if (canTap()) onLike()
                    }.padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        MicroIcon(Icons.Outlined.FavoriteBorder, if (post.isLiked) "取消点赞" else "点赞",
                            Modifier.size(15.dp), if (post.isLiked) AccentLike else MaterialTheme.colorScheme.onSurfaceVariant,
                            iconSignal, Icons.Filled.Favorite, post.isLiked, IconAccent.Heart)
                        Text(post.likeCount.toString(), maxLines = 1, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.ChatBubbleOutline, "评论", Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(post.commentCount.toString(), maxLines = 1, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val picture = if (measurables.size == 2) {
            val geometry = FeedReflow.photo(width.toFloat() + 24.dp.toPx(), compact, false, density)
            measurables[0].measure(Constraints.fixed(geometry.width.roundToInt().coerceIn(1, width.coerceAtLeast(1)),
                geometry.height.roundToInt().coerceAtLeast(1)))
        } else null
        val gap = if (picture == null) 0 else CompactFeedPolicy.GUTTER_DP.dp.roundToPx()
        val copyWidth = if (compact || picture == null) width else (width - picture.width - gap).coerceAtLeast(0)
        val copyConstraints = if (compact) {
            Constraints.fixed(copyWidth, (CompactFeedPolicy.bodyHeightDp(fontScale) + if (showReplyTime) 21f * fontScale else 0f).dp.roundToPx())
        } else Constraints.fixedWidth(copyWidth)
        val copy = measurables.last().measure(copyConstraints)
        val height = if (compact && picture != null) picture.height + gap + copy.height
            else maxOf(copy.height, picture?.height ?: 0)
        layout(width, height) {
            if (picture != null) picture.placeRelative(if (compact) 0 else width - picture.width, 0)
            copy.placeRelative(0, if (compact && picture != null) picture.height + gap else 0)
        }
    }
}

internal fun feedCoverUrl(post: PostItemDto): String? {
    val source = post.imageUrls?.firstOrNull { it.isNotBlank() }
        ?: post.coverImage?.takeIf { it.isNotBlank() }
        ?: post.displayImage?.takeIf { it.isNotBlank() }
    return source?.let { if (it.startsWith("https://") || it.startsWith("http://")) it
        else Constants.BASE_URL.trimEnd('/') + "/" + it.trimStart('/') }
}
