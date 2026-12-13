package top.deepcommunity.app.ui.main

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.navigationBarsPadding
import top.deepcommunity.app.core.common.ScrollPolicy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
    var isBarVisible by remember { mutableStateOf(true) }
    var homeRefreshTrigger by remember { mutableStateOf(0L) }

    val notificationViewModel: NotificationViewModel = hiltViewModel()
    val conversationViewModel: ConversationListViewModel = hiltViewModel()
    val tabState = rememberSaveableStateHolder()
    val notificationCount by remember(notificationViewModel) {
        notificationViewModel.uiState.map { it.unreadCount }.distinctUntilChanged()
    }.collectAsState(initial = notificationViewModel.uiState.value.unreadCount)
    val conversationCount by remember(conversationViewModel) {
        conversationViewModel.uiState.map { it.effectiveTotalUnread }.distinctUntilChanged()
    }.collectAsState(initial = conversationViewModel.uiState.value.effectiveTotalUnread)

    LaunchedEffect(currentTab) {
        isBarVisible = true
        when (currentTab) {
            MainTab.NOTIFICATION -> notificationViewModel.loadNotifications(isRefresh = true)
            MainTab.CHAT -> conversationViewModel.refreshAll()
            else -> Unit
        }
    }

    LaunchedEffect(currentTab, notificationViewModel) {
        if (currentTab == MainTab.NOTIFICATION) {
            notificationViewModel.uiState.map { it.notifications.size }.distinctUntilChanged().collect {
                isBarVisible = true
            }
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

    val threshold = with(LocalDensity.current) { 36.dp.toPx() }
    val nestedScrollConnection = remember(threshold, currentTab) {
        object : NestedScrollConnection {
            private val policy = ScrollPolicy(threshold)
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val next = policy.afterScroll(consumed.y, available.y, isBarVisible)
                if (isBarVisible != next) isBarVisible = next
                return Offset.Zero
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
                .statusBarsPadding()
                .navigationBarsPadding()
                .nestedScroll(nestedScrollConnection)
        ) {
            // Keep scroll positions, not two fully composed screens or two drawing layers.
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

            // 苹果灵动岛 (Dynamic Island) 风格液态玻璃浮动状态栏（严格 5 项，加号正居中）
            GlassFloatingNavigationBar(
                currentTab = currentTab,
                isVisible = isBarVisible,
                unreadMessageCount = conversationCount,
                unreadNotificationCount = notificationCount,
                onTabSelected = { tab ->
                    if (tab != MainTab.CREATE) {
                        if (currentTab == MainTab.HOME && tab == MainTab.HOME) {
                            // 再次点击首页主图/Tab，回到顶部并强制刷新
                            homeRefreshTrigger = System.currentTimeMillis()
                        }
                        currentTab = tab
                    }
                    isBarVisible = true
                },
                onCreateClick = onNavigateToCreatePost,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
