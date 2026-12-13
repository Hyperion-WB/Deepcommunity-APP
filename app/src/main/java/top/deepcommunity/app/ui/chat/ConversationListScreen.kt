package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.ListSkeleton
import androidx.compose.foundation.layout.statusBarsPadding
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.communityRow
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.theme.AccentError
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationListScreen(
    onConversationClick: (String) -> Unit,
    viewModel: ConversationListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = uiState.selectedTab) { 2 }

    // The pager is the source of truth. Swiping across the midpoint must
    // not launch another animation or request data for a canceled gesture.
    LaunchedEffect(pagerState.settledPage) {
        viewModel.selectTab(pagerState.settledPage)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .communityCanvas()
            .statusBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // 顶部标题
        Text(
            text = "会话",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        GlassTabs(
            tabs = listOf("私聊会话", "社区群聊"),
            selectedIndex = pagerState.currentPage,
            badges = listOf(uiState.privateUnreadCount, uiState.groupUnreadCount),
            onSelect = { tab -> coroutineScope.launch { pagerState.animateScrollToPage(tab) } },
            pagerPosition = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        uiState.errorMessage?.let { message ->
            androidx.compose.material3.TextButton(onClick = viewModel::refreshAll, modifier = Modifier.fillMaxWidth()) {
                Text("$message · 重试")
            }
        }

        // 集成现代下拉手势刷新，双向支持手势滑动切换私聊/群聊
        PullToRefreshBox(
            isRefreshing = uiState.isLoading && (uiState.conversations.isNotEmpty() || uiState.groups.isNotEmpty()),
            onRefresh = viewModel::refreshAll,
            modifier = Modifier.fillMaxSize()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> PrivateChatList(
                        conversations = uiState.conversations,
                        isLoading = uiState.isLoading,
                        onConversationClick = onConversationClick
                    )
                    1 -> GroupChatList(
                        groups = uiState.groups,
                        isLoading = uiState.isLoading,
                        onGroupClick = onConversationClick
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivateChatList(
    conversations: List<ConversationDto>,
    isLoading: Boolean,
    onConversationClick: (String) -> Unit
) {
    if (isLoading && conversations.isEmpty()) {
        ListSkeleton()
    } else if (conversations.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "暂无私聊会话",
                style = MaterialTheme.typography.bodyMedium,
                color = DeepTheme.extended.textTertiary
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(conversations, key = { it.id }, contentType = { "conversation" }) { conv ->
                ConversationItemCard(
                    conversation = conv,
                    onClick = { onConversationClick(conv.id) }
                )
            }
        }
    }
}

@Composable
private fun GroupChatList(
    groups: List<GroupRoomDto>,
    isLoading: Boolean,
    onGroupClick: (String) -> Unit
) {
    if (isLoading && groups.isEmpty()) {
        ListSkeleton()
    } else if (groups.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "暂无群聊",
                style = MaterialTheme.typography.bodyMedium,
                color = DeepTheme.extended.textTertiary
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(groups, key = { it.id }, contentType = { "group" }) { group ->
                GroupItemCard(group = group, onClick = { onGroupClick(group.id) })
            }
        }
    }
}

@Composable
private fun ConversationItemCard(
    conversation: ConversationDto,
    onClick: () -> Unit
) {
    val lastMsg = conversation.lastMessage

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .communityRow()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            avatarUrl = conversation.finalAvatarUrl,
            displayName = conversation.displayName,
            size = 46.dp
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = conversation.displayName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = conversation.lastMessageAt?.take(10) ?: conversation.updatedAt?.take(10) ?: "",
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val preview = when {
                    !conversation.lastMessagePreview.isNullOrBlank() -> conversation.lastMessagePreview!!
                    lastMsg?.msgType == "image" -> "[图片]"
                    lastMsg?.msgType == "sticker" -> "[表情]"
                    lastMsg?.content?.contains("/uploads/") == true -> "[图片]"
                    lastMsg?.content?.let { c -> c.endsWith(".png", true) || c.endsWith(".jpg", true) || c.endsWith(".jpeg", true) || c.endsWith(".webp", true) || c.endsWith(".gif", true) } == true -> "[图片]"
                    lastMsg?.content != null -> lastMsg.content
                    else -> "暂无消息"
                }

                Text(
                    text = preview,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (conversation.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(AccentError),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (conversation.unreadCount > 99) ".." else conversation.unreadCount.toString(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupItemCard(
    group: GroupRoomDto,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .communityRow()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!group.finalAvatarUrl.isNullOrBlank()) {
            UserAvatar(
                avatarUrl = group.finalAvatarUrl,
                displayName = group.name,
                size = 46.dp
            )
        } else {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(DeepTheme.extended.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = group.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${group.memberCount} 人",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = latestGroupPreview(group),
                    fontSize = 12.sp,
                    color = DeepTheme.extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (group.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(AccentError),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (group.unreadCount > 99) ".." else group.unreadCount.toString(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
