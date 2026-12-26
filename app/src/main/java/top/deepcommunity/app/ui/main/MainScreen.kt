package top.deepcommunity.app.ui.main

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.clearAndSetSemantics
import top.deepcommunity.app.ui.home.LocalPostPeek
import top.deepcommunity.app.ui.home.PostPeekController
import top.deepcommunity.app.ui.home.PostPeekHost
import top.deepcommunity.app.ui.home.PostPeekOverlay
import top.deepcommunity.app.ui.home.postPeekCover
import top.deepcommunity.app.ui.navigation.LocalPostCardMotion
import top.deepcommunity.app.ui.navigation.PostHeroPreview
import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf
import top.deepcommunity.app.core.common.entryRefreshDue
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.core.common.LocalFrameVotes
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material3.MaterialTheme
import kotlin.math.roundToInt
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.navigationBarsPadding
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.rememberDockBackdrop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import top.deepcommunity.app.ui.navigation.LocalNavigationMotion
import top.deepcommunity.app.ui.navigation.TabletMainRail
import top.deepcommunity.app.ui.navigation.LandscapeMainRail
import top.deepcommunity.app.ui.navigation.TabletEmptyConversation
import top.deepcommunity.app.ui.navigation.TabletWorkspace
import top.deepcommunity.app.ui.navigation.TabletPaneKind
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.deepcommunity.app.core.designsystem.component.DockVisibilityFrame
import top.deepcommunity.app.core.designsystem.component.rememberDockVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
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
import top.deepcommunity.app.core.designsystem.component.CommunitySettingsDrawer
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.component.GlassFloatingNavigationBar
import top.deepcommunity.app.core.designsystem.component.MainTab
import top.deepcommunity.app.ui.chat.ConversationListScreen
import top.deepcommunity.app.ui.chat.ConversationListViewModel
import top.deepcommunity.app.ui.chat.ConversationListSettings
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.ui.home.HomeScreen
import top.deepcommunity.app.ui.home.HomeViewModel
import top.deepcommunity.app.ui.notification.NotificationScreen
import top.deepcommunity.app.ui.notification.InboxCategory
import top.deepcommunity.app.ui.notification.openTarget
import top.deepcommunity.app.ui.notification.NotificationViewModel
import top.deepcommunity.app.ui.profile.ProfileScreen

@Composable
fun MainScreen(
    appLifecycle: Lifecycle,
    onNavigateToPostDetail: (String) -> Unit,
    onNavigateToCreatePost: () -> Unit,
    onNavigateToChatDetail: (String) -> Unit,
    onNavigateToTypedChat: (String, Boolean, String) -> Unit = { id, _, _ -> onNavigateToChatDetail(id) },
    onNavigateToComment: (String, String) -> Unit = { postId, _ -> onNavigateToPostDetail(postId) },
    onNavigateToDiscover: () -> Unit = {},
    onNavigateRoute: (String) -> Unit = {},
    onOpenWebPage: (url: String, title: String) -> Unit = { _, _ -> },
    openInbox: Boolean = false,
    inboxHandled: () -> Unit = {},
    openChats: Boolean = false,
    chatsHandled: () -> Unit = {},
    openGroupChats: Boolean = false,
    groupChatsHandled: () -> Unit = {},
    onOpenIdentityDraft: ((String) -> Unit)? = null,
    removedPostId: String = "",
    removedPostHandled: (String) -> Unit = {},
    onFeedPostClick: (String) -> Unit = onNavigateToPostDetail,
    onLogoutSuccess: () -> Unit
) {
    val context = LocalContext.current
    val tablet = LocalTabletWindow.current
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    val backdrop = rememberDockBackdrop()
    val dock = rememberDockVisibility(currentTab)
    var homeRefreshTrigger by remember { mutableStateOf(0L) }

    val homeViewModel: HomeViewModel = hiltViewModel()
    LaunchedEffect(removedPostId, homeViewModel) {
        if (removedPostId.isNotBlank()) homeViewModel.invalidateRemovedPost(removedPostId)
    }
    val chatPreferences = remember(context.applicationContext) {
        dagger.hilt.android.EntryPointAccessors.fromApplication(
            context.applicationContext, top.deepcommunity.app.ui.chat.ConversationSettingsEntryPoint::class.java
        ).conversationSettings()
    }
    val chatAccount by chatPreferences.generation.collectAsState()
    val chatSignedIn by chatPreferences.signedIn.collectAsState()
    LaunchedEffect(chatAccount, chatSignedIn) {
        if (chatSignedIn) chatPreferences.refresh()
    }
    val notificationViewModel: NotificationViewModel = hiltViewModel()
    val conversationViewModel: ConversationListViewModel = hiltViewModel()
    LaunchedEffect(conversationViewModel, appLifecycle) {
        conversationViewModel.bindForeground(appLifecycle)
    }
    val tabState = rememberSaveableStateHolder()
    var stateOwner by rememberSaveable { mutableStateOf(chatAccount) }
    LaunchedEffect(chatAccount) {
        if (stateOwner != chatAccount) {
            MainTab.entries.forEach { tabState.removeState("$stateOwner:${it.name}") }
            stateOwner = chatAccount
            currentTab = MainTab.HOME
            settingsOpen = false
        }
    }
    // Animate one incoming page once per destination, not whenever its data
    // refreshes. The canvas and glass dock are outside that animation.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var entryDirection by remember { mutableStateOf(0f) }
    val allowTabMotion = LocalNavigationMotion.current
    val tabEntry = remember(currentTab) {
        // On a route pop, the host is already revealing this entire screen.
        Animatable(if (allowTabMotion && entryDirection != 0f) 0f else 1f)
    }
    val frames = LocalFrameVotes.current
    val lastInbox = rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(openChats, openGroupChats) {
        if (openChats || openGroupChats) {
            if (currentTab != MainTab.CHAT) {
                entryDirection = if (MainTab.CHAT.ordinal > currentTab.ordinal) 1f else -1f
                currentTab = MainTab.CHAT
            }
            settingsOpen = false
            if (openChats) chatsHandled()
        }
    }
    LaunchedEffect(openInbox) {
        if (openInbox) {
            lastInbox.longValue = SystemClock.elapsedRealtime()
            if (currentTab != MainTab.NOTIFICATION) {
                entryDirection = if (MainTab.NOTIFICATION.ordinal > currentTab.ordinal) 1f else -1f
                currentTab = MainTab.NOTIFICATION
            }
            notificationViewModel.loadNotifications(isRefresh = true, page = 1, category = InboxCategory.ALL)
            settingsOpen = false
            inboxHandled()
        }
    }
    LaunchedEffect(tabEntry, allowTabMotion) {
        if (!allowTabMotion) tabEntry.snapTo(1f)
        else if (tabEntry.value != 1f) {
            frames.duringMotion {
                if (tablet.medium || tablet.compactLandscape) withFrameNanos { }
                tabEntry.animateTo(1f, tween(if (tablet.compactLandscape) 315 else if (tablet.medium) 350 else DeepMotion.tabTravelMillis, easing = DeepMotion.sceneReveal))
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

    val peekController = remember { PostPeekController() }
    val peekNavigate = rememberUpdatedState(onNavigateToPostDetail)
    val peekFeedNavigate = rememberUpdatedState(onFeedPostClick)
    val peekHero = rememberUpdatedState(LocalPostCardMotion.current)
    val peekHost = remember(peekController) {
        PostPeekHost(peekController) { selection ->
            if (peekController.selection === selection) {
                if (selection.home) {
                    val post = selection.post
                    peekHero.value?.capture?.invoke(PostHeroPreview(post.id, post.title, postPeekCover(post)))
                }
                peekController.clear()
                if (selection.home) peekFeedNavigate.value(selection.post.id) else peekNavigate.value(selection.post.id)
            }
        }
    }
    LaunchedEffect(currentTab, settingsOpen) { peekController.clear() }
    val previewBehind = if (peekController.selection != null) Modifier.clearAndSetSemantics {} else Modifier

    val selectMainTab: (MainTab) -> Unit = { tab ->
        if (tab != MainTab.CREATE) {
            if (currentTab == MainTab.HOME && tab == MainTab.HOME) homeRefreshTrigger = System.currentTimeMillis()
            if (tab != currentTab) {
                entryDirection = if (tab.ordinal > currentTab.ordinal) 1f else -1f
                currentTab = tab
            }
        }
    }
    Box(Modifier.fillMaxSize().communityCanvas().navigationBarsPadding()) {
    Row(Modifier.fillMaxSize()) {
        if (tablet.sideNavigation) {
            TabletRailChrome(currentTab, conversationViewModel, notificationViewModel, chatPreferences,
                chatAccount, chatSignedIn, selectMainTab, onNavigateToCreatePost, tablet.compactLandscape, Modifier.then(previewBehind))
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
        Box(
            // Keep the scene capture anchored to the screen. Only the page moves;
            // the dock and its optical material keep the same coordinates.
            Modifier.fillMaxSize().then(previewBehind).then(if (tablet.sideNavigation) Modifier else Modifier.nestedScroll(dock).dockSource(backdrop))
        ) {
            val surface = MaterialTheme.colorScheme.background
            val tabTravel = if (tablet.medium || tablet.compactLandscape) {
                // Retain the same page transition, but never blend an entire
                // tablet-sized component as an offscreen alpha texture.
                if (allowTabMotion) Modifier.graphicsLayer {
                    val remaining = 1f - tabEntry.value.coerceIn(0f, 1f)
                    val shift = (if (tablet.compactLandscape) 38.dp else 52.dp).toPx() * (if (rtl) -1f else 1f)
                    translationX = shift * entryDirection * remaining
                    translationY = 6.dp.toPx() * remaining
                }.drawWithContent {
                    drawContent()
                    val remaining = 1f - tabEntry.value.coerceIn(0f, 1f)
                    if (remaining > .001f) drawRect(surface.copy(alpha = .18f * remaining))
                } else Modifier
            } else Modifier.graphicsLayer {
                val incoming = if (allowTabMotion) tabEntry.value.coerceIn(0f, 1f) else 1f
                val remaining = 1f - incoming
                alpha = DeepMotion.tabArrivalAlpha + (1f - DeepMotion.tabArrivalAlpha) * incoming
                val shift = minOf(10.dp.toPx(), size.width * .028f)
                translationX = (if (rtl) -shift else shift) * entryDirection * remaining
                translationY = 2.dp.toPx() * remaining
            }
            Box(Modifier.fillMaxSize().then(if (tablet.medium || tablet.compactLandscape) Modifier.clipToBounds() else Modifier).then(tabTravel)) {
                CompositionLocalProvider(LocalPostPeek provides peekHost) {
                    tabState.SaveableStateProvider("$chatAccount:${currentTab.name}") {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                onPostClick = { id ->
                                    val feed = homeViewModel.uiState.value
                                    if (!feed.isSearchActive && feed.posts.any { it.id == id }) onFeedPostClick(id)
                                    else onNavigateToPostDetail(id)
                                },
                                onOpenDrawer = { settingsOpen = true },
                                settingsOpen = settingsOpen,
                                onOpenDiscover = onNavigateToDiscover,
                                onOpenWebsiteQrLogin = {
                                    onNavigateRoute(top.deepcommunity.app.ui.navigation.Screen.WebsiteQrLogin.route)
                                },
                                refreshTrigger = homeRefreshTrigger,
                                viewModel = homeViewModel,
                                onSearchBook = { id -> onNavigateRoute(top.deepcommunity.app.ui.navigation.Screen.BookLookup.createRoute(id)) },
                                onSearchChat = onNavigateToChatDetail
                            )
                            MainTab.CHAT -> TabletWorkspace(
                                showMaster = tablet.split,
                                masterWidth = tablet.masterWidth,
                                paneKind = TabletPaneKind.Chat,
                                masterIsPrimary = true,
                                masterStateKey = chatAccount.toString(),
                                master = {
                                    ConversationListScreen(
                                        onConversationClick = onNavigateToChatDetail,
                                        onTypedConversationClick = onNavigateToTypedChat,
                                        viewModel = conversationViewModel,
                                        openGroupChats = openGroupChats,
                                        groupChatsHandled = groupChatsHandled
                                    )
                                },
                                detail = { TabletEmptyConversation() },
                            )
                            MainTab.CREATE -> {} // 浮动发帖按钮
                            MainTab.NOTIFICATION -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.widthIn(max = if (tablet.medium) 920.dp else 1000.dp).fillMaxSize()) {
                                NotificationScreen(
                                viewModel = notificationViewModel,
                                onNotificationClick = {
                                    if (it.actionType in setOf("artist_done", "artist_failed")) {
                                        notificationViewModel.openArtistTarget(it) { room, message ->
                                            if (currentTab == MainTab.NOTIFICATION) onNavigateRoute(top.deepcommunity.app.ui.navigation.Screen.ChatDetail.createRoute(room, message))
                                        }
                                    } else it.openTarget(
                                        onNavigateToChatDetail, onNavigateToPostDetail, onNavigateToComment,
                                        onGengMail = { mailId ->
                                            onNavigateRoute(top.deepcommunity.app.ui.navigation.Screen.GengBrawl.createRoute(mailId, openInbox = true))
                                        },
                                        onGameBattle = { id ->
                                            onNavigateRoute(top.deepcommunity.app.ui.navigation.Screen.NativeChess.createRoute(id))
                                        },
                                    )
                                }
                            )
                                }
                            }
                            MainTab.PROFILE -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.widthIn(max = 1200.dp).fillMaxSize()) { ProfileScreen(
                                onLogoutSuccess = onLogoutSuccess,
                                onPostClick = onNavigateToPostDetail,
                                onAccountSecurity = { onNavigateRoute(top.deepcommunity.app.ui.navigation.Screen.AccountSecurity.route) },
                                onInteractionSettings = { onNavigateRoute(top.deepcommunity.app.ui.navigation.Screen.InteractionSettings.route) },
                                onOpenIdentityDraft = onOpenIdentityDraft,
                                removedPostId = removedPostId,
                                removedPostHandled = removedPostHandled,
                            ) }
                            }
                        }
                    }
                }
            }
        }
        if (!tablet.sideNavigation) DockVisibilityFrame(dock, Modifier.align(Alignment.BottomCenter).then(previewBehind)) {
            // Badge updates invalidate only the dock, not the page or its view models.
            val notificationCount by remember(notificationViewModel) {
                notificationViewModel.uiState.map { it.unreadCount }.distinctUntilChanged()
            }.collectAsState(initial = notificationViewModel.uiState.value.unreadCount)
            val chatList by conversationViewModel.uiState.collectAsState()
            val preferences by chatPreferences.state.collectAsState()
            val mutes = preferences.mutes.takeIf { chatSignedIn && preferences.session == chatAccount }
            val conversationCount = remember(chatList, chatSignedIn, mutes) {
                if (chatSignedIn && mutes != null) chatList.unreadOutsideMute { mutes.contains(it) } else 0
            }
            GlassFloatingNavigationBar(
                currentTab = currentTab,
                backdrop = backdrop,
                unreadMessageCount = conversationCount,
                unreadNotificationCount = notificationCount,
                onTabSelected = selectMainTab,
                onCreateClick = onNavigateToCreatePost,
                visibility = dock
            )
        }
        }
    }
    PostPeekOverlay(peekHost)
    }

    if (settingsOpen) {
        CommunitySettingsDrawer(
            onCloseDrawer = { settingsOpen = false },
            onOpenDiscover = onNavigateToDiscover,
            onNavigateRoute = onNavigateRoute,
            onOpenWebPage = onOpenWebPage
        )
    }
}


/** The actual badge counts are the only observable inputs to this rail. Incoming
 * chat rows/read receipts must not recompose the tablet's whole selected tab. */
@Composable
private fun TabletRailChrome(
    selected: MainTab,
    conversations: ConversationListViewModel,
    notifications: NotificationViewModel,
    settings: ConversationListSettings,
    generation: Long,
    signedIn: Boolean,
    onSelect: (MainTab) -> Unit,
    onCreate: () -> Unit,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val notificationCount by remember(notifications) {
        notifications.uiState.map { it.unreadCount }.distinctUntilChanged()
    }.collectAsState(initial = notifications.uiState.value.unreadCount)
    val conversationCount by remember(conversations, settings, generation, signedIn) {
        combine(conversations.uiState, settings.state) { list, prefs ->
            val mutes = prefs.mutes.takeIf { signedIn && prefs.session == generation }
            if (mutes != null) list.unreadOutsideMute { mutes.contains(it) } else 0
        }.distinctUntilChanged()
    }.collectAsState(initial = settings.state.value.let { prefs ->
        val mutes = prefs.mutes.takeIf { signedIn && prefs.session == generation }
        if (mutes != null) conversations.uiState.value.unreadOutsideMute { mutes.contains(it) } else 0
    })
    if (landscape) LandscapeMainRail(selected, conversationCount, notificationCount, onSelect, onCreate, modifier)
    else TabletMainRail(selected, conversationCount, notificationCount, onSelect, onCreate, modifier)
}
