package top.deepcommunity.app.ui.main

import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf
import top.deepcommunity.app.core.common.entryRefreshDue
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.common.LocalFrameVotes
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.navigationBarsPadding
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.rememberDockBackdrop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.deepcommunity.app.core.designsystem.component.DockVisibilityFrame
import top.deepcommunity.app.core.designsystem.component.rememberDockVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.designsystem.component.CommunitySettingsDrawer
import top.deepcommunity.app.core.designsystem.component.GlassFloatingNavigationBar
import top.deepcommunity.app.core.designsystem.component.MainTab
import top.deepcommunity.app.ui.chat.ConversationListScreen
import top.deepcommunity.app.ui.chat.ConversationListViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.ui.home.HomeScreen
import top.deepcommunity.app.ui.notification.NotificationScreen
import top.deepcommunity.app.ui.notification.NotificationViewModel
import top.deepcommunity.app.ui.profile.ProfileScreen

@Composable
fun MainScreen(
    onNavigateToPostDetail: (String) -> Unit,
    onNavigateToCreatePost: () -> Unit,
    onNavigateToChatDetail: (String) -> Unit,
    onNavigateToDiscover: () -> Unit = {},
    onNavigateRoute: (String) -> Unit = {},
    onOpenWebPage: (url: String, title: String) -> Unit = { _, _ -> },
    onLogoutSuccess: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    val backdrop = rememberDockBackdrop()
    val dock = rememberDockVisibility(currentTab)
    var homeRefreshTrigger by remember { mutableStateOf(0L) }

    val notificationViewModel: NotificationViewModel = hiltViewModel()
    val conversationViewModel: ConversationListViewModel = hiltViewModel()
    val tabState = rememberSaveableStateHolder()
    // One incoming tree. Translate its drawing, never its list constraints
    // or the dock. The monotone curve has no overshoot or zoom.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var entryDirection by remember { mutableStateOf(0f) }
    val tabEntry = remember(currentTab) { Animatable(entryDirection) }
    val frames = LocalFrameVotes.current
    val lastChat = rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val lastInbox = rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(tabEntry) {
        if (tabEntry.value != 0f) {
            frames.duringMotion {
                tabEntry.animateTo(0f, tween(155, easing = CubicBezierEasing(0.2f, 0.68f, 0.24f, 1f)))
            }
        }
        // Fast switches cancel this effect before it can enqueue a refresh.
        // Don't replace an open notification group or interrupt a filter change.
        val now = SystemClock.elapsedRealtime()
        when (currentTab) {
            MainTab.NOTIFICATION -> {
                val inbox = notificationViewModel.uiState.value
                val busy = inbox.requested != null || inbox.isUpdating || inbox.expanded != null
                if (entryRefreshDue(now, lastInbox.longValue, busy)) {
                    lastInbox.longValue = now
                    notificationViewModel.loadNotifications(isRefresh = true)
                }
            }
            MainTab.CHAT -> {
                val chat = conversationViewModel.uiState.value
                if (entryRefreshDue(now, lastChat.longValue, chat.isLoading || chat.isRefreshing)) {
                    lastChat.longValue = now
                    conversationViewModel.refreshAll()
                }
            }
            else -> Unit
        }
    }

    // Android 13+ 原生通知权限温和申请
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* 授权结果 */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            CommunitySettingsDrawer(
                onCloseDrawer = {
                    coroutineScope.launch { drawerState.close() }
                },
                onOpenDiscover = {
                    coroutineScope.launch { drawerState.close() }
                    onNavigateToDiscover()
                },
                onNavigateRoute = { route ->
                    coroutineScope.launch { drawerState.close() }
                    onNavigateRoute(route)
                },
                onOpenWebPage = { url, title ->
                    coroutineScope.launch { drawerState.close() }
                    onOpenWebPage(url, title)
                }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .communityCanvas()
                .navigationBarsPadding()
        ) {
            Box(
                // Only transform the retained drawing commands. Reading the animation
                // inside drawWithContent would re-record the full dock source on each tick.
                Modifier.fillMaxSize().nestedScroll(dock).graphicsLayer {
                    val shift = minOf(14.dp.toPx(), size.width * 0.04f)
                    translationX = (if (rtl) -shift else shift) * tabEntry.value
                }.dockSource(backdrop)
            ) {
                tabState.SaveableStateProvider(currentTab.name) {
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            onPostClick = onNavigateToPostDetail,
                            onOpenDrawer = {
                                coroutineScope.launch { drawerState.open() }
                            },
                            onOpenDiscover = onNavigateToDiscover,
                            refreshTrigger = homeRefreshTrigger
                        )
                        MainTab.CHAT -> ConversationListScreen(
                            onConversationClick = onNavigateToChatDetail,
                            viewModel = conversationViewModel
                        )
                        MainTab.CREATE -> {} // 浮动发帖按钮
                        MainTab.NOTIFICATION -> NotificationScreen(
                            viewModel = notificationViewModel,
                            onNotificationClick = { notif ->
                                val targetId = notif.targetId
                                if (!targetId.isNullOrBlank()) {
                                    when (notif.actionType) {
                                        "chat_message", "group_apply", "group_apply_approved", "group_invite",
                                        "group_owner_transferred" -> onNavigateToChatDetail(targetId)
                                        "comment", "reply", "like_post", "like_comment", "accepted_solution",
                                        "essence_post", "mention", "book_chapter" -> onNavigateToPostDetail(targetId)
                                        else -> Unit // Not every target id is a post or conversation.
                                    }
                                }
                            }
                        )
                        MainTab.PROFILE -> ProfileScreen(
                            onLogoutSuccess = onLogoutSuccess,
                            onPostClick = onNavigateToPostDetail
                        )
                    }
                }
            }
            DockVisibilityFrame(dock, Modifier.align(Alignment.BottomCenter)) {
                // Badge updates invalidate only the dock, not the page or its view models.
                val notificationCount by remember(notificationViewModel) {
                    notificationViewModel.uiState.map { it.unreadCount }.distinctUntilChanged()
                }.collectAsState(initial = notificationViewModel.uiState.value.unreadCount)
                val conversationCount by remember(conversationViewModel) {
                    conversationViewModel.uiState.map { it.effectiveTotalUnread }.distinctUntilChanged()
                }.collectAsState(initial = conversationViewModel.uiState.value.effectiveTotalUnread)
                GlassFloatingNavigationBar(
                    currentTab = currentTab,
                    backdrop = backdrop,
                    unreadMessageCount = conversationCount,
                    unreadNotificationCount = notificationCount,
                    onTabSelected = { tab ->
                        if (tab != MainTab.CREATE) {
                            if (currentTab == MainTab.HOME && tab == MainTab.HOME) {
                                // 再次点击首页主图/Tab，回到顶部并强制刷新
                                homeRefreshTrigger = System.currentTimeMillis()
                            }
                            if (tab != currentTab) {
                                entryDirection = if (tab.ordinal > currentTab.ordinal) 1f else -1f
                                currentTab = tab
                            }
                        }
                    },
                    onCreateClick = onNavigateToCreatePost,
                    visibility = dock
                )
            }
        }
    }
}
