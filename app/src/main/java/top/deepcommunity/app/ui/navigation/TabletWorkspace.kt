package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material3.*
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.MainTab
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.communityCanvas
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import top.deepcommunity.app.data.model.PostItemDto

internal val LocalTabletWindow = staticCompositionLocalOf { TabletWindowProfile(0f) }

internal enum class TabletPaneKind { Chat, Article }

/** Store only relative UI widths, not conversation/post ids or content. */
@Stable
internal class TabletPaneSizing(chat: Float = 0f, article: Float = 0f) {
    private var chatRatio by mutableFloatStateOf(chat)
    private var articleRatio by mutableFloatStateOf(article)
    fun fraction(kind: TabletPaneKind): Float = when (kind) {
        TabletPaneKind.Chat -> chatRatio
        TabletPaneKind.Article -> articleRatio
    }
    fun store(kind: TabletPaneKind, width: Float, workspace: Float) {
        val ratio = (width / workspace.coerceAtLeast(1f)).coerceIn(0f, 1f)
        when (kind) {
            TabletPaneKind.Chat -> chatRatio = ratio
            TabletPaneKind.Article -> articleRatio = ratio
        }
    }
    companion object {
        val Saver = listSaver<TabletPaneSizing, Float>(
            save = { listOf(it.chatRatio, it.articleRatio) },
            restore = { TabletPaneSizing(it[0], it[1]) }
        )
    }
}
internal val LocalTabletPaneSizing = staticCompositionLocalOf<TabletPaneSizing?> { null }
internal data class TabletMasterControl(val expanded: Boolean, val toggle: () -> Unit)
internal val LocalTabletMasterControl = staticCompositionLocalOf<TabletMasterControl?> { null }

@Composable
internal fun TabletMasterToggleButton() {
    val control = LocalTabletMasterControl.current ?: return
    GlassIconButton(onClick = control.toggle) {
        Icon(if (control.expanded) Icons.Outlined.Fullscreen else Icons.Outlined.FullscreenExit,
            contentDescription = if (control.expanded) "收起侧栏 · 专注当前内容" else "展开侧栏 · 分屏展示")
    }
}

@Composable
internal fun rememberTabletPaneSizing(): TabletPaneSizing =
    rememberSaveable(saver = TabletPaneSizing.Saver) { TabletPaneSizing() }

/** Layout slots stay stable. During dragging only dimensions change; the
 * existing route, view models and scroll state are never replaced. A scene
 * transition reveals the already-measured master without rewrapping chat text
 * every frame. Closing uses an inert veil, never retained private content. */
@Composable
internal fun TabletWorkspace(
    showMaster: Boolean,
    masterWidth: Float,
    modifier: Modifier = Modifier,
    paneKind: TabletPaneKind = TabletPaneKind.Chat,
    masterIsPrimary: Boolean = false,
    masterStateKey: String = "workspace",
    master: @Composable () -> Unit,
    detail: @Composable () -> Unit,
) {
    val parentSizing = LocalTabletPaneSizing.current
    val privateSizing = rememberTabletPaneSizing()
    val sizing = parentSizing ?: privateSizing
    val allowMotion = rememberThemeMotionAllowed()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (rtl) -1f else 1f
    val density = LocalDensity.current
    val holder = rememberSaveableStateHolder()
    var previousScope by rememberSaveable { mutableStateOf(masterStateKey) }
    LaunchedEffect(masterStateKey) {
        if (previousScope != masterStateKey) {
            TabletPaneKind.entries.forEach { holder.removeState("$previousScope:${it.name}") }
            previousScope = masterStateKey
        }
    }
    val reveal = remember { Animatable(if (showMaster && !allowMotion) 1f else 0f) }
    LaunchedEffect(showMaster, allowMotion) {
        if (allowMotion) reveal.animateTo(if (showMaster) 1f else 0f, tween(285, easing = DeepMotion.sceneReveal))
        else reveal.snapTo(if (showMaster) 1f else 0f)
    }

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val total = maxWidth.value
        val referenceWidth = maxOf(total, LocalTabletWindow.current.widthDp)
        val limits = tabletPaneLimits(total, density.fontScale)
        val split = showMaster && limits.maximum > 0f
        val desired = limits.clamp(sizing.fraction(paneKind).takeIf { it > 0f }?.let { referenceWidth * it } ?: masterWidth)
        var dragWidth by remember(total, paneKind, split) { mutableFloatStateOf(desired) }
        var dragging by remember(total, paneKind, split) { mutableStateOf(false) }
        var lastWindow by remember { mutableFloatStateOf(total) }
        val resized = lastWindow != total
        SideEffect { lastWindow = total }
        val activeWidth = if (split) {
            val animated by animateFloatAsState(if (dragging) dragWidth else desired,
                animationSpec = if (!allowMotion || dragging || resized) snap() else tween(240, easing = DeepMotion.modalSettle),
                label = "tablet-divider-settle")
            limits.clamp(if (dragging) dragWidth else animated)
        } else if (masterIsPrimary) total else 0f
        var oldMasterWidth by remember(masterStateKey) { mutableFloatStateOf(0f) }
        SideEffect { if (split) oldMasterWidth = activeWidth }
        val masterVisible = split || masterIsPrimary

        fun settle(width: Float) {
            sizing.store(paneKind, tabletPaneRestWidth(width, total, limits), referenceWidth)
        }
        Row(Modifier.fillMaxSize()) {
            // Keep the master subtree in this slot for compact landing pages.
            // The saveable holder restores scroll/filter state when a side pane
            // is removed on a narrow OS split window or closed.
            if (masterVisible) {
                Box(Modifier.width(activeWidth.dp).fillMaxHeight().clipToBounds().testTag("tablet-master")) {
                    val revealPane = split && !masterIsPrimary
                    Box(Modifier.fillMaxSize().then(if (revealPane && allowMotion) Modifier.drawWithContent {
                        val p = reveal.value.coerceIn(0f, 1f)
                        if (rtl) clipRect(left = size.width * (1f - p)) { this@drawWithContent.drawContent() }
                        else clipRect(right = size.width * p) { this@drawWithContent.drawContent() }
                    } else Modifier).graphicsLayer {
                        val p = if (revealPane && allowMotion) reveal.value else 1f
                        alpha = .58f + .42f * p
                        translationX = -direction * 10.dp.toPx() * (1f - p)
                    }) {
                        holder.SaveableStateProvider("$masterStateKey:${paneKind.name}") { master() }
                    }
                }
            }
            if (split) {
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsDraggedAsState()
                val dragState = rememberDraggableState { delta ->
                    dragWidth = limits.clamp(dragWidth + direction * delta / density.density)
                }
                val tint by animateColorAsState(
                    if (dragging || pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    tween(if (allowMotion) 180 else 0), label = "divider-color")
                Box(Modifier.width(TabletDividerDp.dp).fillMaxHeight()
                    .graphicsLayer { alpha = if (allowMotion && !masterIsPrimary) reveal.value.coerceIn(0f, 1f) else 1f }
                    .testTag("tablet-divider")
                    .semantics {
                        contentDescription = "调整左右分栏宽度"
                        if (limits.maximum > limits.minimum) {
                            progressBarRangeInfo = ProgressBarRangeInfo(activeWidth, limits.minimum..limits.maximum)
                            setProgress { next -> settle(next); true }
                        }
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                            Key.DirectionLeft -> { sizing.store(paneKind, limits.clamp(activeWidth - direction * 24f), referenceWidth); true }
                            Key.DirectionRight -> { sizing.store(paneKind, limits.clamp(activeWidth + direction * 24f), referenceWidth); true }
                            else -> false
                        }
                    }.focusable()
                    .draggable(state = dragState, orientation = Orientation.Horizontal, interactionSource = interaction,
                        onDragStarted = { dragWidth = activeWidth; dragging = true },
                        onDragStopped = { settle(dragWidth); dragging = false }),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.width(1.dp).fillMaxHeight().background(tint.copy(alpha = .65f)))
                    Box(Modifier.width(if (pressed || dragging) 6.dp else 4.dp).height(42.dp)
                        .clip(RoundedCornerShape(8.dp)).background(tint))
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().testTag("tablet-detail")) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val shift = if (!allowMotion || masterIsPrimary) 0f else
                        if (split) 1f - reveal.value else reveal.value
                    translationX = direction * 8.dp.toPx() * shift
                    alpha = 1f - .06f * shift
                }) { if (!masterIsPrimary || split) detail() }
            }
        }
        // The next route gets its final width immediately, while a non-clickable
        // surface slides/fades away. No old rows or account data remain visible.
        if (!split && !masterIsPrimary && allowMotion && oldMasterWidth > 0f && reveal.value > .001f) {
            Box(Modifier.align(Alignment.CenterStart).width(minOf(oldMasterWidth + TabletDividerDp, total).dp)
                .fillMaxHeight().graphicsLayer {
                    val p = reveal.value.coerceIn(0f, 1f)
                    alpha = .28f * p
                    translationX = -direction * size.width * (1f - p)
                }.background(MaterialTheme.colorScheme.surface))
        }
    }
}

@Composable
internal fun TabletDetailArrival(key: Any?, enabled: Boolean, content: @Composable () -> Unit) {
    val motion = rememberThemeMotionAllowed() && enabled
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val arrival = remember(key) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(key, motion) {
        if (motion) arrival.animateTo(1f, tween(290, easing = DeepMotion.sceneReveal))
        else arrival.snapTo(1f)
    }
    // Fixed compositor travel: do not scale text or the conversation list.
    // The width and text wrapping remain stable throughout the animation.
    Box(Modifier.fillMaxSize().graphicsLayer {
        val progress = if (motion) arrival.value.coerceIn(0f, 1f) else 1f
        alpha = .74f + .26f * progress
        translationX = direction * 12.dp.toPx() * (1f - progress)
        translationY = 3.dp.toPx() * (1f - progress)
    }) { content() }
}

@Composable
internal fun TabletMainRail(
    selected: MainTab, unreadChat: Int, unreadNotice: Int,
    onSelect: (MainTab) -> Unit, onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    // Scroll only at unusually short/freeform sizes, and never depend on IME
    // height for the decision to show this rail.
    Column(modifier.width(94.dp).fillMaxHeight().background(colors.surface.copy(alpha = .92f))
        .statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 7.dp, vertical = 12.dp)
        .testTag("tablet-navigation-rail"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("深度", style = MaterialTheme.typography.titleMedium, color = colors.primary, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 6.dp), maxLines = 1)
        MainTab.entries.forEach { tab ->
            val (icon, label) = when (tab) {
                MainTab.HOME -> Icons.Outlined.Home to "首页"
                MainTab.CHAT -> Icons.Outlined.ChatBubbleOutline to "消息"
                MainTab.CREATE -> Icons.Outlined.Add to "发布"
                MainTab.NOTIFICATION -> Icons.Outlined.Notifications to "通知"
                MainTab.PROFILE -> Icons.Outlined.Person to "我的"
            }
            val count = when (tab) {
                MainTab.CHAT -> unreadChat
                MainTab.NOTIFICATION -> unreadNotice
                else -> 0
            }
            NavigationRailItem(
                selected = selected == tab,
                onClick = { if (tab == MainTab.CREATE) onCreate() else onSelect(tab) },
                icon = {
                    BadgedBox(badge = { if (count > 0) Badge { Text(if (count > 99) "99+" else count.toString()) } }) {
                        Icon(icon, contentDescription = label)
                    }
                },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            )
        }
    }
}

@Composable
internal fun TabletEmptyConversation() {
    Box(Modifier.fillMaxSize().communityCanvas().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text("选择一个会话", style = MaterialTheme.typography.titleLarge)
            Text("消息、表情与群聊工具将在这里显示", color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun TabletPostIndex(
    posts: List<PostItemDto>,
    selectedId: String,
    loading: Boolean,
    more: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onMore: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = rememberThemeMotionAllowed()
    val list = rememberLazyListState(initialFirstVisibleItemIndex = posts.indexOfFirst { it.id == selectedId }.coerceAtLeast(0))
    Column(Modifier.fillMaxSize().communityCanvas().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回原列表") }
            Text("文章列表", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(posts.distinctBy { it.id }, key = { it.id }, contentType = { "tablet-post-index" }) { post ->
                val selected = post.id == selectedId
                val fill by animateColorAsState(if (selected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = .34f),
                    tween(if (motion) 220 else 0, easing = DeepMotion.sceneReveal), label = "tablet-post-selection")
                val ink by animateColorAsState(if (selected) colors.onPrimaryContainer else colors.onSurface,
                    tween(if (motion) 220 else 0), label = "tablet-post-title")
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(fill)
                    .selectable(selected, onClick = { onSelect(post.id) }, role = Role.Tab)
                    .padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(post.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = ink)
                    Text(post.authorNickname ?: post.authorUsername ?: post.author?.nickname ?: "居民",
                        style = MaterialTheme.typography.labelMedium, color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (posts.isEmpty() && !loading) item { Text(error ?: "当前列表暂无文章", Modifier.padding(12.dp)) }
            if (loading || more || error != null) item {
                TextButton(onClick = onMore, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "加载中…" else if (error != null) "重试" else "加载更多")
                }
            }
        }
    }
}
