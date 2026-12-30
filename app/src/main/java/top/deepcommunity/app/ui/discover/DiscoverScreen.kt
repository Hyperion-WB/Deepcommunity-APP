package top.deepcommunity.app.ui.discover

import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import androidx.compose.foundation.interaction.MutableInteractionSource
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.itemsIndexed
import top.deepcommunity.app.core.designsystem.component.contentWave
import top.deepcommunity.app.core.designsystem.component.rememberContentWave
import top.deepcommunity.app.core.designsystem.theme.DeepMotion

import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.communityRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.platform.LocalDensity
import top.deepcommunity.app.core.common.adaptiveCardColumns
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.FilterChip
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Topic
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassSearchField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.CategoryDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.ui.navigation.Screen

private sealed interface ToolboxTarget {
    data class NativeRoute(val route: String) : ToolboxTarget
    data class WebTab(val tab: String) : ToolboxTarget
}

private data class ToolboxEntry(
    val title: String,
    val subtitle: String,
    val target: ToolboxTarget,
    val icon: ImageVector
)

private val COMMUNITY_TOOLBOX_ITEMS = listOf(
    ToolboxEntry("习惯打卡", "每日自律追踪", ToolboxTarget.NativeRoute(Screen.HabitCheckin.route), Icons.Outlined.FactCheck),
    ToolboxEntry("社区书架", "精选技术藏书", ToolboxTarget.NativeRoute(Screen.Bookshelf.route), Icons.Outlined.AutoStories),
    ToolboxEntry("友链导航", "极客站点推荐", ToolboxTarget.NativeRoute(Screen.FriendLinks.route), Icons.Outlined.Link),
    ToolboxEntry("反馈建议", "问题与优化", ToolboxTarget.NativeRoute(Screen.Feedback.route), Icons.Outlined.Feedback),
    ToolboxEntry("帮助中心", "使用指南 FAQ", ToolboxTarget.NativeRoute(Screen.HelpCenter.route), Icons.Outlined.HelpOutline),
    ToolboxEntry("社区规范", "公约与免责", ToolboxTarget.NativeRoute(Screen.Rules.route), Icons.Outlined.Gavel),
    ToolboxEntry("社区菜园", "种植、照料与收获", ToolboxTarget.NativeRoute(Screen.NativeFarm.route), Icons.Outlined.Eco),
    ToolboxEntry("D小妹旅行邮局", "离线旅行 · 收集明信片", ToolboxTarget.NativeRoute(Screen.TravelOffice.route), Icons.Outlined.MailOutline),
    ToolboxEntry("全站祝福墙", "限时祝福 · 往期留言", ToolboxTarget.NativeRoute(Screen.BlessingHistory.createRoute()), Icons.Outlined.FavoriteBorder)
)

@Composable
fun DiscoverScreen(
    onBackClick: (() -> Unit)? = null,
    onPostClick: (String) -> Unit = {},
    onNavigateRoute: (String) -> Unit = {},
    onOpenWebPage: (url: String, title: String) -> Unit = { _, _ -> },
    viewModel: DiscoverViewModel = hiltViewModel(),
    removedPostId: String = "",
    removedPostHandled: (String) -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsState()
    // A retained list is already visible on return; don't replay its arrival wave.
    val animateInitialResults = remember { uiState.posts.isEmpty() }
    val searchWave = rememberContentWave(animateInitialResults, uiState.posts.isNotEmpty())
    val listState = rememberLazyListState()
    val location = listOf(uiState.selectedCategory?.id?.toString().orEmpty(),
        uiState.searchQuery.trim(), uiState.sort, uiState.range.orEmpty())
    var previousLocation by remember { mutableStateOf(location) }
    LaunchedEffect(location) {
        if (previousLocation != location) {
            listState.requestScrollToItem(uiState.restoredIndex, uiState.restoredOffset)
            previousLocation = location
        }
    }
    LaunchedEffect(removedPostId) {
        if (removedPostId.isNotBlank()) {
            viewModel.invalidateRemovedPost(removedPostId)
            removedPostHandled(removedPostId)
        }
    }
    val isFiltering = uiState.searchQuery.isNotBlank() || uiState.selectedCategory != null
    fun rememberAnchor() = viewModel.recordScrollAnchor(uiState, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)

    BoxWithConstraints(Modifier.fillMaxSize().communityCanvas().statusBarsPadding().imePadding(),
        contentAlignment = Alignment.TopCenter) {
    val contentWidth = minOf(maxWidth.value, 1200f)
    val scale = LocalDensity.current.fontScale
    val landscape = LocalTabletWindow.current.compactLandscape
    val wideHeader = contentWidth >= (if (landscape) 580f else 750f) + (scale.coerceIn(1f, 2f) - 1f) * 200f
    val gridColumns = adaptiveCardColumns(contentWidth - (if (wideHeader) 48f else 36f), scale)
    val header: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            if (onBackClick != null) {
                GlassBackButton(onClick = onBackClick)
                Spacer(modifier = Modifier.width(4.dp))
            }
            Column {
                Text("发现", style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground)
                if (wideHeader && !landscape) Text("技术话题与社区百宝箱", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val search: @Composable (Modifier) -> Unit = { modifier ->
        GlassSearchField(
            value = uiState.searchQuery,
            onValueChange = { rememberAnchor(); viewModel.onSearchQueryChange(it) },
            modifier = modifier,
            hint = "搜索技术话题、文章或关键词…"
        )
    }
    Column(Modifier.widthIn(max = 1200.dp).fillMaxSize().padding(horizontal = if (wideHeader) 24.dp else 18.dp)) {
        Spacer(modifier = Modifier.height(if (landscape) 5.dp else if (wideHeader) 15.dp else 8.dp))
        if (wideHeader) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically) {
                header(Modifier.weight(1f))
                search(Modifier.weight(1.3f))
            }
            Spacer(modifier = Modifier.height(if (landscape) 8.dp else 18.dp))
        } else {
            header(Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
            search(Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(14.dp))
        }

        FeatheredLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isFiltering) {
                // 筛选状态栏
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val filterDesc = buildString {
                            uiState.selectedCategory?.let { append("分区：${it.name}") }
                            if (uiState.searchQuery.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append("搜索「${uiState.searchQuery.trim()}」")
                            }
                        }
                        Text(
                            text = filterDesc + (uiState.total?.let { " · 共 $it 篇" } ?: ""),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "返回全部",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(DeepCorners.Detail)
                                .clickable { rememberAnchor(); viewModel.clearFilter() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                item {
                    Column {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val sorts = listOf("latest" to "最新", "hot" to "热门", "comments" to "评论最多", "recent_replies" to "最近回复", "oldest" to "最早")
                            val choices = if (uiState.searchQuery.isBlank()) sorts else listOf("relevance" to "相关度") + sorts
                            items(choices) { (key, label) ->
                                FilterChip(uiState.sort == key, { rememberAnchor(); viewModel.sortBy(key) }, { Text(label) })
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(null to "全部时间", "week" to "近一周", "month" to "近一月", "year" to "近一年")) { (key, label) ->
                                FilterChip(uiState.range == key, { rememberAnchor(); viewModel.timeRange(key) }, { Text(label) })
                            }
                        }
                    }
                }

                if (uiState.isPostsLoading && uiState.posts.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassWaitingMark(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else if (uiState.posts.isEmpty() && uiState.errorMessage == null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "暂无匹配的文章内容",
                                fontSize = 13.sp,
                                color = DeepTheme.extended.textTertiary
                            )
                        }
                    }
                } else {
                    itemsIndexed(uiState.posts, key = { _, post -> post.id }, contentType = { _, _ -> "post" }) { index, post ->
                        DiscoverPostItemCard(
                            post = post,
                            showReplyTime = uiState.sort == "recent_replies",
                            onClick = { onPostClick(post.id) },
                            modifier = Modifier.animateItem(fadeInSpec = tween(140), fadeOutSpec = null,
                                placementSpec = tween(205, easing = DeepMotion.glide)).contentWave(searchWave, index)
                        )
                    }
                }
                if (uiState.errorMessage != null || (uiState.hasMore && uiState.posts.isNotEmpty())) {
                    item {
                        TextButton(onClick = viewModel::loadMore, enabled = !uiState.isPostsLoading, modifier = Modifier.fillMaxWidth()) {
                            Text(when {
                                uiState.isPostsLoading -> "加载中…"
                                uiState.errorMessage != null -> "加载失败，点此重试"
                                else -> "加载更多"
                            })
                        }
                    }
                }
            } else {
                if (uiState.categoriesError != null) {
                    item {
                        TextButton(onClick = viewModel::loadCategories) { Text("分区加载失败，点此重试") }
                    }
                }
                // 社区百宝箱（网页融合能力）
                item {
                    Text(
                        text = "社区百宝箱",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(COMMUNITY_TOOLBOX_ITEMS.chunked(gridColumns), key = { "tool:" + it.first().title }, contentType = { "tools" }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { entry ->
                            ToolboxGridCard(
                                entry = entry,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    ThemeManager.hapticIfEnabled(haptic)
                                    when (val target = entry.target) {
                                        is ToolboxTarget.NativeRoute -> onNavigateRoute(target.route)
                                        is ToolboxTarget.WebTab -> onOpenWebPage("${Constants.BASE_URL}?tab=${target.tab}", entry.title)
                                    }
                                }
                            )
                        }
                        if (gridColumns > rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "技术分区",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (uiState.isLoading && uiState.categories.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassWaitingMark(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else {
                    items(uiState.categories.chunked(gridColumns), key = { "category:" + it.first().id }, contentType = { "categories" }) { rowCats ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowCats.forEach { cat ->
                                CategoryGridCard(
                                    category = cat,
                                    modifier = Modifier.weight(1f),
                                    onClick = { rememberAnchor(); viewModel.selectCategory(cat) }
                                )
                            }
                            if (gridColumns > rowCats.size) {
                                Spacer(modifier = Modifier.weight(1f))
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
private fun ToolboxGridCard(
    entry: ToolboxEntry,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(modifier = modifier.communityRow().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(DeepTheme.extended.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.subtitle,
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val snippetTags = Regex("<[^>]*>")

@Composable
private fun DiscoverPostItemCard(
    post: PostItemDto,
    showReplyTime: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snippet = remember(post) {
        val raw = post.matchSnippet ?: post.summary ?: post.contentMd ?: post.contentHtml ?: ""
        raw.take(512).replace(snippetTags, "").replace("\n", " ").trim()
    }
    Box(modifier = modifier.fillMaxWidth().communityRow().clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = post.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (snippet.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = snippet,
                    fontSize = 12.sp,
                    color = DeepTheme.extended.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showReplyTime) top.deepcommunity.app.ui.home.ReplyTimeLabel(post.lastReplyAt, false)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = post.authorNickname ?: post.author?.nickname ?: post.authorUsername ?: post.author?.username ?: "极客用户",
                    modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary
                )
                Text(
                    text = "❤ ${post.likeCount} · 💬 ${post.commentCount}",
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary
                )
            }
        }
    }
}

@Composable
private fun CategoryGridCard(
    category: CategoryDto,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val touch = remember { MutableInteractionSource() }
    val ink = rememberMicroIconPress(touch)
    Box(
        modifier = modifier
            .communityRow()
            .clickable(interactionSource = touch, indication = null, onClick = onClick)
            .padding(16.dp)
    ) {
        Column {
            MicroIcon(Icons.Outlined.Topic, null, Modifier.size(22.dp), MaterialTheme.colorScheme.primary, ink)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = category.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!category.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = category.description,
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
