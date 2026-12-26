package top.deepcommunity.app.ui.notification

import top.deepcommunity.app.core.designsystem.component.GlassChoicePill
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.foundation.interaction.MutableInteractionSource
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import top.deepcommunity.app.core.designsystem.component.surfacePress
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.statusBarsPadding
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.viewportEdgeFeather
import top.deepcommunity.app.core.designsystem.component.communityRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.platform.LocalConfiguration
import top.deepcommunity.app.core.common.adaptiveNoticeLines
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import top.deepcommunity.app.core.designsystem.component.MoreDotsGlyph
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu
import top.deepcommunity.app.core.designsystem.component.GlassContextAction
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.core.designsystem.component.DeepConfirmDialog
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationScreen(
    onBackClick: (() -> Unit)? = null,
    onNotificationClick: (NotificationDto) -> Unit = {},
    viewModel: NotificationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showMarkAllReadDialog by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var pageReadRequest by remember { mutableStateOf<Pair<InboxPageKey, List<InboxReadTarget>>?>(null) }
    val shouldAnimate = rememberThemeMotionAllowed()
    val shownRows = remember(uiState.notifications, unreadOnly) {
        inboxVisibleRows(uiState.notifications, unreadOnly, NotificationDto::isRead)
    }
    val pageTargets = remember(uiState.notifications) {
        inboxPageReadTargets(uiState.notifications, NotificationDto::isRead) {
            InboxReadTarget(it.id, it.isStack)
        }
    }

    val listStateHolder = rememberSaveableStateHolder()
    val visibleKey = InboxPageKey(uiState.category, uiState.page)
    var renderedKey by remember { mutableStateOf(visibleKey) }
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(visibleKey, shouldAnimate) {
        if (!shouldAnimate) reveal.snapTo(1f)
        if (renderedKey != visibleKey) {
            renderedKey = visibleKey
            if (shouldAnimate) {
                reveal.snapTo(.955f)
                reveal.animateTo(1f, tween(155, easing = DeepMotion.glide))
            }
        }
    }
    val busy = uiState.isLoading || uiState.isRefreshing || uiState.isUpdating
    LaunchedEffect(busy) { if (busy) menuOpen = false }
    val pendingCategory = uiState.requested
    val categoryChanging = pendingCategory != null && pendingCategory != uiState.category
    val failedSwitch = uiState.errorMessage != null && uiState.displayedReady && uiState.retryCategory != uiState.category
    fun canOpenRows(): Boolean {
        val live = viewModel.uiState.value
        return InboxPageKey(live.category, live.page) == visibleKey && (live.requested == null || live.requested == live.category)
    }
    val feedback = LocalHapticFeedback.current
    var ownMutation by remember { mutableStateOf(false) }
    fun mutate(action: () -> Unit): Boolean {
        val live = viewModel.uiState.value
        if (live.requested != null || live.isUpdating) return false
        action()
        ownMutation = viewModel.uiState.value.isUpdating
        return ownMutation
    }
    LaunchedEffect(ownMutation, uiState.isUpdating, uiState.actionError) {
        if (ownMutation && !uiState.isUpdating) {
            ownMutation = false
            feedback.givePulse(if (uiState.actionError == null) Pulse.Confirm else Pulse.Reject)
        }
    }
    // Loading slots and real compact rows reserve the same width/height. Font
    // scaling is measured in sp, so larger system sizes are not cut off.
    val compactDetailLines = adaptiveNoticeLines(LocalConfiguration.current.screenWidthDp.toFloat(), LocalDensity.current.fontScale)
    val detailHeight = with(LocalDensity.current) { maxOf(76.dp, (21 * compactDetailLines + 18).sp.toDp() + 24.dp) }

    pageReadRequest?.let { (key, targets) ->
        val stillVisible = key == visibleKey && targets == pageTargets && !busy
        DeepConfirmDialog(
            onDismissRequest = { pageReadRequest = null },
            title = "标记本页为已读",
            message = if (stillVisible) {
                "仅标记「${key.category.title}」第 ${key.page} 页的 ${targets.size} 项（含通知组），不影响其他页。"
            } else "通知列表刚刚发生变化，请重新选择。",
            confirmText = if (stillVisible) "本页已读" else "知道了",
            dismissText = if (stillVisible) "取消" else null,
            onConfirm = {
                pageReadRequest = null
                if (stillVisible) mutate { viewModel.markPageAsRead(key, targets) }
            }
        )
    }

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
                mutate(viewModel::markAllAsRead)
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
                mutate(viewModel::clearAllNotifications)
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
                modifier = Modifier.weight(1f).semantics { heading() },
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Box {
                GlassIconButton(enabled = !busy, onClick = { menuOpen = true }) {
                    MoreDotsGlyph("整理通知", Modifier.size(21.dp))
                }
                GlassContextMenu(expanded = menuOpen && !busy, title = "整理通知", onDismissRequest = { menuOpen = false }) {
                    if (pageTargets.isNotEmpty()) GlassContextAction("本页标为已读", icon = { Icon(Icons.Default.Check, null) }, onClick = {
                        menuOpen = false
                        pageReadRequest = visibleKey to pageTargets
                    })
                    if (uiState.unreadCount > 0 || pageTargets.isNotEmpty()) {
                        GlassContextAction("所有分类标为已读", icon = { Icon(Icons.Default.Check, null) }, onClick = {
                            menuOpen = false
                            showMarkAllReadDialog = true
                        })
                    }
                    if (uiState.hasAnyNotifications || uiState.unreadCount > 0) {
                        GlassContextAction("清空所有分类", icon = { Icon(Icons.Default.Delete, null) }, destructive = true, separate = true, onClick = {
                            menuOpen = false
                            showClearAllDialog = true
                        })
                    }
                    GlassContextAction(if (unreadOnly) "显示已读与未读" else "只看未读",
                        icon = { Icon(Icons.Default.Notifications, null) }, onClick = {
                        menuOpen = false
                        unreadOnly = !unreadOnly
                    })
                }
            }
        }

        InboxFilters(
            selected = pendingCategory ?: uiState.category,
            unreadOnly = unreadOnly,
            unreadEnabled = !uiState.isUpdating,
            onSelect = viewModel::selectCategory,
            onUnreadChange = { unreadOnly = it },
        )
        // The status row keeps the feed at the same top edge while the glass
        // selector responds immediately. Prior rows stay labeled and inert.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = when {
                    failedSwitch -> "${uiState.retryCategory.title}加载失败 · 仍显示${uiState.category.title}"
                    categoryChanging && uiState.displayedReady ->
                        "正在加载${pendingCategory?.title.orEmpty()} · 仍显示${uiState.category.title}"
                    pendingCategory != null -> "正在加载${pendingCategory.title}"
                    uiState.isUpdating -> "正在更新通知"
                    uiState.errorMessage != null -> uiState.errorMessage.orEmpty()
                    else -> "当前：${uiState.category.title}"
                },
                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall,
                color = if (uiState.errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (uiState.errorMessage != null) {
                TextButton(enabled = !busy, onClick = { viewModel.loadNotifications(isRefresh = true, page = uiState.retryPage, category = uiState.retryCategory) }) { Text("重试") }
            } else QuietActivityDots(active = busy)
        }
        uiState.actionError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        if (uiState.hasNew) {
            TextButton(enabled = !busy, onClick = { viewModel.loadNotifications(isRefresh = true, page = 1, category = InboxCategory.ALL) }) { Text("有新通知，查看全部") }
        }
        if (busy && !uiState.displayedReady) {
            LazyColumn(Modifier.fillMaxSize().semantics { hideFromAccessibility() },
                contentPadding = PaddingValues(bottom = if (LocalTabletWindow.current.sideNavigation) 24.dp else 100.dp, start = 16.dp, end = 16.dp, top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp), userScrollEnabled = false) {
                items(6) { index ->
                    Box(Modifier.fillMaxWidth().height(maxOf(86.dp, detailHeight + 10.dp))) {
                        NotificationDetailPlaceholder(leading = index % 2 == 0)
                    }
                }
            }
        } else if (uiState.displayedReady) {
            listStateHolder.SaveableStateProvider(uiState.category.name + if (unreadOnly) ":unread" else ":all") {
                val listState = rememberLazyListState()
                var storedPage by rememberSaveable { mutableStateOf(uiState.page) }
                LaunchedEffect(uiState.page) {
                    if (storedPage != uiState.page) listState.requestScrollToItem(0)
                    storedPage = uiState.page
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().viewportEdgeFeather(
                        topDepth = 26.dp,
                        showTop = { listState.canScrollBackward },
                        bottomDepth = 32.dp,
                        showBottom = { listState.canScrollForward },
                    ).graphicsLayer {
                        val amount = reveal.value
                        alpha = amount
                        translationY = 20.dp.toPx() * (1f - amount)
                    }.then(if (categoryChanging) Modifier.semantics { hideFromAccessibility() } else Modifier),
                    contentPadding = PaddingValues(bottom = if (LocalTabletWindow.current.sideNavigation) 24.dp else 100.dp, start = 16.dp, end = 16.dp, top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (shownRows.isEmpty()) {
                        item(key = "empty") {
                            Box(
                                Modifier.fillMaxWidth().heightIn(min = 128.dp).padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (unreadOnly) {
                                        if (inboxShowsPagination(uiState.page, uiState.hasMore))
                                            "本页没有未读通知，可以翻页查看" else "没有未读通知"
                                    } else if (uiState.category == InboxCategory.ALL) "暂无消息提醒"
                                    else "暂无${uiState.category.title}提醒",
                                    color = DeepTheme.extended.textSecondary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    shownRows.forEach { head ->
                        if (!head.isStack) {
                            item(key = "notice:" + head.id, contentType = "notification") {
                                Box(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = tween(135),
                                    placementSpec = tween(215, easing = DeepMotion.glide))) {
                                    SwipeableNotificationCard(
                                        notification = head,
                                        actionsEnabled = !busy,
                                        onClick = {
                                            if (canOpenRows()) {
                                                if (!head.isRead && !busy) viewModel.markSingleAsRead(head.id)
                                                onNotificationClick(head)
                                            }
                                        },
                                        onMarkAsRead = { mutate { viewModel.markSingleAsRead(head.id) } },
                                        onDelete = { mutate { viewModel.deleteNotification(head.id) } }
                                    )
                                }
                            }
                        } else {
                            val stack = uiState.expanded?.takeIf { it.anchor == head.id }
                            item(key = "stack:" + head.id, contentType = "stack") {
                                Box(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = tween(135),
                                    placementSpec = tween(215, easing = DeepMotion.glide))) {
                                    NotificationCard(head, stackExpanded = stack != null) {
                                        if (canOpenRows()) viewModel.toggleStack(head.id)
                                    }
                                }
                            }
                            if (stack != null) {
                                val slots = inboxDetailSlots(head.groupTotal, stack.items.size, stack.loading)
                                items(slots, key = { "stack:" + head.id + ":slot:" + it }, contentType = { "stack-detail" }) { index ->
                                    val notice = stack.items.getOrNull(index)
                                    Box(
                                        Modifier.animateItem(
                                            fadeInSpec = tween(175, delayMillis = index.coerceAtMost(3) * 18),
                                            fadeOutSpec = tween(125),
                                            placementSpec = tween(215, easing = DeepMotion.glide)
                                        ).fillMaxWidth().padding(start = 14.dp).height(detailHeight)
                                    ) {
                                        // Identical geometry; read updates and fetched payloads do not replay entrance.
                                        Crossfade(
                                            targetState = notice != null,
                                            modifier = Modifier.fillMaxSize(),
                                            animationSpec = tween(145),
                                            label = "notification-slot-content"
                                        ) { showNotice ->
                                            if (!showNotice || notice == null) {
                                                NotificationDetailPlaceholder(leading = index % 2 == 0)
                                            } else {
                                                androidx.compose.runtime.key(notice.id) {
                                                    SwipeableNotificationCard(
                                                        notification = notice,
                                                        compact = true,
                                                        compactTextLines = compactDetailLines,
                                                        actionsEnabled = !busy,
                                                        onClick = {
                                                            if (canOpenRows()) {
                                                                if (!notice.isRead && !busy) viewModel.markSingleAsRead(notice.id)
                                                                onNotificationClick(notice)
                                                            }
                                                        },
                                                        onMarkAsRead = { mutate { viewModel.markSingleAsRead(notice.id) } },
                                                        onDelete = { mutate { viewModel.deleteNotification(notice.id) } }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                item(key = "stack:" + head.id + ":footer", contentType = "stack-footer") {
                                    FlowRow(
                                        Modifier.animateItem(fadeInSpec = tween(175), fadeOutSpec = tween(125),
                                            placementSpec = tween(215, easing = DeepMotion.glide))
                                            .fillMaxWidth().padding(start = 14.dp).heightIn(min = 48.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        when {
                                            stack.loading -> Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                QuietActivityDots(active = true)
                                                Text("正在加载明细", style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            (stack.items.isEmpty() && stack.error == null) || stack.error == "通知已变化，请刷新" ->
                                                TextButton(enabled = !busy, onClick = { viewModel.loadNotifications(isRefresh = true) }) {
                                                    Text("刷新明细")
                                                }
                                            stack.hasMore || stack.error != null -> TextButton(
                                                enabled = !busy, onClick = viewModel::loadDetails
                                            ) { Text(if (stack.error != null) "加载失败 · 重试" else "展开更多") }
                                            else -> Text("已显示全部 " + stack.items.size + " 条",
                                                modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (!head.isRead) TextButton(enabled = !busy, onClick = {
                                            mutate { viewModel.markStackRead(head.id) }
                                        }) { Text("整组已读") }
                                    }
                                }
                            }
                        }
                    }
                    if (inboxShowsPagination(uiState.page, uiState.hasMore)) item(key = "navigation") {
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(enabled = !busy && uiState.page > 1, onClick = { viewModel.loadNotifications(page = uiState.page - 1) }) { Text("上一页") }
                            Text("第 " + uiState.page + " 页", style = MaterialTheme.typography.bodySmall)
                            TextButton(enabled = !busy && uiState.hasMore, onClick = { viewModel.loadNotifications(page = uiState.page + 1) }) { Text("下一页") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxFilters(
    selected: InboxCategory,
    unreadOnly: Boolean,
    unreadEnabled: Boolean,
    onSelect: (InboxCategory) -> Unit,
    onUnreadChange: (Boolean) -> Unit,
) {
    val feedback = LocalHapticFeedback.current
    var categoryMenu by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        if (compactInboxCategoryLayout(maxWidth.value, LocalDensity.current.fontScale)) {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    GlassChoicePill(
                        selected = null, emphasized = categoryMenu, compact = true,
                        modifier = Modifier.heightIn(min = 48.dp).semantics {
                            contentDescription = "通知分类"
                            stateDescription = selected.title
                        },
                        onClick = { categoryMenu = !categoryMenu },
                    ) {
                        Text(selected.title, Modifier.weight(1f, fill = false), maxLines = 2,
                            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                        Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(17.dp))
                    }
                    GlassContextMenu(expanded = categoryMenu, title = "通知分类",
                        onDismissRequest = { categoryMenu = false }) {
                        InboxCategory.entries.forEach { category ->
                            GlassContextAction(category.title, icon = {
                                Icon(if (category == selected) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked, null)
                            },
                                onClick = {
                                    categoryMenu = false
                                    if (category != selected) {
                                        feedback.givePulse(Pulse.Selection)
                                        onSelect(category)
                                    }
                                })
                        }
                    }
                }
                Text("未读", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                InboxUnreadSwitch(unreadOnly, unreadEnabled, onUnreadChange)
            }
        } else Column {
            GlassTabs(
                tabs = InboxCategory.entries.map(InboxCategory::title), selectedIndex = selected.ordinal,
                onSelect = { onSelect(InboxCategory.entries[it]) },
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InboxUnreadSwitch(unreadOnly, unreadEnabled, onUnreadChange)
                Text("只看未读", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (unreadOnly) FontWeight.SemiBold else FontWeight.Medium)
                if (unreadOnly) Text(
                    "按原列表分页", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun InboxUnreadSwitch(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    GlassSwitch(checked = checked, enabled = enabled, onCheckedChange = onChange,
        modifier = Modifier.semantics { contentDescription = "只看未读" })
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
    compact: Boolean = false,
    compactTextLines: Int = 2,
    actionsEnabled: Boolean,
    onClick: () -> Unit,
    onMarkAsRead: () -> Boolean,
    onDelete: () -> Boolean
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var drag by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val revealWidth = with(LocalDensity.current) { 92.dp.toPx() }
    val direction by remember { derivedStateOf { if (drag > 0f) 1 else if (drag < 0f) -1 else 0 } }
    val latestDelete by rememberUpdatedState(onDelete)
    val latestRead by rememberUpdatedState(onMarkAsRead)
    val isRead by rememberUpdatedState(notification.isRead)
    val enabled by rememberUpdatedState(actionsEnabled)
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
            .then(if (compact) Modifier.fillMaxSize() else Modifier)
            .clip(DeepCorners.Card)
    ) {
        // 底层左右双向操作背景层
        Box(
            modifier = Modifier.matchParentSize().semantics { hideFromAccessibility() },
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
                        .clickable(enabled = actionsEnabled) {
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
                .then(if (compact) Modifier.fillMaxSize() else Modifier)
                .pointerInput(notification.id, revealWidth) {
                    var armed = InboxSwipeStage.REST
                    detectHorizontalDragGestures(
                        onDragStart = { settling?.cancel(); armed = InboxSwipeStage.REST },
                        onDragCancel = { settle(0f) },
                        onDragEnd = {
                            if (!enabled) settle(0f)
                            else when (inboxSwipeStage(drag, size.width.toFloat(), revealWidth, armed, !isRead)) {
                                InboxSwipeStage.DEEP_DELETE -> { settle(0f); latestDelete() }
                                InboxSwipeStage.REVEAL_DELETE -> settle(-revealWidth)
                                InboxSwipeStage.READ -> { settle(0f); latestRead() }
                                InboxSwipeStage.REST -> settle(0f)
                            }
                        },
                        onHorizontalDrag = { _, delta ->
                            if (enabled) {
                                drag = (drag + delta).coerceIn(-size.width.toFloat(), revealWidth * 1.25f)
                                val stage = inboxSwipeStage(drag, size.width.toFloat(), revealWidth, armed, !isRead)
                                if (stage != armed && stage != InboxSwipeStage.REST) haptic.givePulse(Pulse.Tick)
                                armed = stage
                            }
                        }
                    )
                }
        ) {
            NotificationCard(
                notification = notification,
                compact = compact,
                compactTextLines = compactTextLines,
                accessibilityActions = if (actionsEnabled) buildList {
                    if (!notification.isRead) add(CustomAccessibilityAction("标为已读", onMarkAsRead))
                    add(CustomAccessibilityAction("删除通知", onDelete))
                } else emptyList(),
                onClick = {
                    if (drag != 0f) {
                        settle(0f)
                    } else {
                        haptic.givePulse(Pulse.Click)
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
        Modifier.fillMaxSize().communityRow().padding(horizontal = 13.dp),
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
    compact: Boolean = false,
    compactTextLines: Int = 2,
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
    onClick: () -> Unit = {}
) {
    val contact = remember { MutableInteractionSource() }
    val feedback = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (compact) Modifier.fillMaxSize() else Modifier)
            .surfacePress(contact)
            .communityRow()
            .semantics {
                if (stackExpanded != null) stateDescription = if (stackExpanded) "已展开" else "已折叠"
                if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
            }
            .clickable(
                interactionSource = contact, indication = androidx.compose.foundation.LocalIndication.current,
                onClickLabel = stackExpanded?.let { if (it) "收起通知组" else "展开通知组" },
                onClick = {
                    if (stackExpanded != null) feedback.givePulse(Pulse.Selection)
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 14.dp),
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
                fontWeight = FontWeight.Medium,
                maxLines = if (compact) compactTextLines else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (stackExpanded == null) notification.createdAt.take(16).replace("T", " ")
                    else notification.groupTotal.toString() + " 条 · " + notification.groupUnreadCount + " 未读",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = DeepTheme.extended.textTertiary
            )
        }

        if (stackExpanded != null) {
            val angle = animateFloatAsState(
                targetValue = if (stackExpanded) 180f else 0f,
                animationSpec = tween(180, easing = DeepMotion.glide), label = "notificationDisclosure"
            )
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null,
                tint = DeepTheme.extended.textSecondary,
                modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = angle.value })
        }

        // Keep text width identical when a receipt clears the unread dot.
        Spacer(modifier = Modifier.width(8.dp))
        Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
            if (!notification.isRead) Box(Modifier.size(7.dp).clip(CircleShape).background(AccentLink))
        }
    }
}
