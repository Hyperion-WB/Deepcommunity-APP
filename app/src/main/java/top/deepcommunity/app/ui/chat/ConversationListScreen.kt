package top.deepcommunity.app.ui.chat

import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.component.GlassPagerTabs
import top.deepcommunity.app.core.designsystem.component.contentWave
import top.deepcommunity.app.core.designsystem.component.rememberContentWave
import androidx.compose.foundation.layout.statusBarsPadding
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.communityRow
import androidx.compose.foundation.background
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.component.UnreadCountBadge
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationListScreen(
    onConversationClick: (String) -> Unit,
    viewModel: ConversationListViewModel = hiltViewModel(),
    openGroupChats: Boolean = false,
    groupChatsHandled: () -> Unit = {},
    startInGroups: Boolean = false,
    onBack: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    // Retain independent anchors across pager recompositions, loading and
    // returning from a conversation, even if a branch is temporarily empty.
    val privateList = rememberLazyListState()
    val groupList = rememberLazyListState()
    val pagerState = rememberPagerState(initialPage = if (startInGroups) 1 else uiState.selectedTab) { 2 }
    LaunchedEffect(openGroupChats) {
        if (openGroupChats) {
            pagerState.scrollToPage(1)
            groupChatsHandled()
        }
    }

    // The pager is the source of truth. Swiping across the midpoint must
    // not launch another animation or request data for a canceled gesture.
    LaunchedEffect(pagerState, viewModel) {
        snapshotFlow { pagerState.settledPage }.collect { viewModel.selectTab(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .communityCanvas()
            .statusBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            onBack?.let {
                GlassBackButton(onClick = it)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = "会话",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        GlassPagerTabs(
            tabs = listOf("私聊会话", "社区群聊"),
            pagerState = pagerState,
            badges = remember(uiState.conversations, uiState.groups) {
                listOf(uiState.privateUnreadCount, uiState.groupUnreadCount)
            },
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
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::pullToRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> PrivateChatList(
                        conversations = uiState.conversations,
                        listState = privateList,
                        isLoading = uiState.isLoading,
                        active = pagerState.settledPage == page,
                        onConversationClick = onConversationClick
                    )
                    1 -> GroupChatList(
                        groups = uiState.groups,
                        listState = groupList,
                        isLoading = uiState.isLoading,
                        active = pagerState.settledPage == page,
                        onGroupClick = onConversationClick
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PrivateChatList(
    conversations: List<ConversationDto>,
    listState: LazyListState,
    isLoading: Boolean,
    active: Boolean,
    onConversationClick: (String) -> Unit
) {
    val wave = rememberContentWave(active, conversations.isNotEmpty())
    val anchor = remember(active, conversations.isEmpty()) { listState.firstVisibleItemIndex }
    if (isLoading && conversations.isEmpty()) {
        WaveChatLoading(active)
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
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(conversations, key = { _, item -> item.id }, contentType = { _, _ -> "conversation" }) { index, conv ->
                ConversationItemCard(
                    conversation = conv,
                    modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null,
                        placementSpec = tween(205, easing = DeepMotion.glide)).contentWave(wave, index - anchor),
                    onClick = { onConversationClick(conv.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupChatList(
    groups: List<GroupRoomDto>,
    listState: LazyListState,
    isLoading: Boolean,
    active: Boolean,
    onGroupClick: (String) -> Unit
) {
    val wave = rememberContentWave(active, groups.isNotEmpty())
    val anchor = remember(active, groups.isEmpty()) { listState.firstVisibleItemIndex }
    if (isLoading && groups.isEmpty()) {
        WaveChatLoading(active)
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
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(groups, key = { _, item -> item.id }, contentType = { _, _ -> "group" }) { index, group ->
                GroupItemCard(group = group,
                    modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null,
                        placementSpec = tween(205, easing = DeepMotion.glide)).contentWave(wave, index - anchor),
                    onClick = { onGroupClick(group.id) })
            }
        }
    }
}

@Composable
private fun WaveChatLoading(active: Boolean) {
    val phase = rememberContentWave(active, true)
    val mark = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(5) { index ->
            Row(
                Modifier.fillMaxWidth().height(69.dp).contentWave(phase, index)
                    .communityRow().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(mark.copy(alpha = 0.10f)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(90.dp).height(9.dp).clip(CircleShape)
                        .background(mark.copy(alpha = 0.12f)))
                    Box(Modifier.fillMaxWidth(0.7f).height(7.dp).clip(CircleShape)
                        .background(mark.copy(alpha = 0.07f)))
                }
            }
        }
    }
}

@Composable
private fun ConversationItemCard(
    conversation: ConversationDto,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val lastMsg = conversation.lastMessage

    Row(
        modifier = modifier
            .fillMaxWidth()
            .conversationPress(onClick)
            .communityRow()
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
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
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
                val preview = remember(conversation) { when {
                    !conversation.lastMessagePreview.isNullOrBlank() -> conversation.lastMessagePreview!!
                    lastMsg?.msgType == "image" -> "[图片]"
                    lastMsg?.msgType == "sticker" -> "[表情]"
                    lastMsg?.content?.contains("/uploads/") == true -> "[图片]"
                    lastMsg?.content?.let { c -> c.endsWith(".png", true) || c.endsWith(".jpg", true) || c.endsWith(".jpeg", true) || c.endsWith(".webp", true) || c.endsWith(".gif", true) } == true -> "[图片]"
                    lastMsg?.content != null -> lastMsg.content
                    else -> "暂无消息"
                } }

                Text(
                    text = preview,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                UnreadCountBadge(conversation.unreadCount, Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun GroupItemCard(
    group: GroupRoomDto,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .conversationPress(onClick)
            .communityRow()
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
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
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
                    text = remember(group) { latestGroupPreview(group) },
                    fontSize = 12.sp,
                    color = DeepTheme.extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                UnreadCountBadge(group.unreadCount, Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** Animate the painted card, never the click target or the containing list. */
@Composable
private fun Modifier.conversationPress(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val squeeze by animateFloatAsState(if (pressed) 1f else 0f,
        DeepMotion.press(pressed), label = "conversation-press")
    val haptic = LocalHapticFeedback.current
    return clickable(interactionSource = interaction, indication = null, role = Role.Button) {
        haptic.givePulse(Pulse.Selection)
        onClick()
    }.graphicsLayer {
        val p = squeeze.coerceIn(-.10f, 1f)
        scaleX = 1f - .015f * p
        scaleY = 1f - .026f * p
    }
}
