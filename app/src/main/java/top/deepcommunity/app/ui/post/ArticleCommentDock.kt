package top.deepcommunity.app.ui.post

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.outlined.MoreHoriz
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.DockBackdrop
import top.deepcommunity.app.core.designsystem.component.GlassChassis
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu
import top.deepcommunity.app.core.designsystem.component.GlassContextAction
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.dockGlass
import top.deepcommunity.app.core.designsystem.component.IconAccent
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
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
    composerMotion: Transition<Boolean>,
    backdrop: DockBackdrop?,
    onWrite: () -> Unit,
    onLike: () -> Unit,
    onComments: (() -> Unit)?,
    onCollect: () -> Unit,
    collectPending: Boolean = false,
    collectReceipt: Long = 0,
    onShare: () -> Unit
) {
    val resultHaptic = LocalHapticFeedback.current
    var shownReceipt by rememberSaveable(post.id) { mutableLongStateOf(collectReceipt) }
    LaunchedEffect(collectReceipt) {
        if (collectReceipt > shownReceipt) {
            shownReceipt = collectReceipt
            resultHaptic.givePulse(if (post.isCollected) Pulse.Confirm else Pulse.ToggleOff)
        }
    }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val visibility by composerMotion.animateFloat(
        transitionSpec = { tween(if (targetState) 145 else 205, easing = DeepMotion.glide) },
        label = "article-rail"
    ) { active -> if (active) 0f else 1f }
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
            val fit = articleRailFit(maxWidth.value, density.fontScale)
            val actions = fit.actionsDp.dp
            val input = (maxWidth - actions - gap).coerceAtLeast(0.dp)
            var moreOpen by remember(fit.inlineSlots, writing) { mutableStateOf(false) }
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
                MicroIcon(Icons.Outlined.Edit, null, Modifier.size(19.dp), ink, it)
                if (input.value >= 82f * density.fontScale.coerceAtLeast(1f)) {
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
                if (fit.inlineSlots >= 3) RailButton(
                    (if (liked) "取消点赞" else "点赞") + "，${post.likeCount} 个赞",
                    Modifier.weight(1f),
                    if (writing) null else onLike, if (liked) Pulse.ToggleOff else Pulse.ToggleOn, selectedState = liked
                ) {
                    CountGlyph(Icons.Outlined.FavoriteBorder, post.likeCount, if (liked) AccentLike else ink,
                        it, Icons.Filled.Favorite, liked, IconAccent.Heart)
                }
                RailButton("跳到评论区，$count 条评论", Modifier.weight(1f),
                    if (writing) null else onComments, Pulse.Selection) {
                    CountGlyph(Icons.Outlined.ChatBubbleOutline, count, ink, it, accent = IconAccent.Comment)
                }
                if (fit.inlineSlots == 4) {
                    RailButton(if (collectPending) "正在更新收藏" else if (saved) "已收藏，管理收藏夹" else "收藏", Modifier.weight(1f),
                        if (writing || collectPending) null else onCollect, pulse = null, selectedState = saved) {
                        CountGlyph(Icons.Outlined.BookmarkBorder, null, if (saved) AccentCollect else ink,
                            it, Icons.Filled.Bookmark, saved, IconAccent.Bookmark)
                    }
                    RailButton("分享帖子", Modifier.weight(1f), if (writing) null else onShare) {
                        CountGlyph(Icons.Outlined.Share, null, ink, it, accent = IconAccent.Share)
                    }
                } else {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        RailButton("更多帖子操作", Modifier.fillMaxWidth(), if (writing) null else { { moreOpen = true } }) {
                            CountGlyph(Icons.Outlined.MoreHoriz, null, ink, it)
                        }
                        GlassContextMenu(moreOpen, { moreOpen = false }, "更多帖子操作") {
                            if (fit.inlineSlots < 3) {
                                GlassContextAction(if (liked) "取消点赞" else "点赞",
                                    icon = {
                                        if (liked) Icon(Icons.Filled.Favorite, null, tint = AccentLike)
                                        else Icon(Icons.Outlined.FavoriteBorder, null)
                                    },
                                    onClick = { moreOpen = false; onLike() })
                            }
                            GlassContextAction(if (collectPending) "正在更新收藏" else if (saved) "管理收藏夹" else "收藏到…",
                                icon = { Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null) },
                                onClick = { if (!collectPending) { moreOpen = false; onCollect() } })
                            GlassContextAction("分享帖子", icon = { Icon(Icons.Outlined.Share, null) },
                                onClick = { moreOpen = false; onShare() })
                        }
                    }
                }
            }
        }
    }
}

/** Every action has the same icon slot and the same count slot, including actions without a count. */
@Composable
private fun CountGlyph(
    icon: ImageVector, count: Int?, ink: Color, pressure: State<Float>,
    filled: ImageVector? = null, selected: Boolean = false, accent: IconAccent = IconAccent.Plain
) {
    val label = count?.let { if (it > 999) "999+" else it.coerceAtLeast(0).toString() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MicroIcon(icon, null, Modifier.size(21.dp), ink, pressure, filled, selected, accent)
        Text(
            label ?: "0", fontSize = 10.sp, lineHeight = 13.sp,
            color = if (label == null) Color.Transparent else ink,
            maxLines = 1, overflow = TextOverflow.Clip, softWrap = false
        )
    }
}

@Composable
private fun RailButton(
    label: String,
    modifier: Modifier,
    onClick: (() -> Unit)?,
    pulse: Pulse? = Pulse.Click,
    selectedState: Boolean? = null,
    content: @Composable (State<Float>) -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressure = rememberMicroIconPress(source, onClick != null)
    val haptics = LocalHapticFeedback.current
    Box(
        modifier.fillMaxHeight().clickable(
            interactionSource = source, indication = null, enabled = onClick != null, role = Role.Button
        ) {
            pulse?.let { haptics.givePulse(it) }
            onClick?.invoke()
        },
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier.clearAndSetSemantics {
                contentDescription = label
                if (selectedState != null) selected = selectedState
            }.graphicsLayer { alpha = if (onClick == null) .5f else 1f },
            verticalAlignment = Alignment.CenterVertically
        ) { content(pressure) }
    }
}
