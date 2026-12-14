package top.deepcommunity.app.ui.post

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.DockBackdrop
import top.deepcommunity.app.core.designsystem.component.GlassChassis
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.dockGlass
import top.deepcommunity.app.core.designsystem.theme.AccentCollect
import top.deepcommunity.app.core.designsystem.theme.AccentLike
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.PostItemDto

/** Two independent touch surfaces, one narrow sample of the article underneath. */
@Composable
internal fun ArticleCommentDock(
    post: PostItemDto,
    count: Int,
    hasDraft: Boolean,
    replying: Boolean,
    writing: Boolean,
    backdrop: DockBackdrop?,
    onWrite: () -> Unit,
    onLike: () -> Unit,
    onComments: (() -> Unit)?,
    onCollect: () -> Unit,
    onShare: () -> Unit
) {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val visibility by animateFloatAsState(
        if (writing) 0f else 1f, tween(if (writing) 95 else 180, easing = DeepMotion.glide),
        label = "article-rail"
    )
    val density = LocalDensity.current
    val ink = MaterialTheme.colorScheme.onSurface
    val writeLabel = when {
        replying -> "写回复"
        hasDraft -> "继续写"
        else -> "写评论"
    }
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            Modifier.widthIn(max = 680.dp).fillMaxWidth().height(54.dp).graphicsLayer {
                alpha = visibility
                translationY = 8.dp.toPx() * (1f - visibility)
            }
        ) {
            val gap = 8.dp
            val actions = (maxWidth * .61f).coerceIn(192.dp, 256.dp)
                .coerceAtMost((maxWidth - 48.dp - gap).coerceAtLeast(0.dp))
            val input = (maxWidth - actions - gap).coerceAtLeast(0.dp)
            val stacked = actions < 216.dp || density.fontScale > 1.18f
            val writeTouch = rememberArticleGlassContact(enabled = !writing)
            val actionsTouch = rememberArticleGlassContact(enabled = !writing)
            val dark = DeepTheme.extended.dark
            val writePill = Modifier.width(input).fillMaxHeight().align(Alignment.CenterStart)
            val actionsPill = Modifier.width(actions).fillMaxHeight().align(Alignment.CenterEnd)
            GlassChassis(writePill.articleGlassDeform(writeTouch, ArticleGlassFace.Rail), GlassPlane.Composer)
            GlassChassis(actionsPill.articleGlassDeform(actionsTouch, ArticleGlassFace.Rail), GlassPlane.Composer)
            if (backdrop != null) {
                // Sample once across both pills. Two independent centered samples
                // would duplicate the middle of the page in two unrelated places.
                val mask = remember(density, input, actions) {
                    val editPx = with(density) { input.toPx() }
                    val controlsPx = with(density) { actions.toPx() }
                    GenericShape { size, direction ->
                        val first = if (direction == LayoutDirection.Ltr) editPx else controlsPx
                        val second = if (direction == LayoutDirection.Ltr) controlsPx else editPx
                        val r = CornerRadius(size.height / 2f)
                        addRoundRect(RoundRect(Rect(0f, 0f, first, size.height), r))
                        addRoundRect(RoundRect(Rect(size.width - second, 0f, size.width, size.height), r))
                    }
                }
                Box(Modifier.matchParentSize().clip(mask).dockGlass(backdrop, nav + 10.dp, dark, corner = null))
            }
            // Keep the sampled pixels and hit rectangles steady; the material
            // and white light on top are free to bulge under either capsule.
            Box(writePill.articleGlassDeform(writeTouch, ArticleGlassFace.Rail)
                .articleGlassGlint(writeTouch, dark, ArticleGlassFace.Rail))
            Box(actionsPill.articleGlassDeform(actionsTouch, ArticleGlassFace.Rail)
                .articleGlassGlint(actionsTouch, dark, ArticleGlassFace.Rail))
            RailButton(
                writeLabel, writePill.observeArticleGlass(writeTouch),
                if (writing) null else onWrite, Pulse.Selection
            ) {
                Icon(Icons.Outlined.Edit, null, Modifier.size(19.dp), tint = ink)
                if (input >= 82.dp) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        writeLabel, color = ink, fontSize = 14.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                actionsPill.observeArticleGlass(actionsTouch),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val liked = post.isLiked
                val saved = post.isCollected
                RailButton(
                    (if (liked) "取消点赞" else "点赞") + "，${post.likeCount} 个赞",
                    Modifier.weight(if (stacked) 1f else 1.2f),
                    if (writing) null else onLike, if (liked) Pulse.ToggleOff else Pulse.ToggleOn
                ) {
                    CountGlyph(
                        if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        post.likeCount, if (liked) AccentLike else ink, stacked
                    )
                }
                RailButton("跳到评论区，$count 条评论", Modifier.weight(if (stacked) 1f else 1.2f),
                    if (writing) null else onComments, Pulse.Selection) {
                    CountGlyph(Icons.Outlined.ChatBubbleOutline, count, ink, stacked)
                }
                RailButton(if (saved) "取消收藏" else "收藏", Modifier.weight(1f),
                    if (writing) null else onCollect, if (saved) Pulse.ToggleOff else Pulse.ToggleOn) {
                    Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        null, Modifier.size(22.dp), tint = if (saved) AccentCollect else ink)
                }
                RailButton("分享海报", Modifier.weight(1f), if (writing) null else onShare) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(21.dp), tint = ink)
                }
            }
        }
    }
}

@Composable
private fun CountGlyph(icon: ImageVector, count: Int, ink: Color, stacked: Boolean) {
    val label = if (count > 999) "999+" else count.coerceAtLeast(0).toString()
    if (stacked || label.length > 2) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(20.dp), tint = ink)
            Text(label, fontSize = 10.sp, lineHeight = 12.sp, color = ink, maxLines = 1)
        }
    } else {
        Icon(icon, null, Modifier.size(21.dp), tint = ink)
        Spacer(Modifier.width(3.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ink, maxLines = 1)
    }
}

@Composable
private fun RailButton(
    label: String,
    modifier: Modifier,
    onClick: (() -> Unit)?,
    pulse: Pulse = Pulse.Click,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pressure by animateFloatAsState(if (pressed) 1f else 0f,
        if (pressed) tween(78) else spring(dampingRatio = .59f, stiffness = 460f, visibilityThreshold = .003f),
        label = "article-button-settle")
    val haptics = LocalHapticFeedback.current
    Box(
        modifier.fillMaxHeight().clickable(
            interactionSource = source, indication = null, enabled = onClick != null, role = Role.Button
        ) {
            haptics.givePulse(pulse)
            onClick?.invoke()
        },
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = label }.graphicsLayer {
                val depth = pressure.coerceIn(-.22f, 1f)
                scaleX = 1f - .12f * depth
                scaleY = 1f - .15f * depth
                translationY = 1.65.dp.toPx() * depth
                alpha = if (onClick == null) .5f else 1f
            },
            verticalAlignment = Alignment.CenterVertically
        ) { content() }
    }
}
