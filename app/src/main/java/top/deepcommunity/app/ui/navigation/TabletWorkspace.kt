package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.common.watchMotion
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
    val votes = LocalFrameVotes.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (rtl) -1f else 1f
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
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
        val target = if (showMaster) 1f else 0f
        if (allowMotion && reveal.value != target) votes.duringMotion {
            reveal.animateTo(target, tween(245, easing = DeepMotion.sceneReveal))
        } else reveal.snapTo(target)
    }

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val total = maxWidth.value
        val referenceWidth = maxOf(total, LocalTabletWindow.current.widthDp)
        val limits = tabletPaneLimits(total, density.fontScale)
        val split = showMaster && limits.maximum > 0f
        val desired = limits.clamp(sizing.fraction(paneKind).takeIf { it > 0f }?.let { referenceWidth * it } ?: masterWidth)
        // Only a measured workspace width change creates a fresh width holder.
        // Dragging and settling read it in layout, not in composition, so they
        // do not recompose the NavHost and both panes for every pointer event.
        val settled = remember(total, paneKind, split) { Animatable(desired) }
        var dragWidth by remember(total, paneKind, split) { mutableFloatStateOf(desired) }
        var dragging by remember(total, paneKind, split) { mutableStateOf(false) }
        LaunchedEffect(settled, desired, split, dragging, allowMotion) {
            if (split && !dragging) {
                if (allowMotion && settled.value != desired) votes.duringMotion {
                    settled.animateTo(desired, tween(205, easing = DeepMotion.modalSettle))
                } else settled.snapTo(desired)
            }
        }
        LaunchedEffect(settled, votes) { votes.watchMotion(snapshotFlow { dragging }) }
        val activeWidth: () -> Float = {
            if (split) limits.clamp(if (dragging) dragWidth else settled.value)
            else if (masterIsPrimary) total else 0f
        }
        var oldMasterWidth by remember(masterStateKey) { mutableFloatStateOf(0f) }
        LaunchedEffect(settled, split, masterStateKey) {
            if (split) snapshotFlow { activeWidth() }.collect { oldMasterWidth = it }
        }
        val masterVisible = split || masterIsPrimary

        fun settle(width: Float) {
            sizing.store(paneKind, tabletPaneRestWidth(width, total, limits), referenceWidth)
        }
        Row(Modifier.fillMaxSize()) {
            if (masterVisible) {
                // Width is consumed in measure only. The measured lazy list and
                // route retain their original composition and click handlers.
                Box(Modifier.fillMaxHeight().layout { measurable, constraints ->
                    val width = activeWidth().dp.roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
                    val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(width, child.height) { child.placeRelative(0, 0) }
                }.clipToBounds().testTag("tablet-master")) {
                    val revealPane = split && !masterIsPrimary
                    // Draw a small reveal directly; a tablet-sized alpha
                    // graphicsLayer creates a full offscreen render target.
                    val revealModifier = if (revealPane && allowMotion) Modifier.drawWithContent {
                        val p = reveal.value.coerceIn(0f, 1f)
                        if (p >= .999f) drawContent()
                        else if (rtl) clipRect(left = size.width * (1f - p)) {
                            this@drawWithContent.drawContent()
                            drawRect(colors.surface.copy(alpha = .10f * (1f - p)))
                        } else clipRect(right = size.width * p) {
                            this@drawWithContent.drawContent()
                            drawRect(colors.surface.copy(alpha = .10f * (1f - p)))
                        }
                    } else Modifier
                    Box(Modifier.fillMaxSize().then(revealModifier)) {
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
                val tint = animateColorAsState(
                    if (dragging || pressed) colors.primary else colors.outlineVariant,
                    tween(if (allowMotion) 150 else 0), label = "divider-color")
                Box(Modifier.width(TabletDividerDp.dp).fillMaxHeight()
                    .testTag("tablet-divider")
                    .semantics {
                        contentDescription = "调整左右分栏宽度"
                        if (limits.maximum > limits.minimum) {
                            progressBarRangeInfo = ProgressBarRangeInfo(activeWidth(), limits.minimum..limits.maximum)
                            setProgress { next -> settle(next); true }
                        }
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                            Key.DirectionLeft -> { sizing.store(paneKind, limits.clamp(activeWidth() - direction * 24f), referenceWidth); true }
                            Key.DirectionRight -> { sizing.store(paneKind, limits.clamp(activeWidth() + direction * 24f), referenceWidth); true }
                            else -> false
                        }
                    }.focusable()
                    .draggable(state = dragState, orientation = Orientation.Horizontal, interactionSource = interaction,
                        onDragStarted = { settled.stop(); dragWidth = activeWidth(); dragging = true },
                        onDragStopped = {
                            val finalWidth = limits.clamp(dragWidth)
                            settled.snapTo(finalWidth)
                            settle(finalWidth)
                            dragging = false
                        }),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.width(1.dp).fillMaxHeight().drawBehind { drawRect(tint.value.copy(alpha = .65f)) })
                    Box(Modifier.width(if (pressed || dragging) 6.dp else 4.dp).height(42.dp)
                        .clip(RoundedCornerShape(8.dp)).drawBehind { drawRect(tint.value) })
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().testTag("tablet-detail")) {
                // The destination owns its own entry motion. Do not stack a
                // second fullscreen alpha layer over it, or move its hitboxes.
                if (!masterIsPrimary || split) detail()
            }
        }
        val veilVisible by remember { derivedStateOf { reveal.value > .001f } }
        if (!split && !masterIsPrimary && allowMotion && oldMasterWidth > 0f && veilVisible) {
            // An inert, directly drawn closing veil. Never keep a departed
            // account's master content around, nor create an offscreen layer.
            Box(Modifier.align(Alignment.CenterStart).width(minOf(oldMasterWidth + TabletDividerDp, total).dp)
                .fillMaxHeight().drawBehind {
                    val p = reveal.value.coerceIn(0f, 1f)
                    val width = size.width * p
                    if (width > 0f) drawRect(colors.surface.copy(alpha = .17f * p),
                        topLeft = Offset(if (rtl) size.width - width else 0f, 0f), size = Size(width, size.height))
                })
        }
    }
}

@Composable
internal fun TabletDetailArrival(key: Any?, enabled: Boolean, content: @Composable () -> Unit) {
    val motion = rememberThemeMotionAllowed() && enabled
    val votes = LocalFrameVotes.current
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val surface = MaterialTheme.colorScheme.background
    var entered by rememberSaveable { mutableStateOf(false) }
    val arrival = remember(key) { Animatable(if (motion && !entered) 0f else 1f) }
    LaunchedEffect(key, motion) {
        entered = true
        if (motion && arrival.value < 1f) votes.duringMotion {
            withFrameNanos { }
            arrival.animateTo(1f, tween(250, easing = DeepMotion.sceneReveal))
        } else arrival.snapTo(1f)
    }
    // Layout-only travel and a directly drawn fading veil, not an alpha
    // composition of the entire article/chat. No motion on handset routes.
    val travel = if (motion) Modifier.absoluteOffset {
        val p = 1f - arrival.value.coerceIn(0f, 1f)
        IntOffset((direction * 10.dp.toPx() * p).roundToInt(), (2.dp.toPx() * p).roundToInt())
    }.drawWithContent {
        drawContent()
        val p = 1f - arrival.value.coerceIn(0f, 1f)
        if (p > .001f) drawRect(surface.copy(alpha = .12f * p))
    } else Modifier
    Box(Modifier.fillMaxSize().then(travel)) { content() }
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
    val rows = remember(posts) { posts.distinctBy { it.id } }
    val selection = rememberUpdatedState(selectedId)
    val select = rememberUpdatedState(onSelect)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = rows.indexOfFirst { it.id == selectedId }.coerceAtLeast(0))
    LaunchedEffect(selectedId) {
        val target = rows.indexOfFirst { it.id == selectedId }
        if (target >= 0 && !list.isScrollInProgress && list.layoutInfo.visibleItemsInfo.none { it.key == selectedId }) {
            list.requestScrollToItem(target)
        }
    }
    Column(Modifier.fillMaxSize().communityCanvas().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回原列表") }
            Text("文章列表", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(rows, key = { it.id }, contentType = { "tablet-post-index" }) { post ->
                val selected by remember(post.id) { derivedStateOf { selection.value == post.id } }
                val fill = animateColorAsState(if (selected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = .34f),
                    tween(if (motion) 220 else 0, easing = DeepMotion.sceneReveal), label = "tablet-post-selection")
                val ink by animateColorAsState(if (selected) colors.onPrimaryContainer else colors.onSurface,
                    tween(if (motion) 220 else 0), label = "tablet-post-title")
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .drawBehind { drawRect(fill.value) }
                    .selectable(selected, onClick = { select.value(post.id) }, role = Role.Tab)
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
