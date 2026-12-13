package top.deepcommunity.app.ui.discover

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Topic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.CategoryDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.ui.navigation.Screen

private sealed interface ToolboxTarget {
    data class NativeRoute(val route: String) : ToolboxTarget
    data class WebTab(val tab: String) : ToolboxTarget
    data object NativeCheckIn : ToolboxTarget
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
    ToolboxEntry("每日签到", "原生一键签到", ToolboxTarget.NativeCheckIn, Icons.Outlined.CalendarMonth),
    ToolboxEntry("友链导航", "极客站点推荐", ToolboxTarget.NativeRoute(Screen.FriendLinks.route), Icons.Outlined.Link),
    ToolboxEntry("反馈建议", "问题与优化", ToolboxTarget.NativeRoute(Screen.Feedback.route), Icons.Outlined.Feedback),
    ToolboxEntry("帮助中心", "使用指南 FAQ", ToolboxTarget.NativeRoute(Screen.HelpCenter.route), Icons.Outlined.HelpOutline),
    ToolboxEntry("社区规范", "公约与免责", ToolboxTarget.NativeRoute(Screen.Rules.route), Icons.Outlined.Gavel),
    ToolboxEntry("社区菜园", "种菜偷菜互动", ToolboxTarget.WebTab("farm"), Icons.Outlined.Eco)
)

@Composable
fun DiscoverScreen(
    onBackClick: (() -> Unit)? = null,
    onPostClick: (String) -> Unit = {},
    onNavigateRoute: (String) -> Unit = {},
    onOpenWebPage: (url: String, title: String) -> Unit = { _, _ -> },
    viewModel: DiscoverViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsState()
    val isFiltering = uiState.searchQuery.isNotBlank() || uiState.selectedCategory != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // 顶部标题栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = "发现与百宝箱",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 极客搜索框
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索技术话题、文章或关键词…", fontSize = 13.sp, color = DeepTheme.extended.textTertiary) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = DeepTheme.extended.textTertiary
                )
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "清空",
                            tint = DeepTheme.extended.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = DeepTheme.extended.border,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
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
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.clearFilter() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                item {
                    Column {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val sorts = listOf("latest" to "最新", "hot" to "热门", "comments" to "评论最多", "oldest" to "最早")
                            val choices = if (uiState.searchQuery.isBlank()) sorts else listOf("relevance" to "相关度") + sorts
                            items(choices) { (key, label) ->
                                FilterChip(uiState.sort == key, { viewModel.sortBy(key) }, { Text(label) })
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(null to "全部时间", "week" to "近一周", "month" to "近一月", "year" to "近一年")) { (key, label) ->
                                FilterChip(uiState.range == key, { viewModel.timeRange(key) }, { Text(label) })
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
                            CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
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
                    items(uiState.posts, key = { it.id }) { post ->
                        DiscoverPostItemCard(post = post, onClick = { onPostClick(post.id) })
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

                items(COMMUNITY_TOOLBOX_ITEMS.chunked(2)) { rowItems ->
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
                                        ToolboxTarget.NativeCheckIn -> {
                                            viewModel.checkIn { _, msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                            )
                        }
                        if (rowItems.size == 1) {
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
                            CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else {
                    items(uiState.categories.chunked(2)) { rowCats ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowCats.forEach { cat ->
                                CategoryGridCard(
                                    category = cat,
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.selectCategory(cat) }
                                )
                            }
                            if (rowCats.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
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
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = DeepMotion.bouncy(),
        label = "toolbox_card_scale"
    )

    GlassBox(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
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
            Column {
                Text(
                    text = entry.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.subtitle,
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DiscoverPostItemCard(
    post: PostItemDto,
    onClick: () -> Unit
) {
    val snippet = remember(post) {
        val raw = post.matchSnippet ?: post.summary ?: post.contentMd ?: post.contentHtml ?: ""
        raw.replace(Regex("<[^>]*>"), "").replace("\n", " ").trim()
    }
    GlassBox(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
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
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = post.authorNickname ?: post.author?.nickname ?: post.authorUsername ?: post.author?.username ?: "极客用户",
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
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = DeepMotion.bouncy(),
        label = "cat_card_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(16.dp)
    ) {
        Column {
            Icon(
                imageVector = Icons.Outlined.Topic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = category.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!category.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = category.description,
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
