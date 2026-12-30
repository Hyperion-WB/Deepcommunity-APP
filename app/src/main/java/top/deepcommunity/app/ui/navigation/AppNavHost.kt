package top.deepcommunity.app.ui.navigation

import top.deepcommunity.app.core.designsystem.component.LocalChromeScene
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.dockSource
import top.deepcommunity.app.core.designsystem.component.rememberDockBackdrop
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.os.Build
import android.content.res.Configuration
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.channels.Channel
import androidx.compose.runtime.withFrameNanos
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.navigationOwnsHorizontalInsets
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding

import top.deepcommunity.app.core.common.InteractionFrames
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.navigation.compose.hiltViewModel
import top.deepcommunity.app.core.notification.DeepNotificationHelper
import top.deepcommunity.app.ui.notification.NotificationScreen
import top.deepcommunity.app.ui.notification.NotificationViewModel
import top.deepcommunity.app.ui.notification.InboxCategory
import top.deepcommunity.app.ui.notification.openTarget
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import top.deepcommunity.app.ui.auth.LoginScreen
import top.deepcommunity.app.ui.webauth.WebsiteQrLoginScreen
import top.deepcommunity.app.ui.admin.AdminAccessGate
import top.deepcommunity.app.ui.admin.AdminWorkspace
import top.deepcommunity.app.ui.admin.AdminReportsScreen
import top.deepcommunity.app.ui.admin.MobileModerationScreen
import top.deepcommunity.app.ui.admin.SuperAdminToolsScreen
import top.deepcommunity.app.ui.chat.ChatScreen
import top.deepcommunity.app.ui.chat.LocalMentionNavigation
import top.deepcommunity.app.ui.chat.ConversationListScreen
import top.deepcommunity.app.ui.chat.ConversationListViewModel
import top.deepcommunity.app.ui.chat.HistorySearchScreen
import top.deepcommunity.app.ui.common.WebViewScreen
import top.deepcommunity.app.ui.discover.DiscoverScreen
import top.deepcommunity.app.ui.discover.DiscoverViewModel
import top.deepcommunity.app.ui.home.HomeViewModel
import top.deepcommunity.app.ui.farm.NativeFarmScreen
import top.deepcommunity.app.ui.chess.NativeChessScreen
import top.deepcommunity.app.ui.geng.GengBrawlScreen
import top.deepcommunity.app.ui.farm.BorderPawnScreen
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.ui.main.MainScreen
import top.deepcommunity.app.ui.post.CreatePostScreen
import androidx.lifecycle.ViewModelProvider
import top.deepcommunity.app.ui.post.ArticleReaderHistoryOwner
import top.deepcommunity.app.ui.post.PostDetailScreen
import top.deepcommunity.app.ui.profile.AccountSecurityScreen
import top.deepcommunity.app.ui.toolbox.BookshelfScreen
import top.deepcommunity.app.ui.toolbox.FeedbackScreen
import top.deepcommunity.app.ui.toolbox.FriendLinksScreen
import top.deepcommunity.app.ui.toolbox.HabitCheckinScreen
import top.deepcommunity.app.ui.toolbox.HelpCenterScreen
import top.deepcommunity.app.ui.toolbox.RulesScreen
import top.deepcommunity.app.ui.toolbox.NoticePreferencesScreen
import top.deepcommunity.app.ui.toolbox.InteractionSettingsScreen
import top.deepcommunity.app.ui.toolbox.DesktopIconScreen
import top.deepcommunity.app.ui.toolbox.OwnReportsScreen

private enum class TabletSelectionOrigin { Chat, Home, Discover }
private data class TabletSelectionScope(val origin: TabletSelectionOrigin, val ownerId: String)
private data class TabletSelection(val scope: TabletSelectionScope, val id: String, val mentionId: String? = null, val groupHint: Boolean? = null, val titleHint: String? = null)

private fun isArticleRoute(route: String?): Boolean =
    route == Screen.PostDetail.route || route == Screen.FeedPostDetail.route

private fun tabletSelectionScope(navController: NavHostController, entry: NavBackStackEntry?): TabletSelectionScope? {
    val route = entry?.destination?.route ?: return null
    val main = runCatching { navController.getBackStackEntry(Screen.Main.route) }.getOrNull()
    val previous = navController.previousBackStackEntry
    return when {
        route == Screen.ChatDetail.route && main != null -> TabletSelectionScope(TabletSelectionOrigin.Chat, main.id)
        isArticleRoute(route) && previous?.destination?.route == Screen.Discover.route ->
            TabletSelectionScope(TabletSelectionOrigin.Discover, previous.id)
        isArticleRoute(route) && previous?.destination?.route == Screen.Main.route && main != null &&
            (route == Screen.FeedPostDetail.route || entry?.savedStateHandle?.get<String>("tablet_index_origin") == "home") ->
            TabletSelectionScope(TabletSelectionOrigin.Home, main.id)
        else -> null
    }
}

private fun replaceTabletSelection(navController: NavHostController, request: TabletSelection): Boolean {
    val current = navController.currentBackStackEntry ?: return false
    if (tabletSelectionScope(navController, current) != request.scope) return false
    val args = current.arguments
    val same = if (request.scope.origin == TabletSelectionOrigin.Chat)
        args?.getString("convId") == request.id && (request.mentionId == null || args?.getString("mentionId") == request.mentionId)
    else args?.getString("postId") == request.id && args?.getString("commentId").isNullOrBlank()
    if (same) return true
    val destination = when (request.scope.origin) {
        TabletSelectionOrigin.Chat -> Screen.ChatDetail.createRoute(request.id, request.mentionId, request.groupHint, request.titleHint)
        TabletSelectionOrigin.Home -> Screen.FeedPostDetail.createRoute(request.id)
        TabletSelectionOrigin.Discover -> Screen.PostDetail.createRoute(request.id)
    }
    // Replace the actual current destination, not a captured compositional entry.
    // No singleTop reuse: a different article/chat needs its own SavedStateHandle.
    navController.navigate(destination) { popUpTo(current.destination.id) { inclusive = true } }
    val selected = navController.currentBackStackEntry
    return if (request.scope.origin == TabletSelectionOrigin.Chat)
        selected?.arguments?.getString("convId") == request.id
    else selected?.arguments?.getString("postId") == request.id
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun AppNavHost(
    navController: NavHostController,
    startDestination: String,
    appLifecycle: Lifecycle,
    composerShare: LaunchRequest?,
    resolveComposerShare: (Long, (String) -> Boolean) -> Unit,
) {
    // All sidebar taps are serialized by the live navigation scope. Coalesce
    // multiple taps in the same frame, rather than silently rejecting them
    // because currentBackStackEntryAsState has not recomposed yet.
    val context = LocalContext.current
    val selections = remember(navController) { Channel<TabletSelection>(Channel.CONFLATED) }
    var pending by remember(navController) { mutableStateOf<TabletSelection?>(null) }
    LaunchedEffect(navController, selections) {
        for (first in selections) {
            withFrameNanos { }
            var request = first
            while (true) request = selections.tryReceive().getOrNull() ?: break
            if (pending != request) continue
            var handled = false
            try {
                handled = replaceTabletSelection(navController, request)
                // A transient lifecycle/entry mismatch must not swallow the last
                // valid tap. Retry once on the next frame only within its source.
                if (!handled && tabletSelectionScope(navController, navController.currentBackStackEntry) == request.scope &&
                    pending == request) {
                    withFrameNanos { }
                    if (pending == request) handled = replaceTabletSelection(navController, request)
                }
            } catch (e: IllegalArgumentException) {
                Log.w("TabletNavigation", "Ignored invalid detail route: " + e.javaClass.simpleName)
            } catch (e: IllegalStateException) {
                // Navigation can be between a state save and restoration. Do
                // not replay a selection in another account or destination.
                withFrameNanos { }
                if (pending == request && tabletSelectionScope(navController, navController.currentBackStackEntry) == request.scope) {
                    handled = runCatching { replaceTabletSelection(navController, request) }
                        .onFailure { Log.w("TabletNavigation", "Detail replacement not available: " + it.javaClass.simpleName) }
                        .getOrDefault(false)
                }
            } finally {
                if (pending == request) {
                    pending = null
                    if (!handled && tabletSelectionScope(navController, navController.currentBackStackEntry) == request.scope) {
                        Toast.makeText(context, "暂时无法打开，请重试", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
    InteractionFrames(navController) {
        val paneSizing = rememberTabletPaneSizing()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val configuration = LocalConfiguration.current
            val landscapeInsets = navigationOwnsHorizontalInsets(configuration.orientation)
            val density = LocalDensity.current
            val direction = LocalLayoutDirection.current
            val safe = WindowInsets.safeDrawing
            val safeWidth = if (landscapeInsets) with(density) {
                (maxWidth.value - (safe.getLeft(this, direction) + safe.getRight(this, direction)).toDp().value).coerceAtLeast(0f)
            } else maxWidth.value
            val profile = TabletWindowProfile(safeWidth, density.fontScale,
                heightDp = configuration.screenHeightDp.toFloat().takeIf { it > 0f } ?: maxHeight.value,
                smallestWidthDp = configuration.smallestScreenWidthDp.toFloat(),
                landscapeWindow = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
            val active by navController.currentBackStackEntryAsState()
            // Observe the Flow for invalidation, but always use the authoritative
            // entry after a same-frame navigate. The master must never flash off
            // while the Home origin settles or two detail clicks arrive together.
            val observedEntry = active
            val entry = navController.currentBackStackEntry ?: observedEntry
            val main = remember(entry) { runCatching { navController.getBackStackEntry(Screen.Main.route) }.getOrNull() }
            val previous = navController.previousBackStackEntry
            val scope = tabletSelectionScope(navController, entry)
            val chatAvailable = profile.detailSplit && scope?.origin == TabletSelectionOrigin.Chat
            val postAvailable = profile.detailSplit && scope?.origin in setOf(TabletSelectionOrigin.Home, TabletSelectionOrigin.Discover)
            var chatExpanded by rememberSaveable(main?.id) { mutableStateOf(true) }
            var postExpanded by rememberSaveable(main?.id) { mutableStateOf(true) }
            val chatMaster = chatAvailable && chatExpanded
            val postMaster = postAvailable && postExpanded
            val masterControl = when {
                chatAvailable -> TabletMasterControl(chatExpanded) { chatExpanded = !chatExpanded }
                postAvailable -> TabletMasterControl(postExpanded) { postExpanded = !postExpanded }
                else -> null
            }
            fun enqueue(id: String, mentionId: String? = null, groupHint: Boolean? = null, titleHint: String? = null) {
                val owner = scope ?: return
                val request = TabletSelection(owner, id, mentionId, groupHint, titleHint)
                if (id.isBlank() || tabletSelectionScope(navController, navController.currentBackStackEntry) != owner) return
                pending = request
                if (!selections.trySend(request).isSuccess && pending == request) pending = null
            }
            fun closeWorkspace() {
                if (scope == null || tabletSelectionScope(navController, navController.currentBackStackEntry) != scope) return
                pending = null
                while (selections.tryReceive().isSuccess) Unit
                navController.popBackStack()
            }
            val navigationMotion = rememberNavigationMotionPolicy()
            val colors = MaterialTheme.colorScheme
            val insetPaint = if (landscapeInsets) Modifier.drawBehind {
                drawRect(colors.background)
                if (entry?.destination?.route == Screen.Main.route && profile.sideNavigation) {
                    val edge = if (direction == LayoutDirection.Rtl) safe.getRight(this, direction).toFloat()
                        else safe.getLeft(this, direction).toFloat()
                    if (edge > 0f) drawRect(colors.surface,
                        topLeft = Offset(if (direction == LayoutDirection.Rtl) size.width - edge else 0f, 0f),
                        size = Size(edge, size.height))
                }
            }.windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal)) else Modifier
            // A separate background sibling survives route and pane changes.
            // Never expose a recording containing the controls themselves.
            val chromeScene = rememberDockBackdrop()
            Box(Modifier.matchParentSize().dockSource(chromeScene).communityCanvas())
            CompositionLocalProvider(LocalChromeScene provides chromeScene,
                LocalTabletWindow provides profile, LocalTabletPaneSizing provides paneSizing,
                LocalTabletMasterControl provides masterControl, LocalNavigationMotion provides navigationMotion) {
                AdaptiveWindowTransition(profile) {
                TabletWorkspace(
                    showMaster = chatMaster || postMaster,
                    modifier = insetPaint,
                    masterWidth = profile.masterWidth,
                    paneKind = if (postAvailable) TabletPaneKind.Article else TabletPaneKind.Chat,
                    masterStateKey = main?.id ?: "signed-out",
                    detailKey = entry?.id,
                    master = {
                        if (chatAvailable && main != null) {
                            val conversations: ConversationListViewModel = hiltViewModel(main)
                            val state by conversations.uiState.collectAsState()
                            val selected = pending?.takeIf { it.scope == scope }?.id ?: entry?.arguments?.getString("convId").orEmpty()
                            CompositionLocalProvider(LocalMentionNavigation provides { room, message -> enqueue(room, message) }) {
                                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                                    ConversationListScreen(
                                        viewModel = conversations,
                                        startInGroups = pending?.takeIf { it.scope == scope }?.groupHint ?: (entry?.arguments?.getString("groupHint") == "group" || state.groups.any { it.id == selected }),
                                        selectedConversationId = selected,
                                        onConversationClick = { enqueue(it) },
                                        onTypedConversationClick = { id, group, title -> enqueue(id, groupHint = group, titleHint = title) },
                                        onBack = { closeWorkspace() },
                                    )
                                }
                            }
                        } else if (postAvailable) {
                            val selected = pending?.takeIf { it.scope == scope }?.id ?: entry?.arguments?.getString("postId").orEmpty()
                            val back = { closeWorkspace() }
                            if (previous?.destination?.route == Screen.Discover.route) {
                                val vm: DiscoverViewModel = hiltViewModel(previous!!)
                                val state by vm.uiState.collectAsState()
                                TabletPostIndex(state.posts, selected, state.isPostsLoading, state.hasMore, state.errorMessage,
                                    back, { enqueue(it) }, vm::loadMore)
                            } else if (main != null) {
                                val vm: HomeViewModel = hiltViewModel(main)
                                val state by vm.uiState.collectAsState()
                                TabletPostIndex(state.posts, selected, state.isLoading || state.isLoadingMore, !state.isEndReached,
                                    state.errorMessage, back, { enqueue(it) },
                                    { if (state.errorMessage != null) vm.refresh() else vm.loadNextPage() })
                            }
                        }
                    },
                    detail = {
                        SharedTransitionLayout(Modifier.fillMaxSize()) {
                            CommunityGraph(navController, startDestination, this, appLifecycle, composerShare, resolveComposerShare)
                        }
                    },
                )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun CommunityGraph(
    navController: NavHostController,
    startDestination: String,
    sharedScope: SharedTransitionScope,
    appLifecycle: Lifecycle,
    composerShare: LaunchRequest?,
    resolveComposerShare: (Long, (String) -> Boolean) -> Unit,
) {
    // Keep the graph builder stable; a new incoming share is data, not a new graph.
    val currentShare = rememberUpdatedState(composerShare)
    val currentShareResolver = rememberUpdatedState(resolveComposerShare)
    // Register the committed-only interception inside each destination,
    // before its body. Local handlers (draft/IME/sheet etc.) stay nearer to
    // the user and must be able to take priority over a route pop.
    fun NavGraphBuilder.destination(
        route: String,
        arguments: List<NamedNavArgument> = emptyList(),
        content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
    ) = composable(route, arguments) { entry ->
        CommittedDestinationBack(navController, entry)
        content(entry)
    }
    val hero = remember { mutableStateOf<PostHeroPreview?>(null) }
    fun isFeedHero(from: NavBackStackEntry, to: NavBackStackEntry): Boolean {
        val post = when {
            from.destination.route == Screen.Main.route && isArticleRoute(to.destination.route) -> to
            to.destination.route == Screen.Main.route && isArticleRoute(from.destination.route) -> from
            else -> return false
        }
        return hero.value?.id == post.arguments?.getString("postId") &&
            post.arguments?.getString("commentId").isNullOrBlank()
    }
    val allowPageMotion by rememberUpdatedState(LocalNavigationMotion.current)
    val splitWindow by rememberUpdatedState(LocalTabletWindow.current.detailSplit)
    val compactLandscape by rememberUpdatedState(LocalTabletWindow.current.compactLandscape)
    val tabletWindow by rememberUpdatedState(LocalTabletWindow.current.medium || LocalTabletWindow.current.compactLandscape)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val travel by rememberUpdatedState(with(LocalDensity.current) { (if (compactLandscape) 44.dp else 56.dp).roundToPx() } * (if (rtl) -1 else 1))
    fun tabletEnter(back: Boolean = false): EnterTransition =
        slideInHorizontally(tween(if (compactLandscape) 300 else 340, easing = DeepMotion.sceneReveal)) { if (back) -travel else travel } +
            fadeIn(tween(220, easing = DeepMotion.glide), initialAlpha = .76f)
    fun tabletExit(back: Boolean = false): ExitTransition =
        slideOutHorizontally(tween(185, easing = DeepMotion.glide)) { if (back) travel / 3 else -travel / 3 }
    // Entry motion belongs to newly mounted chat/expanded article scenes.
    // It must NOT suppress unrelated destinations opened from a detail, or
    // a return to an already-entered detail whose own arrival is saved.
    fun ownsDetailArrival(entry: NavBackStackEntry): Boolean =
        entry.destination.route == Screen.ChatDetail.route ||
            (splitWindow && isArticleRoute(entry.destination.route))
    fun openMention(entry: NavBackStackEntry, roomId: String, messageId: String) {
        if (navController.currentBackStackEntry == entry) {
            navController.navigate(Screen.ChatDetail.createRoute(roomId, messageId)) { launchSingleTop = true }
        }
    }
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            // Chat owns a single incoming scene animation. Avoid drawing the
            // heavy conversation list underneath a newly mounting timeline.
            if (ownsDetailArrival(targetState)) EnterTransition.None else
            if (allowPageMotion && !splitWindow && isFeedHero(initialState, targetState)) fadeIn(tween(305)) else
            if (allowPageMotion && targetState.destination.route != Screen.Login.route) {
                if (tabletWindow) tabletEnter() else pageEnter()
            } else EnterTransition.None
        },
        exitTransition = {
            if (ownsDetailArrival(targetState) || ownsDetailArrival(initialState)) ExitTransition.None else
            if (allowPageMotion && !splitWindow && isFeedHero(initialState, targetState)) fadeOut(tween(305)) else
            if (allowPageMotion && targetState.destination.route != Screen.Login.route) {
                if (tabletWindow) tabletExit() else pageExit()
            } else ExitTransition.None
        },
        popEnterTransition = {
            if (allowPageMotion && !splitWindow && isFeedHero(initialState, targetState)) fadeIn(tween(305)) else
            if (allowPageMotion && targetState.destination.route != Screen.Login.route) {
                if (tabletWindow) tabletEnter(back = true) else pageEnter(back = true)
            } else EnterTransition.None
        },
        popExitTransition = {
            if (ownsDetailArrival(targetState) || ownsDetailArrival(initialState)) ExitTransition.None else
            if (allowPageMotion && !splitWindow && isFeedHero(initialState, targetState)) fadeOut(tween(305)) else
            if (allowPageMotion && targetState.destination.route != Screen.Login.route) {
                if (tabletWindow) tabletExit(back = true) else pageExit(back = true)
            } else ExitTransition.None
        }
    ) {
        // 登录页面
        destination(Screen.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        // 主容器页面（内嵌悬浮浮岛导航栏 + 首页/发现/通知/我的）
        destination(Screen.Main.route) { entry ->
            val inbox by entry.savedStateHandle.getStateFlow(DeepNotificationHelper.REQUEST_INBOX, false).collectAsState()
            val groupChats by entry.savedStateHandle.getStateFlow(DeepNotificationHelper.REQUEST_GROUP_CHATS, false).collectAsState()
            val chats by entry.savedStateHandle.getStateFlow(REQUEST_CHAT_TAB, false).collectAsState()
            val removedPostId by entry.savedStateHandle.getStateFlow("removed_post", "").collectAsState()
            val postMotion = if (allowPageMotion && !splitWindow) PostCardMotionScope(sharedScope, this) { hero.value = it } else null
            CompositionLocalProvider(
                LocalPostCardMotion provides postMotion,
                LocalMentionNavigation provides { room, message -> openMention(entry, room, message) }
            ) {
                MainScreen(
                    appLifecycle = appLifecycle,
                    removedPostId = removedPostId,
                    removedPostHandled = { if (entry.savedStateHandle.get<String>("removed_post") == it) entry.savedStateHandle["removed_post"] = "" },
                    openChats = chats,
                    chatsHandled = { entry.savedStateHandle[REQUEST_CHAT_TAB] = false },
                    openGroupChats = groupChats,
                    groupChatsHandled = { entry.savedStateHandle[DeepNotificationHelper.REQUEST_GROUP_CHATS] = false },
                    openInbox = inbox,
                    inboxHandled = { entry.savedStateHandle[DeepNotificationHelper.REQUEST_INBOX] = false },
                    onNavigateToPostDetail = { postId ->
                        if (navController.currentBackStackEntry == entry) {
                            navController.navigate(Screen.PostDetail.createRoute(postId)) { launchSingleTop = true }
                        }
                    },
                    onFeedPostClick = { postId ->
                        if (navController.currentBackStackEntry == entry) {
                            // The wide route carries origin atomically. The old
                            // handset route remains intact for phone/deep links.
                            if (splitWindow) navController.navigate(Screen.FeedPostDetail.createRoute(postId))
                            else {
                                navController.navigate(Screen.PostDetail.createRoute(postId)) { launchSingleTop = true }
                                navController.currentBackStackEntry?.savedStateHandle?.set("tablet_index_origin", "home")
                            }
                        }
                    },
                    onOpenIdentityDraft = { draftId ->
                        if (navController.currentBackStackEntry == entry) {
                            navController.navigate(Screen.CreatePost.createRoute(draftId)) { launchSingleTop = true }
                        }
                    },
                    onNavigateToCreatePost = {
                        navController.navigate(Screen.CreatePost.createRoute())
                    },
                    onNavigateToComment = { postId, commentId ->
                        if (navController.currentBackStackEntry == entry) {
                            navController.navigate(Screen.PostDetail.createRoute(postId, commentId)) { launchSingleTop = true }
                        }
                    },
                    onNavigateToChatDetail = { convId ->
                        navController.navigate(Screen.ChatDetail.createRoute(convId)) { launchSingleTop = true }
                    },
                    onNavigateToTypedChat = { convId, group, title ->
                        if (navController.currentBackStackEntry == entry) navController.navigate(
                            Screen.ChatDetail.createRoute(convId, groupHint = group, titleHint = title))
                    },
                    onNavigateToDiscover = {
                        navController.navigate(Screen.Discover.route)
                    },
                    onNavigateRoute = { route ->
                        navController.navigate(route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenWebPage = { url, title ->
                        navController.navigate(Screen.WebView.createRoute(url, title))
                    },
                    onLogoutSuccess = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.Main.route) { inclusive = true }
                        }
                    }
                )
            }
        }

        // A notification tap while editing opens over the existing page.
        // Reuse the main inbox, including its single existing refresh timer.
        destination(Screen.Inbox.route) { entry ->
            val owner = remember(entry) { navController.getBackStackEntry(Screen.Main.route) }
            val inbox: NotificationViewModel = hiltViewModel(owner)
            LaunchedEffect(entry) {
                inbox.loadNotifications(isRefresh = true, page = 1, category = InboxCategory.ALL)
            }
            NotificationScreen(
                viewModel = inbox,
                onBackClick = { navController.popBackStack() },
                onNotificationClick = { notice ->
                    if (notice.actionType in setOf("artist_done","artist_failed")) {
                        inbox.openArtistTarget(notice) { room, message -> openMention(entry, room, message) }
                    } else notice.openTarget(
                        onChat = { navController.navigate(Screen.ChatDetail.createRoute(it)) },
                        onPost = { navController.navigate(Screen.PostDetail.createRoute(it)) },
                        onComment = { postId, commentId ->
                            navController.navigate(Screen.PostDetail.createRoute(postId, commentId)) { launchSingleTop = true }
                        },
                        onGengMail = { mailId ->
                            navController.navigate(Screen.GengBrawl.createRoute(mailId, openInbox = true)) { launchSingleTop = true }
                        },
                        onGameBattle = { id ->
                            navController.navigate(Screen.NativeChess.createRoute(id)) { launchSingleTop = true }
                        },
                    )
                }
            )
        }

        for (screen in listOf(Screen.CommunityChats, Screen.GroupChats)) {
            destination(screen.route) { entry ->
                val owner = remember(entry) { navController.getBackStackEntry(Screen.Main.route) }
                val conversations: ConversationListViewModel = hiltViewModel(owner)
                CompositionLocalProvider(LocalMentionNavigation provides { room, message -> openMention(entry, room, message) }) {
                    ConversationListScreen(
                        viewModel = conversations,
                        startInGroups = screen == Screen.GroupChats,
                        onBack = { navController.popBackStack() },
                        onConversationClick = {
                            navController.navigate(Screen.ChatDetail.createRoute(it)) { launchSingleTop = true }
                        },
                        onTypedConversationClick = { id, group, title ->
                            if (navController.currentBackStackEntry == entry) navController.navigate(
                                Screen.ChatDetail.createRoute(id, groupHint = group, titleHint = title))
                        }
                    )
                }
            }
        }

        // Both handset/deep-link and tablet-home routes use the same real detail.
        for (articleScreen in listOf(Screen.PostDetail, Screen.FeedPostDetail)) {
        destination(
            route = articleScreen.route,
            arguments = listOf(
                navArgument("postId") { type = NavType.StringType },
                navArgument("commentId") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            val postId = entry.arguments?.getString("postId").orEmpty()
            // Sidebar replacement intentionally destroys each detail VM. Keep only a small
            // collection of reading coordinates with Main, never its articles or access proof.
            val readingHistory = remember(entry) {
                if (!entry.arguments?.getString("commentId").isNullOrBlank()) null
                else runCatching { navController.getBackStackEntry(Screen.Main.route) }.getOrNull()?.let {
                    ViewModelProvider(it)[ArticleReaderHistoryOwner::class.java].positions
                }
            }
            val postMotion = if (allowPageMotion && !splitWindow) PostCardMotionScope(sharedScope, this) else null
            CompositionLocalProvider(LocalPostCardMotion provides postMotion) {
                val preview = hero.value?.takeIf { !splitWindow && it.id == postId && entry.arguments?.getString("commentId").isNullOrBlank() }
                Box(Modifier.fillMaxSize().then(if (preview?.cover != null) Modifier.postCardSharedMotion(postId) else Modifier)) {
                    TabletDetailArrival(entry, splitWindow) { PostDetailScreen(
                        heroPreview = preview,
                        readingHistory = readingHistory,
                        onPostRemoved = {
                            if (navController.currentBackStackEntry == entry) {
                                runCatching { navController.getBackStackEntry(Screen.Main.route) }.getOrNull()
                                    ?.savedStateHandle?.set("removed_post", postId)
                                navController.previousBackStackEntry?.takeIf { it.destination.route == Screen.Discover.route }
                                    ?.savedStateHandle?.set("removed_discover_post", postId)
                                navController.popBackStack()
                            }
                        },
                        onBackClick = {
                            if (navController.currentBackStackEntry == entry) navController.popBackStack()
                        }
                    ) }
                }
            }
        }

        }
        // 发帖页面：采用底部上滑模态弹出与向下收起动效
        destination(
            Screen.CreatePost.route,
            arguments = listOf(navArgument("draftId") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { entry ->
            val top by navController.currentBackStackEntryAsState()
            val active = top == entry
            CreatePostScreen(
                onBackClick = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onPostSuccess = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                active = active,
                initialDraftId = entry.arguments?.getString("draftId"),
                share = currentShare.value.takeIf { active },
                resolveShare = { id, accept ->
                    if (navController.currentBackStackEntry == entry) currentShareResolver.value(id, accept)
                },
            )
        }

        destination(
            Screen.CreateWork.route,
            arguments = listOf(navArgument("bookId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { entry ->
            val top by navController.currentBackStackEntryAsState()
            CreatePostScreen(
                onBackClick = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onPostSuccess = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                active = top == entry,
                share = null,
                resolveShare = { _, _ -> },
                initialWorkMode = true,
                initialBookId = entry.arguments?.getString("bookId")
            )
        }

        destination(Screen.AccountSecurity.route) { entry ->
            val context = androidx.compose.ui.platform.LocalContext.current
            AccountSecurityScreen(
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onSignedOut = { message ->
                    if (message.isNotBlank()) android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                    if (navController.currentBackStackEntry == entry) {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.Main.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        destination(Screen.WebsiteQrLogin.route) { entry ->
            WebsiteQrLoginScreen(onBack = {
                if (navController.currentBackStackEntry == entry) navController.popBackStack()
            })
        }
        destination(Screen.AdminWorkspace.route) { entry ->
            fun openAdmin(route: String) {
                if (navController.currentBackStackEntry == entry) {
                    navController.navigate(route) { launchSingleTop = true }
                }
            }
            AdminWorkspace(
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onReports = { openAdmin(Screen.AdminReports.route) },
                onModeration = { openAdmin(Screen.AdminModeration.route) },
                onMembers = { openAdmin(Screen.SuperAdminMembers.route) },
                onBlessings = { openAdmin(Screen.BlessingAdmin.route) },
                onFullWebsite = { openAdmin(Screen.WebView.createRoute(Constants.BASE_URL + "?tab=admin", "完整网页后台")) },
            )
        }
        destination(Screen.AdminReports.route) { entry ->
            val back: () -> Unit = { if (navController.currentBackStackEntry == entry) navController.popBackStack() }
            AdminAccessGate(back) {
                AdminReportsScreen(onBackClick = back, onFullWebsite = {
                    if (navController.currentBackStackEntry == entry) {
                        navController.navigate(Screen.WebView.createRoute(Constants.BASE_URL + "?tab=admin", "完整网页后台")) {
                            launchSingleTop = true
                        }
                    }
                }, onOpenPost = { postId ->
                    if (navController.currentBackStackEntry == entry) {
                        navController.navigate(Screen.PostDetail.createRoute(postId)) { launchSingleTop = true }
                    }
                })
            }
        }
        destination(Screen.AdminModeration.route) { entry ->
            val back: () -> Unit = { if (navController.currentBackStackEntry == entry) navController.popBackStack() }
            AdminAccessGate(back) { MobileModerationScreen(onBack = back) }
        }
        destination(Screen.SuperAdminMembers.route) { entry ->
            val back: () -> Unit = { if (navController.currentBackStackEntry == entry) navController.popBackStack() }
            AdminAccessGate(back, superOnly = true) { SuperAdminToolsScreen(onBack = back) }
        }

        // 发现与百宝箱页面
        destination(Screen.Discover.route) { entry ->
            val removed by entry.savedStateHandle.getStateFlow("removed_discover_post", "").collectAsState()
            DiscoverScreen(
                removedPostId = removed,
                removedPostHandled = { if (entry.savedStateHandle.get<String>("removed_discover_post") == it) entry.savedStateHandle["removed_discover_post"] = "" },
                onBackClick = { navController.popBackStack() },
                onPostClick = { postId ->
                    navController.navigate(Screen.PostDetail.createRoute(postId))
                },
                onNavigateRoute = { route ->
                    navController.navigate(route)
                },
                onOpenWebPage = { url, title ->
                    navController.navigate(Screen.WebView.createRoute(url, title))
                }
            )
        }

        destination(Screen.InteractionSettings.route) { entry ->
            InteractionSettingsScreen(
                onBackClick = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onDesktopIcons = { navController.navigate(Screen.DesktopIcons.route) { launchSingleTop = true } },
            )
        }
        destination(Screen.DesktopIcons.route) { entry ->
            DesktopIconScreen(onBackClick = {
                if (navController.currentBackStackEntry == entry) navController.popBackStack()
            })
        }
        destination(Screen.NoticePreferences.route) {
            NoticePreferencesScreen(onBackClick = { navController.popBackStack() })
        }
        destination(Screen.OwnReports.route) {
            OwnReportsScreen(onBackClick = { navController.popBackStack() }, openPost = { navController.navigate(Screen.PostDetail.createRoute(it)) })
        }

        destination(Screen.BlessingHistory.route, listOf(navArgument("eventId") {
            type = NavType.StringType; nullable = true; defaultValue = null
        })) { entry ->
            top.deepcommunity.app.ui.blessings.BlessingHistoryScreen(
                initialEvent = entry.arguments?.getString("eventId"),
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() }
            )
        }
        destination(Screen.BlessingAdmin.route) { entry ->
            val back: () -> Unit = { if (navController.currentBackStackEntry == entry) navController.popBackStack() }
            AdminAccessGate(back, superOnly = true) {
                top.deepcommunity.app.ui.blessings.BlessingAdminScreen(onBack = back)
            }
        }
        destination(Screen.TravelOffice.route) { entry ->
            val current by navController.currentBackStackEntryAsState()
            top.deepcommunity.app.ui.travel.TravelOfficeScreen(
                active = current == entry, onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() }
            )
        }
        destination(Screen.NativeFarm.route) {
            NativeFarmScreen(onBack = { navController.popBackStack() }, onWeb = {
                navController.navigate(Screen.WebView.createRoute(Constants.BASE_URL + "?tab=farm", "菜园网页版"))
            })
        }
        destination(Screen.GengBrawl.route, listOf(navArgument("mailId") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        }, navArgument("inbox") {
            type = NavType.BoolType
            defaultValue = false
        })) { entry ->
            val top by navController.currentBackStackEntryAsState()
            GengBrawlScreen(
                active = top == entry,
                initialMailId = entry.arguments?.getString("mailId"),
                opensInbox = entry.arguments?.getBoolean("inbox") == true,
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
            )
        }
        destination(Screen.NativeChess.route, listOf(navArgument("matchId") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        })) { entry ->
            val top by navController.currentBackStackEntryAsState()
            NativeChessScreen(
                active = top == entry,
                initialMatchId = entry.arguments?.getString("matchId"),
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
            )
        }
        destination(Screen.BorderPawn.route) { entry ->
            val top by navController.currentBackStackEntryAsState()
            BorderPawnScreen(
                active = top == entry,
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() }
            )
        }

        // Older saved navigation state may still reference these retired routes.
        listOf("recycling_night", "native_expedition").forEach { retiredRoute ->
            destination(retiredRoute) { entry ->
                LaunchedEffect(entry) {
                    if (navController.currentBackStackEntry == entry && !navController.popBackStack()) {
                        navController.navigate(Screen.NativeFarm.route) {
                            popUpTo(retiredRoute) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }
        }

        // 原生社区百宝箱页面
        destination(Screen.HabitCheckin.route) {
            HabitCheckinScreen(onBackClick = { navController.popBackStack() })
        }
        destination(Screen.Bookshelf.route) { entry ->
            val top by navController.currentBackStackEntryAsState()
            BookshelfScreen(
                onBackClick = { navController.popBackStack() },
                onPostClick = { postId ->
                    navController.navigate(Screen.PostDetail.createRoute(postId))
                },
                onWriteWork = { bookId ->
                    if (navController.currentBackStackEntry == entry) navController.navigate(Screen.CreateWork.createRoute(bookId)) {
                        launchSingleTop = true
                    }
                },
                active = top == entry
            )
        }
        destination(Screen.BookLookup.route, arguments = listOf(navArgument("bookId") { type = NavType.StringType })) { entry ->
            val top by navController.currentBackStackEntryAsState()
            BookshelfScreen(
                onBackClick = { navController.popBackStack() },
                onPostClick = { postId -> navController.navigate(Screen.PostDetail.createRoute(postId)) },
                onWriteWork = { bookId ->
                    if (navController.currentBackStackEntry == entry) navController.navigate(Screen.CreateWork.createRoute(bookId)) {
                        launchSingleTop = true
                    }
                },
                active = top == entry,
                initialBookId = entry.arguments?.getString("bookId")
            )
        }
        destination(Screen.Feedback.route) {
            FeedbackScreen(onBackClick = { navController.popBackStack() })
        }
        destination(Screen.FriendLinks.route) {
            FriendLinksScreen(onBackClick = { navController.popBackStack() })
        }
        destination(Screen.HelpCenter.route) {
            HelpCenterScreen(onBackClick = { navController.popBackStack() })
        }
        destination(Screen.Rules.route) {
            RulesScreen(onBackClick = { navController.popBackStack() })
        }

        destination(route = Screen.ChatHistory.route, arguments = listOf(
            navArgument("conversation") { type = NavType.StringType },
            navArgument("group") { type = NavType.BoolType }
        )) { HistorySearchScreen(onBackClick = { navController.popBackStack() }) }

        // 私信会话页面
        destination(
            route = Screen.ChatDetail.route,
            arguments = listOf(
                navArgument("convId") { type = NavType.StringType },
                navArgument("mentionId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("groupHint") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("titleHint") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            val main = remember(entry) { navController.getBackStackEntry(Screen.Main.route) }
            val conversationList: ConversationListViewModel = hiltViewModel(main)
            TabletDetailArrival(entry, enabled = true) { ChatScreen(
                lifecycle = entry.lifecycle,
                onGroupsChanged = conversationList::refreshAll,
                onPostClick = { postId ->
                    if (navController.currentBackStackEntry == entry) {
                        navController.navigate(Screen.PostDetail.createRoute(postId)) { launchSingleTop = true }
                    }
                },
                // The outgoing toolbar is still drawn during pop. A second
                // tap (or a late "leave group" callback) must not pop Main.
                onBackClick = {
                    if (navController.currentBackStackEntry == entry) navController.popBackStack()
                },
                onSearch = { id, group ->
                    if (navController.currentBackStackEntry == entry) {
                        navController.navigate(Screen.ChatHistory.createRoute(id, group)) {
                            launchSingleTop = true
                        }
                    }
                }
            ) }
        }

        // 内置认证同步网页容器
        destination(
            route = Screen.WebView.route,
            arguments = listOf(
                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                navArgument("title") { type = NavType.StringType; defaultValue = "社区网页" }
            )
        ) { backStackEntry ->
            val url = android.net.Uri.decode(backStackEntry.arguments?.getString("url").orEmpty())
            val title = android.net.Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
                .ifBlank { "社区网页" }
            WebViewScreen(
                url = url,
                title = title,
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}


/** AndroidX's non-progress Back callback is below a screen's own handlers,
 * but above NavHost's predictive callback. ON leaves NavHost in charge of
 * progress/commit/cancel; OFF commits a normal animated pop only on release.
 * Do not register a key at the root, to preserve the system's own Back. */
@Composable
private fun CommittedDestinationBack(navController: NavHostController, entry: NavBackStackEntry) {
    if (!supportsDestinationBackPreview(Build.VERSION.SDK_INT)) return
    val context = LocalContext.current
    val preference = remember(context.applicationContext) { BackMotionPreference.observe(context) }
    val preview by preference.collectAsState()
    val current by navController.currentBackStackEntryAsState()
    val enabled = captureCommittedBack(Build.VERSION.SDK_INT, preview, current == entry,
        navController.previousBackStackEntry != null)
    BackHandler(enabled = enabled) {
        if (navController.currentBackStackEntry == entry && navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }
}

