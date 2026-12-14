package top.deepcommunity.app.ui.notification

import androidx.compose.foundation.interaction.MutableInteractionSource
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.component.contentWave
import top.deepcommunity.app.core.designsystem.component.rememberContentWave
import top.deepcommunity.app.core.designsystem.component.surfacePress
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.ListSkeleton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.statusBarsPadding
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.communityRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import top.deepcommunity.app.core.designsystem.component.DeepConfirmDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.theme.AccentLike
import top.deepcommunity.app.core.designsystem.theme.AccentLink
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.NotificationDto
import kotlin.math.roundToInt

internal fun NotificationDto.openTarget(onChat: (String) -> Unit, onPost: (String) -> Unit) {
    val id = targetId?.takeIf { it.isNotBlank() } ?: return
    when (actionType) {
        "chat_message", "group_apply", "group_apply_approved", "group_invite", "group_owner_transferred" -> onChat(id)
        "comment", "reply", "like_post", "like_comment", "accepted_solution",
        "essence_post", "mention", "book_chapter" -> onPost(id)
    }
}

@Composable
fun NotificationScreen(
    onBackClick: (() -> Unit)? = null,
    onNotificationClick: (NotificationDto) -> Unit = {},
    viewModel: NotificationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showMarkAllReadDialog by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    var displayedPage by rememberSaveable { mutableStateOf(uiState.page) }
    var displayedCategory by rememberSaveable { mutableStateOf(uiState.category.name) }
    LaunchedEffect(uiState.page, uiState.category) {
        if (displayedPage != uiState.page || displayedCategory != uiState.category.name) listState.scrollToItem(0)
        displayedPage = uiState.page
        displayedCategory = uiState.category.name
    }
    val busy = uiState.isLoading || uiState.isRefreshing || uiState.isUpdating
    val inboxWave = rememberContentWave(
        active = true,
        contentReady = uiState.notifications.isNotEmpty(),
        key = uiState.category to uiState.page
    )

    // 全部已读确认弹窗 (统一极简液态质感)
    if (showMarkAllReadDialog) {
        DeepConfirmDialog(
            onDismissRequest = { showMarkAllReadDialog = false },
            title = "全部标记已读",
            message = "是否将所有分类中的未读消息标记为已读？",
            confirmText = "全部已读",
            dismissText = "取消",
            isDanger = false,
            onConfirm = {
                showMarkAllReadDialog = false
                viewModel.markAllAsRead()
            }
        )
    }

    // 全部清空确认弹窗 (统一极简液态质感)
    if (showClearAllDialog) {
        DeepConfirmDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = "清空全部提醒",
            message = "是否清空所有分类中的消息提醒？此操作不可恢复。",
            confirmText = "确定清空",
            dismissText = "取消",
            isDanger = true,
            onConfirm = {
                showClearAllDialog = false
                viewModel.clearAllNotifications()
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .communityCanvas()
            .statusBarsPadding()
    ) {
        // 顶部操作栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp).heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBackClick != null) GlassBackButton(onClick = onBackClick)
            Text(
                text = "消息提醒",
                modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            QuietActivityDots(active = busy && uiState.notifications.isNotEmpty(), modifier = Modifier.padding(end = 6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (uiState.unreadCount > 0 || uiState.notifications.any { !it.isRead }) {
                    Text(
                        text = "全部已读",
                        fontSize = 12.sp,
                        color = AccentLink,
                        modifier = Modifier
                            .clip(DeepCorners.Detail)
                            .clickable(enabled = !busy) { showMarkAllReadDialog = true }
                            .padding(horizontal = 8.dp, vertical = 13.dp)
                    )
                }

                if (uiState.notifications.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "清空全部",
                        fontSize = 12.sp,
                        color = DeepTheme.extended.textTertiary,
                        modifier = Modifier
                            .clip(DeepCorners.Detail)
                            .clickable(enabled = !busy) { showClearAllDialog = true }
                            .padding(horizontal = 8.dp, vertical = 13.dp)
                    )
                }
            }
        }

        GlassTabs(
            tabs = InboxCategory.entries.map { it.title },
            // Keep the old list and its matching label until the replacement succeeds.
            selectedIndex = uiState.category.ordinal,
            onSelect = { viewModel.selectCategory(InboxCategory.entries[it]) },
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Spacer(Modifier.height(8.dp))
        uiState.actionError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        uiState.errorMessage?.let {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(uiState.retryCategory.title + " · " + it, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                TextButton(enabled = !busy, onClick = { viewModel.loadNotifications(page = uiState.retryPage, category = uiState.retryCategory) }) { Text("重试") }
            }
        }
        if (uiState.hasNew) {
            TextButton(enabled = !busy, onClick = { viewModel.loadNotifications(isRefresh = true, page = 1, category = InboxCategory.ALL) }) { Text("有新通知，查看全部") }
        }
        if (busy && uiState.notifications.isEmpty()) {
            ListSkeleton()
        } else if (uiState.notifications.isEmpty() && uiState.page == 1 && uiState.errorMessage == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (uiState.category == InboxCategory.ALL) "暂无消息提醒" else "暂无" + uiState.category.title + "提醒",
                    color = DeepTheme.extended.textTertiary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                uiState.notifications.forEachIndexed { position, head ->
                    val stack = uiState.expanded?.takeIf { it.anchor == head.id }
                    if (head.isStack) {
                        item(key = "stack:" + head.id, contentType = "stack") {
                            Column(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null).contentWave(inboxWave, position).animateContentSize(tween(205, easing = DeepMotion.glide))) {
                                NotificationCard(head, stackExpanded = stack != null) { viewModel.toggleStack(head.id) }
                                if (stack != null && !head.isRead) {
                                    TextButton(enabled = !busy, onClick = { viewModel.markStackRead(head.id) },
                                        modifier = Modifier.align(Alignment.End)) { Text("整组已读") }
                                }
                            }
                        }
                    }
                    if (stack != null && stack.loading && stack.items.isEmpty()) {
                        item(key = "warming:" + head.id, contentType = "stack-warming") {
                            Column(
                                Modifier.animateItem(fadeInSpec = tween(135), fadeOutSpec = tween(115))
                                    .fillMaxWidth().padding(start = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                repeat(2) { index -> NotificationDetailPlaceholder(index == 0) }
                            }
                        }
                    }
                    val rows = if (head.isStack) stack?.items.orEmpty() else listOf(head)
                    items(rows, key = { head.id + ":" + it.id }, contentType = { "notification" }) { notif ->
                        Box((if (head.isStack) Modifier.animateItem(fadeInSpec = tween(180),
                                fadeOutSpec = tween(135), placementSpec = spring(dampingRatio = .94f, stiffness = 565f)) else
                            Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = tween(205, easing = DeepMotion.glide)).contentWave(inboxWave, position)).padding(start = if (head.isStack) 14.dp else 0.dp)) {
                            SwipeableNotificationCard(
                                notification = notif,
                                onClick = {
                                    if (!notif.isRead && !busy) viewModel.markSingleAsRead(notif.id)
                                    onNotificationClick(notif)
                                },
                                onMarkAsRead = { viewModel.markSingleAsRead(notif.id) },
                                onDelete = { viewModel.deleteNotification(notif.id) }
                            )
                        }
                    }
                    if (stack != null && (stack.hasMore || stack.items.isEmpty())) {
                        item(key = "more:" + head.id) {
                            Box(Modifier.animateItem().fillMaxWidth().padding(start = 14.dp),
                                contentAlignment = Alignment.Center) {
                                when {
                                    stack.loading -> Row(
                                        Modifier.height(42.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        QuietActivityDots(active = true)
                                        Text("正在加载明细", style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    (stack.items.isEmpty() && stack.error == null) || stack.error == "通知已变化，请刷新" ->
                                        TextButton(enabled = !busy, onClick = { viewModel.loadNotifications(isRefresh = true) }) {
                                            Text("通知已变化，刷新列表")
                                        }
                                    else -> TextButton(onClick = viewModel::loadDetails) {
                                        Text(stack.error?.let { "$it，点击重试" } ?: "展开更多")
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "navigation") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = !busy && uiState.page > 1, onClick = { viewModel.loadNotifications(page = uiState.page - 1) }) { Text("上一页") }
                        Text("第 " + uiState.page + " 页", style = MaterialTheme.typography.bodySmall)
                        TextButton(enabled = !busy && uiState.hasMore, onClick = { viewModel.loadNotifications(page = uiState.page + 1) }) { Text("下一页") }
                    }
                }
            }
        }
    }
}

/**
 * 消息提醒智能双向滑动手势卡片：
 * 1. 往左滑 (←)：露出红色【删除】操作区，深滑直接触发删除
 * 2. 往右滑 (→)：露出绿色【已读】操作区，划开松手即刻标为已读并弹簧归位
 * 3. 点开卡片：自动标记为已读，并进入对应内容详情
 */
@Composable
private fun SwipeableNotificationCard(
    notification: NotificationDto,
    onClick: () -> Unit,
    onMarkAsRead: () -> Unit,
    onDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var drag by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val revealWidth = with(LocalDensity.current) { 92.dp.toPx() }
    val direction by remember { derivedStateOf { if (drag > 0f) 1 else if (drag < 0f) -1 else 0 } }
    val latestDelete by rememberUpdatedState(onDelete)
    val latestRead by rememberUpdatedState(onMarkAsRead)
    fun settle(target: Float) {
        settling?.cancel()
        settling = coroutineScope.launch {
            animate(drag, target, animationSpec = spring(
                dampingRatio = .83f, stiffness = 680f, visibilityThreshold = 0.45f
            )) { value, _ -> drag = value }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DeepCorners.Card)
    ) {
        // 底层左右双向操作背景层
        Box(
            modifier = Modifier.matchParentSize(),
            contentAlignment = Alignment.Center
        ) {
            // 右滑 (→) 时露出的【已读】底色区（位于卡片左侧）
            if (direction > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF10B981).copy(alpha = 0.92f))
                        .padding(start = 20.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "标为已读",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (notification.isRead) "已读" else "标为已读",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 左滑 (←) 时露出的【删除】底色区（位于卡片右侧）
            if (direction < 0) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.92f))
                        .clickable {
                            settle(0f)
                            latestDelete()
                        }
                        .padding(end = 20.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "删除",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "删除通知",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 上层通知卡片本体（支持流畅阻尼与手势分流）
        Box(
            modifier = Modifier
                .offset { IntOffset(drag.roundToInt(), 0) }
                .pointerInput(notification.id, notification.isRead, revealWidth) {
                    var armed = 0
                    detectHorizontalDragGestures(
                        onDragStart = { settling?.cancel(); armed = 0 },
                        onDragCancel = { settle(0f) },
                        onDragEnd = {
                            // A full swipe scales with the actual card; short swipes reveal a button.
                            when {
                                drag < -size.width * 0.68f -> {
                                    haptic.givePulse(Pulse.Hold)
                                    settle(0f)
                                    latestDelete()
                                }
                                drag < -revealWidth / 2 -> {
                                    haptic.givePulse(Pulse.Selection)
                                    settle(-revealWidth)
                                }
                                drag > revealWidth * 0.7f -> {
                                    if (!notification.isRead) {
                                        haptic.givePulse(Pulse.ToggleOn)
                                        latestRead()
                                    }
                                    settle(0f)
                                }
                                else -> settle(0f)
                            }
                        },
                        onHorizontalDrag = { _, delta ->
                            drag = (drag + delta).coerceIn(-size.width.toFloat(), revealWidth * 1.25f)
                            val stage = when {
                                drag < -size.width * .68f -> -2
                                drag < -revealWidth / 2f -> -1
                                drag > revealWidth * .7f && !notification.isRead -> 1
                                else -> 0
                            }
                            if (stage != armed && stage != 0) haptic.givePulse(Pulse.Tick)
                            armed = stage
                        }
                    )
                }
        ) {
            NotificationCard(
                notification = notification,
                onClick = {
                    if (drag != 0f) {
                        settle(0f)
                    } else {
                        onClick()
                    }
                }
            )
        }
    }
}

@Composable
private fun NotificationDetailPlaceholder(leading: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(58.dp).communityRow().padding(horizontal = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val neutral = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .10f)
        Box(Modifier.size(30.dp).clip(CircleShape).background(neutral))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.fillMaxWidth(if (leading) .72f else .51f).height(7.dp)
                .clip(CircleShape).background(neutral))
            Box(Modifier.fillMaxWidth(.30f).height(5.dp).clip(CircleShape).background(neutral))
        }
    }
}

@Composable
private fun NotificationCard(
    notification: NotificationDto,
    stackExpanded: Boolean? = null,
    onClick: () -> Unit = {}
) {
    val contact = remember { MutableInteractionSource() }
    val feedback = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .surfacePress(contact)
            .communityRow()
            .semantics {
                if (stackExpanded != null) stateDescription = if (stackExpanded) "已展开" else "已折叠"
            }
            .clickable(
                interactionSource = contact, indication = androidx.compose.foundation.LocalIndication.current,
                onClickLabel = stackExpanded?.let { if (it) "收起通知组" else "展开通知组" },
                onClick = {
                    if (stackExpanded != null) feedback.givePulse(Pulse.Selection)
                    onClick()
                }
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 类型图标微标
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    when (notification.actionType) {
                        "like", "like_post", "like_comment" -> AccentLike.copy(alpha = 0.12f)
                        "comment", "reply" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else -> DeepTheme.extended.surfaceElevated
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (notification.actionType) {
                    "like", "like_post", "like_comment" -> Icons.Filled.Favorite
                    "comment", "reply" -> Icons.AutoMirrored.Filled.Comment
                    else -> Icons.Filled.Notifications
                },
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = when (notification.actionType) {
                    "like", "like_post", "like_comment" -> AccentLike
                    "comment", "reply" -> MaterialTheme.colorScheme.primary
                    else -> DeepTheme.extended.textSecondary
                }
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = notification.brief,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                fontWeight = if (!notification.isRead) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (stackExpanded == null) notification.createdAt.take(16).replace("T", " ")
                    else notification.groupTotal.toString() + " 条 · " + notification.groupUnreadCount + " 未读",
                fontSize = 12.sp,
                color = DeepTheme.extended.textTertiary
            )
        }

        if (stackExpanded != null) {
            val angle by animateFloatAsState(
                targetValue = if (stackExpanded) 180f else 0f, animationSpec = DeepMotion.snappy(), label = "notificationDisclosure"
            )
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null,
                tint = DeepTheme.extended.textSecondary,
                modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = angle })
        }

        // 未读蓝点
        if (!notification.isRead) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(AccentLink)
            )
        }
    }
}
