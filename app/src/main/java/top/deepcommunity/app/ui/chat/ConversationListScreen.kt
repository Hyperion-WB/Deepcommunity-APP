package top.deepcommunity.app.ui.chat

import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import top.deepcommunity.app.core.designsystem.component.sceneArrival
import top.deepcommunity.app.core.designsystem.component.rememberSceneArrival
import top.deepcommunity.app.ui.navigation.LocalNavigationMotion
import top.deepcommunity.app.ui.navigation.LocalTabletWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.withFrameNanos
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.duringMotion
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.component.GlassPagerTabs
import top.deepcommunity.app.core.designsystem.component.viewportTopFeather
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.foundation.layout.statusBarsPadding
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.component.communityRow
import androidx.compose.foundation.background
import top.deepcommunity.app.core.designsystem.component.GlassBackButton
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassPullRefresh
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.EntryPointAccessors
import top.deepcommunity.app.core.designsystem.component.GlassContextAction
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu
import top.deepcommunity.app.core.designsystem.component.UserAvatar
import top.deepcommunity.app.core.designsystem.component.UnreadCountBadge
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.ui.admin.AdminGroupDirectorySheet
import top.deepcommunity.app.ui.admin.MobileAdminScope
import top.deepcommunity.app.ui.admin.rememberVerifiedMobileAdminScope

internal val LocalMentionNavigation = staticCompositionLocalOf<(String, String) -> Unit> { { _, _ -> } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationListScreen(
    onConversationClick: (String) -> Unit,
    viewModel: ConversationListViewModel = hiltViewModel(),
    openGroupChats: Boolean = false,
    groupChatsHandled: () -> Unit = {},
    startInGroups: Boolean = false,
    onBack: (() -> Unit)? = null,
    selectedConversationId: String? = null,
    onTypedConversationClick: ((String, Boolean, String) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val appContext = LocalContext.current.applicationContext
    val settings = remember(appContext) {
        EntryPointAccessors.fromApplication(appContext, ConversationSettingsEntryPoint::class.java)
            .conversationSettings()
    }
    val generation by settings.generation.collectAsState()
    val signedIn by settings.signedIn.collectAsState()
    val draftLookup = remember(viewModel, generation, signedIn) {
        { id: String -> if (signedIn) viewModel.draftPreview(id, generation) else flowOf(null) }
    }
    val savedPreferences by settings.state.collectAsState()
    val prefs = savedPreferences.takeIf { signedIn && it.session == generation } ?: ConversationListPreferences()
    var menu by remember(generation, signedIn) { mutableStateOf<ConversationKey?>(null) }
    var showDiscovery by remember(generation, signedIn) { mutableStateOf(false) }
    val adminScope = rememberVerifiedMobileAdminScope(enabled = signedIn, surface = "group-list")
    var showAllGroups by remember(generation, adminScope) { mutableStateOf(false) }
    val compactLandscape = LocalTabletWindow.current.compactLandscape
    val preserveTabletList = LocalTabletWindow.current.detailSplit && signedIn
    var filter by rememberSaveable(generation, signedIn) {
        mutableStateOf(if (preserveTabletList) viewModel.tabletListFilter(generation) ?: ConversationFilter.All else ConversationFilter.All)
    }
    LaunchedEffect(viewModel, generation, preserveTabletList) {
        if (preserveTabletList) {
            viewModel.tabletListFilter(generation)?.let { filter = it }
            snapshotFlow { filter }.collect { viewModel.rememberTabletListFilter(generation, it) }
        }
    }
    val showMentions = filter == ConversationFilter.Mentions && signedIn
    val allowMotion = rememberThemeMotionAllowed()
    val navigationMotion = LocalNavigationMotion.current
    val filterReveal = rememberSceneArrival(filter, navigationMotion, if (compactLandscape) 285 else 310)
    val filterMotion = Modifier.sceneArrival(filterReveal, navigationMotion,
        MaterialTheme.colorScheme.background, 0f, 10f, .20f)
    val inboxState = rememberChatMentionsInboxState(generation)
    val openMention = LocalMentionNavigation.current
    val mentionRepository = rememberChatMentionsRepository()
    LaunchedEffect(generation, signedIn) { settings.refresh() }
    // Retain independent anchors across pager recompositions, loading and
    // returning from a conversation, even if a branch is temporarily empty.
    val privateList = rememberTabletConversationList(viewModel, generation, 0, preserveTabletList)
    val groupList = rememberTabletConversationList(viewModel, generation, 1, preserveTabletList)
    val unreadPrivateList = rememberTabletConversationList(viewModel, generation, 2, preserveTabletList)
    val unreadGroupList = rememberTabletConversationList(viewModel, generation, 3, preserveTabletList)
    val unreadOnly = filter == ConversationFilter.Unread
    val pagerState = rememberPagerState(initialPage = if (startInGroups) 1 else uiState.selectedTab) { 2 }
    // Saved wide master-list state must not override the newly selected group.
    // Do not reselect on unread updates or compete with later user swipes.
    LaunchedEffect(selectedConversationId) {
        if (selectedConversationId != null) {
            val target = if (startInGroups) 1 else if (uiState.conversations.any { it.id == selectedConversationId }) 0 else null
            if (target != null && pagerState.currentPage != target) pagerState.scrollToPage(target)
        }
    }
    LaunchedEffect(openGroupChats) {
        if (openGroupChats) {
            filter = ConversationFilter.All
            pagerState.scrollToPage(1)
            groupChatsHandled()
        }
    }

    // The pager is the source of truth. Swiping across the midpoint must
    // not launch another animation or request data for a canceled gesture.
    LaunchedEffect(pagerState, viewModel) {
        snapshotFlow { pagerState.settledPage }.collect { viewModel.selectTab(it) }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.collect { if (it) menu = null }
    }

    val conversations = remember(uiState.conversations, prefs.privatePins, unreadOnly) {
        pinConversations(filterUnreadConversations(uiState.conversations, unreadOnly, ConversationDto::unreadCount),
            prefs.privatePins, ConversationDto::id)
    }
    val groups = remember(uiState.groups, prefs.groupPins, unreadOnly) {
        pinConversations(filterUnreadConversations(uiState.groups.filter { it.isMember }, unreadOnly, GroupRoomDto::unreadCount),
            prefs.groupPins, GroupRoomDto::id)
    }
    var listFilterBeforeMentions by rememberSaveable(generation, signedIn) { mutableStateOf(ConversationFilter.All) }
    val selectFilter: (ConversationFilter) -> Unit = {
        if (it != filter) {
            menu = null
            if (it == ConversationFilter.Mentions) listFilterBeforeMentions = filter
            filter = it
        }
    }
    val openMenu: (ConversationKey) -> Unit = { key ->
        if (!pagerState.isScrollInProgress) {
            menu = key
            settings.refresh()
        }
    }
    val dismissMenu: () -> Unit = { menu = null }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .communityCanvas()
            .statusBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        ConversationHeader(
            signedIn = signedIn,
            groupActionsVisible = !showMentions && pagerState.settledPage == 1 && signedIn,
            unreadOnly = unreadOnly,
            showMentions = showMentions,
            onBack = onBack,
            onUnread = { selectFilter(if (unreadOnly) ConversationFilter.All else ConversationFilter.Unread) },
            onMentions = {
                selectFilter(if (showMentions) listFilterBeforeMentions else ConversationFilter.Mentions)
            },
            onDiscovery = { showDiscovery = true }
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (showMentions) {
            ChatMentionsPanel(
                state = inboxState,
                onOpenMessage = { openMention(it.roomId, it.id) },
                load = { mentionRepository.getMentions() },
                loadMore = { mentionRepository.getMentions(extended = true) },
                modifier = Modifier.weight(1f).then(filterMotion)
            )
        } else {
            GlassPagerTabs(
                tabs = listOf("私聊会话", "社区群聊"),
                pagerState = pagerState,
                badges = remember(uiState.conversations, uiState.groups, prefs.mutes) {
                    uiState.unreadTabCounts { prefs.mutes?.contains(it) == true }
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            uiState.errorMessage?.let { message ->
                TextButton(onClick = viewModel::pullToRefresh, modifier = Modifier.fillMaxWidth()) {
                    Text("$message · 重试")
                }
            }

            // 集成现代下拉手势刷新，双向支持手势滑动切换私聊/群聊
            GlassPullRefresh(
                isRefreshing = uiState.isRefreshing,
                onRefresh = {
                    viewModel.pullToRefresh()
                    settings.refresh(force = true)
                },
                modifier = Modifier.weight(1f).then(filterMotion)
            ) {
                HorizontalPager(
                    state = pagerState,
                    // On short/split viewports do not eagerly compose another complete
                    // list (and its avatars/draft observers) during the chat entrance.
                    // Both LazyListStates still retain their previous scroll positions.
                    beyondViewportPageCount = if (compactLandscape || preserveTabletList) 0 else 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val active = pagerState.settledPage == page
                    val pageModifier = Modifier.fillMaxSize().then(
                        if (active) Modifier else Modifier.semantics { hideFromAccessibility() }
                    )
                    val pageMenu = menu.takeIf { active }
                    Box(pageModifier) {
                        when (page) {
                            0 -> PrivateChatList(
                                conversations = conversations,
                                listState = if (unreadOnly) unreadPrivateList else privateList,
                                unreadOnly = unreadOnly,
                                isLoading = uiState.isLoading,
                                prefs = prefs,
                                settings = settings,
                                draftLookup = draftLookup,
                                menu = pageMenu,
                                openMenu = openMenu,
                                dismissMenu = dismissMenu,
                                onConversationClick = { id, title ->
                                    if (onTypedConversationClick == null) onConversationClick(id)
                                    else onTypedConversationClick(id, false, title)
                                },
                                selectedId = selectedConversationId
                            )
                            1 -> GroupChatList(
                                groups = groups,
                                listState = if (unreadOnly) unreadGroupList else groupList,
                                unreadOnly = unreadOnly,
                                isLoading = uiState.isLoading,
                                prefs = prefs,
                                settings = settings,
                                draftLookup = draftLookup,
                                menu = pageMenu,
                                openMenu = openMenu,
                                dismissMenu = dismissMenu,
                                onGroupClick = { id, title ->
                                    if (onTypedConversationClick == null) onConversationClick(id)
                                    else onTypedConversationClick(id, true, title)
                                },
                                selectedId = selectedConversationId
                            )
                        }
                    }
                }
            }
        }
    }
    if (showAllGroups && adminScope == MobileAdminScope.Super) {
        AdminGroupDirectorySheet(onDismiss = { showAllGroups = false },
            onOpen = { groupId ->
                showAllGroups = false
                if (onTypedConversationClick == null) onConversationClick(groupId)
                else onTypedConversationClick(groupId, true, "")
            })
    }
    if (showDiscovery) {
        GroupDiscoverySheet(
            onDismiss = { showDiscovery = false },
            onOpen = { groupId ->
                showDiscovery = false
                if (onTypedConversationClick == null) onConversationClick(groupId)
                else onTypedConversationClick(groupId, true, "")
            },
            onChanged = viewModel::refreshAll,
            onOpenDirectory = if (adminScope == MobileAdminScope.Super) ({
                showDiscovery = false
                showAllGroups = true
            }) else null,
        )
    }
}

/** Separate lazy owners for the landing page and the detail sidebar, shared
 * only through a small settled-position anchor. No UI instance is mounted twice. */
@Composable
private fun rememberTabletConversationList(
    viewModel: ConversationListViewModel, generation: Long, key: Int, enabled: Boolean,
): LazyListState {
    val restored = if (enabled) viewModel.tabletListAnchor(generation, key) else null
    val state = rememberLazyListState(restored?.first ?: 0, restored?.second ?: 0)
    LaunchedEffect(viewModel, generation, key, enabled) {
        if (!enabled) return@LaunchedEffect
        viewModel.tabletListAnchor(generation, key)?.let { state.requestScrollToItem(it.first, it.second) }
        snapshotFlow {
            if (state.layoutInfo.totalItemsCount > 0 && !state.isScrollInProgress)
                state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset else null
        }.collect { anchor ->
            if (anchor != null) viewModel.rememberTabletListAnchor(generation, key, anchor.first, anchor.second)
        }
    }
    return state
}

internal enum class ConversationHeaderActions {
    Labels, Icons, Overflow;

    fun width(discovery: Float): Float = when (this) {
        Labels -> 104f + discovery
        Icons -> 152f
        Overflow -> 48f
    }
}

// Widths are measured in dp after text shaping at the current system font scale.
// Keep one touch target on extreme/split widths, without shrinking user text.
internal fun conversationHeaderActions(available: Float, title: Float, discovery: Float,
                                      hasBack: Boolean): ConversationHeaderActions {
    val actions = available - title - (if (hasBack) 58f else 0f) - 8f
    return when {
        actions >= ConversationHeaderActions.Labels.width(discovery) -> ConversationHeaderActions.Labels
        actions >= ConversationHeaderActions.Icons.width(discovery) -> ConversationHeaderActions.Icons
        else -> ConversationHeaderActions.Overflow
    }
}

/** Generic visibility transition: a RowScope transition would influence the
 * header geometry. The action rail owns its measured bounds even when hidden. */
@Composable
private fun ConversationHeaderReveal(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = if (visible) Modifier else Modifier.semantics { hideFromAccessibility() },
        enter = fadeIn(tween(135)),
        exit = fadeOut(tween(105)),
    ) { content() }
}

@Composable
private fun ConversationHeader(
    signedIn: Boolean,
    groupActionsVisible: Boolean,
    unreadOnly: Boolean,
    showMentions: Boolean,
    onBack: (() -> Unit)?,
    onUnread: () -> Unit,
    onMentions: () -> Unit,
    onDiscovery: () -> Unit
) {
    val title = "会话"
    val discovery = "发现／建群"
    val titleStyle = MaterialTheme.typography.headlineMedium
    val actionStyle = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val titleWidth = remember(measurer, density, titleStyle) {
        with(density) { measurer.measure(title, style = titleStyle, maxLines = 1).size.width.toDp() }
    }
    val discoveryWidth = remember(measurer, density, actionStyle) {
        with(density) {
            maxOf(64.dp, measurer.measure(discovery, style = actionStyle, maxLines = 1).size.width.toDp() + 28.dp)
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val edge = if (maxWidth < 280.dp) 12.dp else 20.dp
        val available = (maxWidth - edge * 2).value
        val fit = conversationHeaderActions(available, titleWidth.value, discoveryWidth.value, onBack != null)
        val actionWidth = if (signedIn) fit.width(discoveryWidth.value).dp else 0.dp
        var overflowOpen by remember { mutableStateOf(false) }
        LaunchedEffect(signedIn, fit) {
            if (!signedIn || fit != ConversationHeaderActions.Overflow) overflowOpen = false
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = edge).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                GlassBackButton(onClick = onBack)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = title,
                style = titleStyle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            Spacer(Modifier.width(8.dp))
            // Title width and pager height are independent of which page is settled.
            Box(Modifier.width(actionWidth).height(48.dp), contentAlignment = Alignment.CenterEnd) {
                if (signedIn && fit == ConversationHeaderActions.Overflow) {
                    Box {
                        val active = unreadOnly || showMentions
                        GlassIconButton(
                            liveGlass = true,
                            modifier = Modifier.semantics {
                                if (active) stateDescription = if (unreadOnly) "只看未读" else "正在查看 @我"
                            },
                            onClick = { overflowOpen = true },
                        ) {
                            HeaderActionInk(active) { tint ->
                                Icon(Icons.Outlined.MoreHoriz, "会话工具", Modifier.size(20.dp), tint)
                            }
                        }
                        GlassContextMenu(
                            expanded = overflowOpen,
                            title = "会话工具",
                            onDismissRequest = { overflowOpen = false },
                        ) {
                            GlassContextAction(
                                text = if (unreadOnly) "显示全部会话" else "只看未读",
                                icon = { Icon(Icons.Outlined.FilterList, null, Modifier.size(17.dp)) },
                                onClick = { overflowOpen = false; onUnread() },
                            )
                            GlassContextAction(
                                text = if (showMentions) "返回会话" else "@我",
                                icon = { Icon(Icons.Outlined.AlternateEmail, null, Modifier.size(17.dp)) },
                                onClick = { overflowOpen = false; onMentions() },
                            )
                            if (groupActionsVisible) GlassContextAction(
                                text = discovery,
                                icon = { Icon(Icons.Outlined.GroupAdd, null, Modifier.size(17.dp)) },
                                onClick = { overflowOpen = false; onDiscovery() },
                            )
                        }
                    }
                } else if (signedIn) Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassIconButton(
                        liveGlass = true,
                        modifier = Modifier.semantics { stateDescription = if (unreadOnly) "已开启" else "已关闭" },
                        onClick = onUnread,
                    ) {
                        HeaderActionInk(unreadOnly) { tint ->
                            Icon(Icons.Outlined.FilterList,
                                if (unreadOnly) "显示全部会话" else "只看未读",
                                Modifier.size(19.dp), tint)
                        }
                    }
                    GlassIconButton(liveGlass = true, onClick = onMentions) {
                        HeaderActionInk(showMentions) { tint ->
                            Icon(Icons.Outlined.AlternateEmail,
                                if (showMentions) "返回会话" else "查看提到我的群聊消息",
                                Modifier.size(19.dp), tint)
                        }
                    }
                    val groupWidth = if (fit == ConversationHeaderActions.Labels) discoveryWidth else 48.dp
                    Box(Modifier.width(groupWidth).height(48.dp), contentAlignment = Alignment.Center) {
                        ConversationHeaderReveal(groupActionsVisible) {
                            if (fit == ConversationHeaderActions.Labels) {
                                TextButton(
                                    onClick = onDiscovery,
                                    enabled = groupActionsVisible,
                                    modifier = Modifier.width(discoveryWidth).height(48.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                ) {
                                    Text(discovery, style = actionStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                GlassIconButton(liveGlass = true, enabled = groupActionsVisible, onClick = onDiscovery) {
                                    Icon(Icons.Outlined.GroupAdd, discovery, Modifier.size(20.dp))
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
private fun HeaderActionInk(
    active: Boolean,
    drawIcon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(28.dp).then(
            if (active) Modifier.background(colors.primaryContainer, CircleShape) else Modifier
        ),
        contentAlignment = Alignment.Center,
    ) {
        drawIcon(if (active) colors.onPrimaryContainer else colors.onSurface)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PrivateChatList(
    conversations: List<ConversationDto>,
    listState: LazyListState,
    unreadOnly: Boolean,
    isLoading: Boolean,
    prefs: ConversationListPreferences,
    settings: ConversationListSettings,
    draftLookup: (String) -> Flow<String?>,
    menu: ConversationKey?,
    openMenu: (ConversationKey) -> Unit,
    dismissMenu: () -> Unit,
    onConversationClick: (String, String) -> Unit,
    selectedId: String? = null
) {
    val motionAllowed = rememberThemeMotionAllowed()
    val compactRows = LocalTabletWindow.current.compactLandscape
    val compactBottom = LocalTabletWindow.current.sideNavigation || selectedId != null
    val selection = rememberUpdatedState(selectedId)
    val selectionEnabled = selectedId != null
    if (isLoading && conversations.isEmpty()) {
        ChatLoading()
    } else if (conversations.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = if (unreadOnly) "没有未读私聊" else "暂无私聊会话",
                style = MaterialTheme.typography.bodyMedium,
                color = DeepTheme.extended.textTertiary
            )
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().viewportTopFeather { listState.canScrollBackward },
            contentPadding = PaddingValues(bottom = if (compactBottom) 16.dp else 100.dp, start = if (compactRows) 10.dp else 16.dp, end = if (compactRows) 10.dp else 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactRows) 6.dp else 10.dp)
        ) {
            items(conversations, key = { it.id }, contentType = { "conversation" }) { conv ->
                val chosen by remember(conv.id) { derivedStateOf { selection.value == conv.id } }
                val key = ConversationKey(ConversationKind.DIRECT, conv.id)
                val pinned = prefs.isPinned(key)
                val muted = prefs.mutes?.contains(key)
                Box(Modifier.animateItem(
                    fadeInSpec = null, fadeOutSpec = null,
                    placementSpec = if (motionAllowed) tween(280, easing = DeepMotion.glide) else null
                )) {
                    ConversationItemCard(
                        conversation = conv,
                        draft = conversationDraftPreview(conv.id, draftLookup),
                        pinned = pinned,
                        muted = muted == true,
                        onLongClick = { openMenu(key) },
                        onClick = { onConversationClick(conv.id, conv.displayName) },
                        chosen = chosen,
                        animateSelection = selectionEnabled
                    )
                    ConversationRowMenu(
                        expanded = menu == key,
                        title = conv.displayName,
                        pinned = pinned,
                        muted = muted,
                        loading = prefs.muteLoading,
                        onDismiss = dismissMenu,
                        onPin = { settings.setPinned(key, !pinned) },
                        onMute = { settings.setMuted(key, muted == false) },
                        onRetry = { settings.refresh(force = true) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupChatList(
    groups: List<GroupRoomDto>,
    listState: LazyListState,
    unreadOnly: Boolean,
    isLoading: Boolean,
    prefs: ConversationListPreferences,
    settings: ConversationListSettings,
    draftLookup: (String) -> Flow<String?>,
    menu: ConversationKey?,
    openMenu: (ConversationKey) -> Unit,
    dismissMenu: () -> Unit,
    onGroupClick: (String, String) -> Unit,
    selectedId: String? = null
) {
    val motionAllowed = rememberThemeMotionAllowed()
    val compactRows = LocalTabletWindow.current.compactLandscape
    val compactBottom = LocalTabletWindow.current.sideNavigation || selectedId != null
    val selection = rememberUpdatedState(selectedId)
    val selectionEnabled = selectedId != null
    if (isLoading && groups.isEmpty()) {
        ChatLoading()
    } else if (groups.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = if (unreadOnly) "没有未读群聊" else "暂无群聊",
                style = MaterialTheme.typography.bodyMedium,
                color = DeepTheme.extended.textTertiary
            )
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().viewportTopFeather { listState.canScrollBackward },
            contentPadding = PaddingValues(bottom = if (compactBottom) 16.dp else 100.dp, start = if (compactRows) 10.dp else 16.dp, end = if (compactRows) 10.dp else 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactRows) 6.dp else 10.dp)
        ) {
            items(groups, key = { it.id }, contentType = { "group" }) { group ->
                val chosen by remember(group.id) { derivedStateOf { selection.value == group.id } }
                val key = ConversationKey(ConversationKind.GROUP, group.id)
                val pinned = prefs.isPinned(key)
                val muted = prefs.mutes?.contains(key)
                Box(Modifier.animateItem(
                    fadeInSpec = null, fadeOutSpec = null,
                    placementSpec = if (motionAllowed) tween(280, easing = DeepMotion.glide) else null
                )) {
                    GroupItemCard(
                        group = group,
                        draft = conversationDraftPreview(group.id, draftLookup),
                        pinned = pinned,
                        muted = muted == true,
                        onLongClick = { openMenu(key) },
                        onClick = { onGroupClick(group.id, group.name) },
                        chosen = chosen,
                        animateSelection = selectionEnabled
                    )
                    ConversationRowMenu(
                        expanded = menu == key,
                        title = group.name,
                        pinned = pinned,
                        muted = muted,
                        loading = prefs.muteLoading,
                        onDismiss = dismissMenu,
                        onPin = { settings.setPinned(key, !pinned) },
                        onMute = { settings.setMuted(key, muted == false) },
                        onRetry = { settings.refresh(force = true) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatLoading() {
    val mark = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(5) {
            Row(
                Modifier.fillMaxWidth().height(69.dp)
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
    draft: String?,
    pinned: Boolean,
    muted: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    chosen: Boolean = false,
    animateSelection: Boolean = false
) {
    val compactRows = LocalTabletWindow.current.compactLandscape
    val selectionMotion = rememberThemeMotionAllowed()
    val selectedTint = if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = .12f) else Color.Transparent
    val selectionFill = if (animateSelection) {
        animateColorAsState(selectedTint, tween(if (selectionMotion) 190 else 0, easing = DeepMotion.sceneReveal),
            label = "tablet-conversation-selection")
    } else rememberUpdatedState(selectedTint)
    val preview = remember(conversation.lastMessage, conversation.lastMessagePreview) {
        latestDirectPreview(conversation)
    }
    val shownTime = conversationTimeLabel(conversation.lastMessageAt ?: conversation.lastMessage?.createdAt ?: conversation.updatedAt)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .conversationPress(onClick, onLongClick)
            .communityRow()
            .then(if (animateSelection || chosen) Modifier.clip(RoundedCornerShape(16.dp))
                .drawBehind { drawRect(selectionFill.value) }.semantics { selected = chosen } else Modifier)
            .padding(horizontal = if (compactRows) 10.dp else 14.dp, vertical = if (compactRows) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            avatarUrl = conversation.finalAvatarUrl,
            displayName = conversation.displayName,
            size = if (compactRows) 40.dp else 46.dp
        )

        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            ConversationTitle(conversation.displayName, pinned, muted)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = draftLine(draft, preview),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        ConversationTrailing(
            timeLabel = shownTime,
            unread = conversation.unreadCount,
            muted = muted,
            mentioned = false,
            numericOnly = false,
            onActions = onLongClick,
        )
    }
}

@Composable
private fun GroupItemCard(
    group: GroupRoomDto,
    draft: String?,
    pinned: Boolean,
    muted: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    chosen: Boolean = false,
    animateSelection: Boolean = false
) {
    val compactRows = LocalTabletWindow.current.compactLandscape
    val selectionMotion = rememberThemeMotionAllowed()
    val selectedTint = if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = .12f) else Color.Transparent
    val selectionFill = if (animateSelection) {
        animateColorAsState(selectedTint, tween(if (selectionMotion) 190 else 0, easing = DeepMotion.sceneReveal),
            label = "tablet-conversation-selection")
    } else rememberUpdatedState(selectedTint)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .conversationPress(onClick, onLongClick)
            .communityRow()
            .then(if (animateSelection || chosen) Modifier.clip(RoundedCornerShape(16.dp))
                .drawBehind { drawRect(selectionFill.value) }.semantics { selected = chosen } else Modifier)
            .padding(horizontal = if (compactRows) 10.dp else 14.dp, vertical = if (compactRows) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!group.finalAvatarUrl.isNullOrBlank()) {
            UserAvatar(
                avatarUrl = group.finalAvatarUrl,
                displayName = group.name,
                size = if (compactRows) 40.dp else 46.dp
            )
        } else {
            Box(
                modifier = Modifier
                    .size(if (compactRows) 40.dp else 46.dp)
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
            ConversationTitle(group.name, pinned, muted)
            Spacer(modifier = Modifier.height(4.dp))
            val preview = remember(group.lastMessage, group.lastMessagePreview) { latestGroupPreview(group) }
            Text(
                text = draftLine(draft, preview),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        ConversationTrailing(
            timeLabel = conversationTimeLabel(group.lastMessageAt ?: group.lastMessage?.createdAt)
                .ifEmpty { "${group.memberCount} 人" },
            unread = group.unreadCount,
            muted = muted,
            mentioned = group.unreadCount > 0 && group.unreadMentionCount > 0,
            numericOnly = true,
            onActions = onLongClick,
        )
    }
}

@Composable
private fun ConversationTitle(title: String, pinned: Boolean, muted: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ConversationMarkers(pinned, muted)
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Reserve the trailing gutter even at zero unread, so a live count doesn't
 * move the nickname or preview. A deliberate short left swipe originating
 * here opens the same action menu as long press; the rest of the card remains
 * available for the original private/group horizontal pager.
 */
@Composable
private fun ConversationTrailing(
    timeLabel: String,
    unread: Int,
    muted: Boolean,
    mentioned: Boolean,
    numericOnly: Boolean,
    onActions: () -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val motionAllowed = rememberThemeMotionAllowed()
    val currentActions by rememberUpdatedState(onActions)
    var distance by remember { mutableFloatStateOf(0f) }
    val threshold = with(density) { 38.dp.toPx() }
    val travel = with(density) { 10.dp.toPx() }
    val gutter = with(density) { maxOf(68.dp, 54.sp.toDp() + 12.dp) }
    val reveal by animateFloatAsState(
        targetValue = if (distance < 0f) 1f else 0f,
        animationSpec = tween(if (motionAllowed) 240 else 0, easing = DeepMotion.glide),
        label = "conversation-action-reveal"
    )
    Column(
        modifier = Modifier
            .widthIn(min = gutter)
            .semantics { customActions = listOf(CustomAccessibilityAction("会话操作") { currentActions(); true }) }
            .pointerInput(threshold) {
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragEnd = {
                        val open = conversationActionSwipe(distance, threshold)
                        distance = 0f
                        if (open) {
                            haptic.givePulse(Pulse.Selection)
                            currentActions()
                        }
                    },
                    onDragCancel = { distance = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        distance = (distance + amount).coerceIn(-threshold * 2f, 0f)
                    }
                )
            },
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = timeLabel,
            fontSize = 11.sp,
            color = DeepTheme.extended.textTertiary,
            softWrap = false,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        val badgeHeight = with(density) { maxOf(18.dp, 13.sp.toDp() + 4.dp) }
        Box(Modifier.height(badgeHeight).widthIn(min = gutter), contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.graphicsLayer { translationX = if (motionAllowed) -travel * reveal else 0f; alpha = 1f - reveal }) {
                UnreadCountBadge(unread, muted = muted, mentioned = mentioned, numericOnly = numericOnly)
            }
            if (reveal > 0f) {
                Icon(Icons.Outlined.MoreHoriz, null,
                    Modifier.size(20.dp).graphicsLayer { alpha = reveal },
                    tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun conversationDraftPreview(id: String, lookup: (String) -> Flow<String?>): String? =
    key(lookup, id) {
        val flow = remember(lookup, id) { lookup(id) }
        val preview by flow.collectAsState(initial = null)
        preview
    }

@Composable
private fun draftLine(draft: String?, fallback: String): androidx.compose.ui.text.AnnotatedString {
    val ink = MaterialTheme.colorScheme.tertiary
    return remember(draft, fallback, ink) {
        buildAnnotatedString {
            if (draft == null) append(fallback)
            else {
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.SemiBold)) { append("草稿 · ") }
                append(draft)
            }
        }
    }
}

@Composable
private fun ConversationMarkers(pinned: Boolean, muted: Boolean) {
    if (pinned) Icon(
        Icons.Outlined.PushPin, "已置顶",
        Modifier.padding(end = 4.dp).size(13.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (muted) Icon(
        Icons.Outlined.NotificationsOff, "已开启免打扰",
        Modifier.padding(end = 4.dp).size(13.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ConversationRowMenu(
    expanded: Boolean,
    title: String,
    pinned: Boolean,
    muted: Boolean?,
    loading: Boolean,
    onDismiss: () -> Unit,
    onPin: () -> Unit,
    onMute: () -> Unit,
    onRetry: () -> Unit
) {
    GlassContextMenu(expanded = expanded, title = title, onDismissRequest = onDismiss) {
        GlassContextAction(
            text = if (pinned) "取消置顶" else "置顶会话",
            icon = { Icon(Icons.Outlined.PushPin, null, Modifier.size(17.dp)) },
            onClick = { onDismiss(); onPin() }
        )
        when {
            loading -> Text(
                "正在读取免打扰…",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            muted == null -> GlassContextAction(
                text = "重试读取免打扰",
                icon = { Icon(Icons.Outlined.NotificationsOff, null, Modifier.size(17.dp)) },
                onClick = onRetry,
                separate = true
            )
            else -> GlassContextAction(
                text = if (muted) "关闭免打扰" else "开启免打扰",
                icon = {
                    Icon(if (muted) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                        null, Modifier.size(17.dp))
                },
                onClick = { onDismiss(); onMute() },
                separate = true
            )
        }
    }
}

/** Animate the painted card, never the click target or the containing list. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.conversationPress(onClick: () -> Unit, onLongClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motionAllowed = rememberThemeMotionAllowed()
    val squeeze by animateFloatAsState(if (pressed && motionAllowed) 1f else 0f,
        if (motionAllowed) DeepMotion.press(pressed) else tween(0), label = "conversation-press")
    val haptic = LocalHapticFeedback.current
    return combinedClickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onLongClickLabel = "会话操作",
        onLongClick = onLongClick,
        onClick = { haptic.givePulse(Pulse.Selection); onClick() }
    ).graphicsLayer {
        val p = squeeze.coerceIn(-.10f, 1f)
        scaleX = 1f - .015f * p
        scaleY = 1f - .026f * p
    }
}
