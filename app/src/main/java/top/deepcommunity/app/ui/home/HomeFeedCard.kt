package top.deepcommunity.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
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
import coil.size.Precision
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.component.communityRow
import top.deepcommunity.app.core.designsystem.theme.AccentLike
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.data.model.PostItemDto
import kotlin.math.roundToInt

internal data class VisibleFeedCard(val frame: FeedFrame, val rank: Int)

internal class HomeLayoutMorph(val compact: Boolean, val from: Map<String, VisibleFeedCard>) {
    private val targets = mutableMapOf<String, FeedFrame>()

    // Read only while these few captured cards are animating. Lazy grid
    // placement provides the real destination, including actual text heights.
    fun destination(id: String, grid: LazyGridState): FeedFrame? {
        targets[id]?.let { return it }
        val old = from[id]?.frame ?: return null
        val item = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: return null
        val width = item.size.width.toFloat()
        if (if (compact) width >= old.width else width <= old.width) return null
        return FeedFrame(item.offset.x.toFloat(), item.offset.y.toFloat(), width, item.size.height.toFloat())
            .also { targets[id] = it }
    }
}

internal fun Modifier.feedReflow(
    id: String, morph: HomeLayoutMorph?, grid: LazyGridState, clock: State<Float>,
    photo: Boolean = false, rtl: Boolean = false
): Modifier {
    val run = morph ?: return this
    val shot = run.from[id] ?: return this
    return graphicsLayer {
        val fraction = FeedReflow.localProgress(clock.value, shot.rank)
        if (fraction >= 1f) {
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
        } else {
            val target = run.destination(id, grid)
            if (target != null) {
                val p = FeedReflow.dampedProgress(fraction)
                val card = FeedReflow.transform(shot.frame, target, p)
                val movement = if (photo) FeedReflow.photoTransform(
                    FeedReflow.photo(shot.frame.width, !run.compact, rtl, density),
                    FeedReflow.photo(target.width, run.compact, rtl, density), card, p
                ) else card
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = movement.x
                translationY = movement.y
                scaleX = movement.sx
                scaleY = movement.sy
            } else {
                translationX = 0f
                translationY = 0f
                scaleX = 1f
                scaleY = 1f
            }
        }
    }
}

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
    imageMotion: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val url = remember(post.coverImage, post.displayImage, post.imageUrls) {
        val source = post.imageUrls?.firstOrNull { it.isNotBlank() }
            ?: post.coverImage?.takeIf { it.isNotBlank() }
            ?: post.displayImage?.takeIf { it.isNotBlank() }
        source?.let { if (it.startsWith("https://") || it.startsWith("http://")) it
            else Constants.BASE_URL.trimEnd('/') + "/" + it.trimStart('/') }
    }
    val snippet = remember(post.matchSnippet, post.summary, post.contentMd, post.contentHtml) {
        (post.matchSnippet ?: post.summary ?: post.contentMd ?: post.contentHtml)?.take(500)
            ?.replace(markup, "")?.trim()?.take(145).orEmpty()
    }
    val authorName = post.authorNickname ?: post.authorUsername ?: post.author?.nickname ?: "居民"
    val albumSize = post.imageUrls?.size ?: 0
    val thumbnail = remember(context, url) {
        url?.let {
            // Same request/cache key in both layouts; the full viewer still gets the original.
            ImageRequest.Builder(context).data(it).size(480, 300).precision(Precision.INEXACT)
                .crossfade(false).build()
        }
    }
    Layout(
        modifier = modifier.fillMaxWidth().communityRow().clickable(role = Role.Button, onClick = onPost)
            .padding(12.dp),
        content = {
            if (thumbnail != null && url != null) {
                Box(imageMotion.clip(DeepCorners.Media).background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(role = Role.Button) { onImage(url) }) {
                    AsyncImage(thumbnail, "封面图", Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    if (albumSize > 1) Text(
                        "+${albumSize - 1}", color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                            .clip(DeepCorners.Detail).background(androidx.compose.ui.graphics.Color(0x9C000000))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onAuthor(post.effectiveAuthorUsername, post.effectiveAuthorId) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UserAvatar(post.finalAvatarUrl, authorName, size = 20.dp)
                    Text(authorName, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                    if (!compact) Text(post.createdAt.take(10), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, fontSize = 10.sp)
                }
                val badge = when {
                    post.isPinned -> listOfNotNull("置顶", post.categoryName).joinToString(" · ")
                    post.isEssence -> listOfNotNull("精选", post.categoryName).joinToString(" · ")
                    else -> post.categoryName.orEmpty()
                }
                if (badge.isNotBlank()) Text(badge, color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                Text(
                    post.title, color = MaterialTheme.colorScheme.onSurface,
                    fontSize = if (compact) 15.sp else 18.sp,
                    lineHeight = if (compact) 20.sp else 24.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (snippet.isNotBlank()) Text(snippet, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = if (compact) 12.sp else 14.sp,
                    lineHeight = if (compact) 17.sp else 20.sp,
                    maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.clip(DeepCorners.Detail).clickable(role = Role.Button) {
                        ThemeManager.hapticIfEnabled(haptic)
                        onLike()
                    }.padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (post.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            if (post.isLiked) "取消点赞" else "点赞",
                            Modifier.size(15.dp), tint = if (post.isLiked) AccentLike else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(post.likeCount.toString(), maxLines = 1, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.ChatBubbleOutline, "评论", Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(post.commentCount.toString(), maxLines = 1, fontSize = 11.sp)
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
        val gap = if (picture == null) 0 else 9.dp.roundToPx()
        val copyWidth = if (compact || picture == null) width else (width - picture.width - gap).coerceAtLeast(0)
        val copy = measurables.last().measure(Constraints.fixedWidth(copyWidth))
        val height = if (compact && picture != null) picture.height + gap + copy.height
            else maxOf(copy.height, picture?.height ?: 0)
        layout(width, height) {
            if (picture != null) picture.placeRelative(if (compact) 0 else width - picture.width, 0)
            copy.placeRelative(0, if (compact && picture != null) picture.height + gap else 0)
        }
    }
}
