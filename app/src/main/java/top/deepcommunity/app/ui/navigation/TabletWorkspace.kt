package top.deepcommunity.app.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import top.deepcommunity.app.core.designsystem.component.LocalChromeScene
import top.deepcommunity.app.core.designsystem.component.dockGlass
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.sceneArrival
import top.deepcommunity.app.core.designsystem.component.rememberSceneArrival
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
    GlassIconButton(liveGlass = true, onClick = control.toggle) {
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
    detailKey: String? = null,
    master: @Composable () -> Unit,
    detail: @Composable () -> Unit,
) {
    val parentSizing = LocalTabletPaneSizing.current
    val privateSizing = rememberTabletPaneSizing()
    val sizing = parentSizing ?: privateSizing
    val allowMotion = LocalNavigationMotion.current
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
    val layoutMode = LocalTabletWindow.current.presentationKey
    val scene = TabletPaneScene(masterStateKey, detailKey, paneKind, layoutMode, masterIsPrimary, showMaster)
    // Geometry changes are already animated by the outer window. Start the inner
    // viewport at its correct endpoint in the same composition, not a frame later.
    val reveal = remember(masterStateKey, layoutMode) { Animatable(if (showMaster) 1f else 0f) }
    var previous by remember(masterStateKey, layoutMode) { mutableStateOf(scene) }
    var manualTarget by remember(masterStateKey, layoutMode) { mutableStateOf<TabletPaneScene?>(null) }
    val pendingMove = scene.moveFrom(previous)
    val manualResize = allowMotion && (pendingMove == TabletPaneMove.Resize || manualTarget == scene)
    LaunchedEffect(scene, allowMotion) {
        val move = scene.moveFrom(previous)
        previous = scene
        manualTarget = scene.takeIf { allowMotion && move == TabletPaneMove.Resize }
        val target = if (showMaster) 1f else 0f
        try {
            if (allowMotion && move != TabletPaneMove.Settle && reveal.value != target) votes.duringMotion {
                reveal.animateTo(target, tween(if (showMaster) 295 else 235, easing = DeepMotion.sceneReveal))
            } else reveal.snapTo(target)
        } finally {
            if (manualTarget == scene) manualTarget = null
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val total = maxWidth.value
        val referenceWidth = maxOf(total, LocalTabletWindow.current.widthDp)
        val compactLandscape = LocalTabletWindow.current.compactLandscape
        val limits = tabletPaneLimits(total, density.fontScale, compactLandscape)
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
                    settled.animateTo(desired, tween(240, easing = DeepMotion.modalSettle))
                } else settled.snapTo(desired)
            }
        }
        LaunchedEffect(settled, votes) { votes.watchMotion(snapshotFlow { dragging }) }
        // Explicit expand and collapse of the current route animate real allocated
        // width. Do not keep an outgoing account or destination in composition.
        val revealVisible by remember { derivedStateOf { reveal.value > .001f } }
        val keepClosingMaster = manualResize && !split && revealVisible
        val activeWidth: () -> Float = {
            val full = limits.clamp(if (dragging) dragWidth else settled.value)
            when {
                manualResize -> full * reveal.value.coerceIn(0f, 1f)
                split -> full
                masterIsPrimary -> total
                else -> 0f
            }
        }
        val masterVisible = split || masterIsPrimary || keepClosingMaster

        fun settle(width: Float) {
            sizing.store(paneKind, tabletPaneRestWidth(width, total, limits), referenceWidth)
        }
        Row(Modifier.fillMaxSize()) {
            if (masterVisible) {
                // Width is consumed in measure only. The measured lazy list and
                // route retain their original composition and click handlers.
                Box(Modifier.fillMaxHeight().clipToBounds().testTag("tablet-master").layout { measurable, constraints ->
                    val width = activeWidth().dp.roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
                    // Keep the list itself measured at its final width while revealing;
                    // its wrapped names and rows should not reflow on each frame.
                    val contentWidth = if (manualResize) limits.clamp(if (dragging) dragWidth else settled.value)
                        .dp.roundToPx().coerceIn(width, constraints.maxWidth) else width
                    val child = measurable.measure(constraints.copy(minWidth = contentWidth, maxWidth = contentWidth))
                    layout(width, child.height) { child.placeRelative(0, 0) }
                }) {
                    val revealPane = split && !masterIsPrimary && !manualResize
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
            if (split || keepClosingMaster) {
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsDraggedAsState()
                val hovered by interaction.collectIsHoveredAsState()
                val dragState = rememberDraggableState { delta ->
                    dragWidth = limits.clamp(dragWidth + direction * delta / density.density)
                }
                val tint = animateColorAsState(
                    if (dragging || pressed || hovered) colors.primary else colors.outlineVariant,
                    tween(if (allowMotion) 150 else 0), label = "divider-color")
                Box(Modifier.fillMaxHeight().clipToBounds().testTag("tablet-divider").layout { measurable, constraints ->
                    val fixed = TabletDividerDp.dp.roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
                    val width = if (manualResize) (fixed * reveal.value.coerceIn(0f, 1f)).toInt() else fixed
                    val child = measurable.measure(constraints.copy(minWidth = fixed, maxWidth = fixed))
                    layout(width, child.height) { child.placeRelative(0, 0) }
                }
                    .semantics {
                        contentDescription = "调整左右分栏宽度"
                        if (split && !manualResize && limits.maximum > limits.minimum) {
                            progressBarRangeInfo = ProgressBarRangeInfo(activeWidth(), limits.minimum..limits.maximum)
                            setProgress { next -> settle(next); true }
                        }
                    }
                    .onPreviewKeyEvent { event ->
                        if (!split || manualResize || event.type != KeyEventType.KeyDown) false else when (event.key) {
                            Key.DirectionLeft -> { sizing.store(paneKind, limits.clamp(activeWidth() - direction * 24f), referenceWidth); true }
                            Key.DirectionRight -> { sizing.store(paneKind, limits.clamp(activeWidth() + direction * 24f), referenceWidth); true }
                            else -> false
                        }
                    }.focusable().hoverable(interactionSource = interaction)
                    .draggable(state = dragState, orientation = Orientation.Horizontal, interactionSource = interaction,
                        enabled = split && !manualResize,
                        onDragStarted = { settled.stop(); dragWidth = activeWidth(); dragging = true },
                        onDragStopped = {
                            val finalWidth = limits.clamp(dragWidth)
                            settled.snapTo(finalWidth)
                            settle(finalWidth)
                            dragging = false
                        }),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.width(1.dp).fillMaxHeight().drawBehind { drawRect(tint.value.copy(alpha = .55f)) })
                    val handleScale = animateFloatAsState(
                        if (allowMotion && (pressed || dragging || hovered)) 1.10f else 1f,
                        tween(if (allowMotion) 180 else 0, easing = DeepMotion.glide), label = "divider-handle-lift")
                    val handleShape = RoundedCornerShape(12.dp)
                    Box(Modifier.width(17.dp).height(52.dp)
                        .graphicsLayer { scaleY = handleScale.value }
                        .clip(handleShape).background(colors.surfaceVariant.copy(alpha = .84f))
                        .border(1.dp, colors.outlineVariant.copy(alpha = .58f), handleShape)
                        .drawBehind {
                            val radius = 1.7.dp.toPx()
                            for (step in -1..1) drawCircle(tint.value, radius,
                                Offset(size.width / 2f, size.height / 2f + step * 7.dp.toPx()))
                        })
                }
            }
            // The reader is measured at the final width throughout explicit
            // pane reveal, so every message/article line does not wrap per frame.
            // The divider still follows pointer-driven resizing normally.
            val stableReaderMeasure = if (manualResize) Modifier.layout { measurable, constraints ->
                val width = constraints.maxWidth
                val finalWidth = tabletReaderFinalWidth(total, limits.clamp(settled.value), split).dp.roundToPx().coerceAtLeast(1)
                val child = measurable.measure(constraints.copy(minWidth = finalWidth, maxWidth = finalWidth))
                layout(width, child.height) { child.placeRelative(width - child.width, 0) }
            } else Modifier
            Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().background(colors.background)
                .testTag("tablet-detail").then(stableReaderMeasure)) {
                if (!masterIsPrimary || split) detail()
            }
        }

    }
}

/** A mode change is one layout pass, followed by a small visual settle. Keep
 * the same navigation/content slot across compact, landscape and tablet
 * windows, rather than crossfading two heavy trees or scaling text. */
@Composable
internal fun AdaptiveWindowTransition(profile: TabletWindowProfile, content: @Composable () -> Unit) {
    val mode = profile.presentationKey
    val motion = LocalNavigationMotion.current
    val votes = LocalFrameVotes.current
    val surface = MaterialTheme.colorScheme.background
    var previousMode by rememberSaveable { mutableStateOf(mode) }
    val arrival = remember(mode) { Animatable(if (motion && previousMode != mode) 0f else 1f) }
    LaunchedEffect(mode, motion) {
        val changed = previousMode != mode
        previousMode = mode
        if (changed && motion) votes.duringMotion {
            // Wait for the final constraints to be measured before easing in.
            withFrameNanos { }
            arrival.animateTo(1f, tween(if (profile.compactLandscape) 320 else 360, easing = DeepMotion.sceneReveal))
        } else arrival.snapTo(1f)
    }
    val active by remember(arrival) { derivedStateOf { arrival.value < .999f } }
    val sheen = remember(surface) {
        Brush.verticalGradient(listOf(surface.copy(alpha = .16f), surface.copy(alpha = .06f), Color.Transparent))
    }
    val transition = if (motion && active) Modifier.graphicsLayer {
        val remaining = 1f - arrival.value.coerceIn(0f, 1f)
        translationY = 16.dp.toPx() * remaining
    }.drawWithContent {
        drawContent()
        val remaining = 1f - arrival.value.coerceIn(0f, 1f)
        if (remaining > .001f) drawRect(sheen, alpha = remaining)
    } else Modifier
    Box(Modifier.fillMaxSize().clipToBounds().background(surface).then(transition)) { content() }
}

@Composable
internal fun TabletDetailArrival(key: Any?, enabled: Boolean, content: @Composable () -> Unit) {
    val motion = LocalNavigationMotion.current && enabled
    val votes = LocalFrameVotes.current
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val wide = LocalTabletWindow.current.medium || LocalTabletWindow.current.compactLandscape
    val surface = MaterialTheme.colorScheme.background
    val sheen = remember(surface, direction) {
        val tones = listOf(surface.copy(alpha = .25f), surface.copy(alpha = .12f), Color.Transparent)
        Brush.horizontalGradient(if (direction > 0) tones else tones.reversed())
    }
    var entered by rememberSaveable(key) { mutableStateOf(false) }
    val arrival = remember(key) { Animatable(if (motion && !entered) 0f else 1f) }
    LaunchedEffect(key, motion) {
        entered = true
        if (motion && arrival.value < 1f) votes.duringMotion {
            arrival.animateTo(1f, tween(if (wide) 345 else 310, easing = DeepMotion.glide))
        } else arrival.snapTo(1f)
    }
    val travel = Modifier.sceneArrival(arrival.asState(), motion, surface,
        direction * (if (wide) 42f else 30f), if (wide) 8f else 5f, .22f)
    Box(Modifier.fillMaxSize().clipToBounds().background(surface).then(travel)) { content() }
}

@Composable
private fun RailSurface(modifier: Modifier, width: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    val color = MaterialTheme.colorScheme.surface
    val scene = LocalChromeScene.current
    Box(modifier.width(width).fillMaxHeight()) {
        Box(Modifier.matchParentSize().background(color.copy(alpha = if (scene == null) 1f else .68f))
            .dockGlass(scene, 0.dp, color.luminance() < .5f, 0.dp))
        content()
    }
}

@Composable
internal fun TabletMainRail(
    selected: MainTab, unreadChat: Int, unreadNotice: Int,
    onSelect: (MainTab) -> Unit, onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val surface = remember(colors.surface, colors.surfaceVariant) {
        Brush.verticalGradient(listOf(colors.surface.copy(alpha = .12f), colors.surfaceVariant.copy(alpha = .22f), colors.surface.copy(alpha = .12f)))
    }
    RailSurface(modifier, 94.dp) {
        Column(Modifier.fillMaxSize().background(surface)
            .statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag("tablet-navigation-rail"),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val brand = RoundedCornerShape(16.dp)
            Box(Modifier.size(48.dp).clip(brand)
                .background(Brush.verticalGradient(listOf(colors.primary.copy(alpha = .18f), colors.primary.copy(alpha = .055f))))
                .border(1.dp, colors.primary.copy(alpha = .24f), brand), contentAlignment = Alignment.Center) {
                Text("D", style = MaterialTheme.typography.headlineMedium, color = colors.primary, fontWeight = FontWeight.ExtraBold)
            }
            Text("深度社区", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            HorizontalDivider(Modifier.width(46.dp), thickness = 1.dp, color = colors.outlineVariant.copy(alpha = .5f))
            Spacer(Modifier.height(2.dp))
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
                TabletRailDestination(icon, label, count, selected == tab, tab == MainTab.CREATE) {
                    if (tab == MainTab.CREATE) onCreate() else onSelect(tab)
                }
            }
        }
    }
}

/** Small, local press and selection motion. The rail never animates the page's
 * dimensions, and badge updates leave the selection marker in place. */
@Composable
internal fun LandscapeMainRail(
    selected: MainTab, unreadChat: Int, unreadNotice: Int,
    onSelect: (MainTab) -> Unit, onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Short phone windows use icon-only targets, not the tablet's brand
    // header/tall labels or the bottom dock competing with the keyboard.
    RailSurface(modifier, 60.dp) {
        Column(Modifier.fillMaxSize()
            .statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 5.dp, vertical = 4.dp)
            .testTag("landscape-navigation-rail"), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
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
                TabletRailDestination(icon, label, count, selected == tab, tab == MainTab.CREATE, compact = true) {
                    if (tab == MainTab.CREATE) onCreate() else onSelect(tab)
                }
            }
        }
    }
}

@Composable
private fun TabletRailDestination(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    selected: Boolean,
    create: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalNavigationMotion.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val fill = animateColorAsState(when {
        selected -> colors.primaryContainer.copy(alpha = .85f)
        create -> colors.primary.copy(alpha = if (hovered) .20f else .12f)
        hovered || pressed -> colors.surfaceVariant.copy(alpha = .70f)
        else -> Color.Transparent
    }, tween(if (motion) 200 else 0, easing = DeepMotion.sceneReveal), label = "tablet-rail-fill")
    val marker = animateFloatAsState(if (selected) 1f else 0f,
        tween(if (motion) 240 else 0, easing = DeepMotion.sceneReveal), label = "tablet-rail-marker")
    val scale = animateFloatAsState(if (motion && pressed) .92f else 1f,
        if (motion) DeepMotion.press(pressed) else tween(0), label = "tablet-rail-press")
    val ink = if (selected) colors.onPrimaryContainer else if (create) colors.primary else colors.onSurfaceVariant
    val shape = RoundedCornerShape(if (compact) 15.dp else 19.dp)
    val haptic = LocalHapticFeedback.current
    val activate = { haptic.givePulse(Pulse.Selection); onClick() }
    val target = if (create) Modifier.clickable(interactionSource = interaction, indication = null,
        role = Role.Button, onClick = activate) else Modifier.selectable(selected, interactionSource = interaction,
        indication = null, role = Role.Tab, onClick = activate)
    Box(Modifier.fillMaxWidth().heightIn(min = if (compact) 48.dp else 68.dp).clip(shape).hoverable(interaction)
        .drawBehind {
            drawRect(fill.value)
            val p = marker.value.coerceIn(0f, 1f)
            if (p > .001f) {
                val height = 29.dp.toPx() * p
                val width = 3.dp.toPx()
                drawRoundRect(colors.primary.copy(alpha = p),
                    topLeft = Offset(if (rtl) size.width - width else 0f, (size.height - height) / 2f),
                    size = Size(width, height), cornerRadius = CornerRadius(2.dp.toPx()))
            }
        }.then(target).padding(vertical = if (compact) 5.dp else 8.dp, horizontal = 3.dp),
        contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BadgedBox(badge = { if (count > 0) Badge { Text(if (count > 99) "99+" else count.toString()) } }) {
                Icon(icon, contentDescription = if (compact) label else null, tint = ink, modifier = Modifier.size(if (compact) 24.dp else 25.dp)
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value })
            }
            if (!compact) Text(label, color = ink, style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected || create) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun TabletEmptyConversation() {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().communityCanvas().padding(24.dp), contentAlignment = Alignment.Center) {
        val card = RoundedCornerShape(28.dp)
        Column(Modifier.widthIn(max = 410.dp).fillMaxWidth().clip(card)
            .background(Brush.verticalGradient(listOf(colors.surfaceVariant.copy(alpha = .50f), colors.surface.copy(alpha = .76f))))
            .border(1.dp, colors.outlineVariant.copy(alpha = .44f), card).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(76.dp).clip(RoundedCornerShape(24.dp)).background(
                Brush.verticalGradient(listOf(colors.primary.copy(alpha = .2f), colors.primary.copy(alpha = .06f)))),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(38.dp), tint = colors.primary)
            }
            Text("消息工作区", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center)
            Text("从左侧选择一个会话，消息和群聊工具会在这里打开。",
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = .48f))
            Text("拖动分隔线调整阅读宽度 · 横竖屏自动适配", color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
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
    val motion = LocalNavigationMotion.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val rows = remember(posts) { posts.distinctBy { it.id } }
    val selection = rememberUpdatedState(selectedId)
    val haptic = LocalHapticFeedback.current
    val select = rememberUpdatedState(onSelect)
    val selectedIndex = remember(rows, selectedId) { rows.indexOfFirst { it.id == selectedId } }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
    var aligned by rememberSaveable { mutableStateOf<String?>(null) }
    // A restored/deep-linked article may appear after its list request. Retry on
    // absent -> present, not on each feed refresh (which would steal scroll).
    LaunchedEffect(selectedId, selectedIndex >= 0) {
        if (selectedIndex < 0 || aligned == selectedId) return@LaunchedEffect
        aligned = selectedId
        if (!list.isScrollInProgress && list.layoutInfo.visibleItemsInfo.none { it.key == selectedId }) {
            list.requestScrollToItem(selectedIndex)
        }
    }
    Column(Modifier.fillMaxSize().communityCanvas().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 7.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            GlassIconButton(liveGlass = true, onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回原列表") }
            Column(Modifier.weight(1f)) {
                Text("文章列表", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("已载入 ${rows.size} 篇 · 选择后在右侧阅读", style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = colors.outlineVariant.copy(alpha = .45f))
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(rows, key = { it.id }, contentType = { "tablet-post-index" }) { post ->
                val selected by remember(post.id) { derivedStateOf { selection.value == post.id } }
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val hovered by interaction.collectIsHoveredAsState()
                val fill = animateColorAsState(when {
                    selected -> colors.primaryContainer.copy(alpha = .82f)
                    hovered || pressed -> colors.surfaceVariant.copy(alpha = .82f)
                    else -> colors.surfaceVariant.copy(alpha = .36f)
                }, tween(if (motion) 220 else 0, easing = DeepMotion.sceneReveal), label = "tablet-post-selection")
                val highlight = animateFloatAsState(if (selected) 1f else 0f,
                    tween(if (motion) 240 else 0, easing = DeepMotion.sceneReveal), label = "tablet-post-accent")
                val scale = animateFloatAsState(if (motion && pressed) .985f else 1f,
                    if (motion) DeepMotion.press(pressed) else tween(0), label = "tablet-post-press")
                val textInk = if (selected) colors.onPrimaryContainer else colors.onSurface
                val secondaryInk = if (selected) colors.onPrimaryContainer.copy(alpha = .84f) else colors.onSurfaceVariant
                val summary = remember(post.summary) { post.summary?.replace('\n', ' ')?.trim()?.take(92)?.takeIf { it.isNotEmpty() } }
                val category = post.categoryName?.takeIf { it.isNotBlank() }
                Column(Modifier.fillMaxWidth().heightIn(min = 88.dp)
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                    .clip(RoundedCornerShape(16.dp)).hoverable(interaction)
                    .drawBehind {
                        drawRect(fill.value)
                        val p = highlight.value.coerceIn(0f, 1f)
                        if (p > .001f) {
                            val markerWidth = 3.dp.toPx()
                            val markerHeight = size.height * .64f * p
                            drawRoundRect(colors.primary.copy(alpha = p),
                                topLeft = Offset(if (rtl) size.width - markerWidth else 0f, (size.height - markerHeight) / 2f),
                                size = Size(markerWidth, markerHeight), cornerRadius = CornerRadius(2.dp.toPx()))
                        }
                    }
                    .selectable(selected, interactionSource = interaction, indication = null,
                        onClick = { haptic.givePulse(Pulse.Selection); select.value(post.id) }, role = Role.Tab)
                    .padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(post.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, color = textInk)
                    summary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = secondaryInk,
                        maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (category != null) {
                            Text(category, style = MaterialTheme.typography.labelSmall, color = colors.primary,
                                modifier = Modifier.widthIn(max = 86.dp).clip(RoundedCornerShape(6.dp))
                                    .background(colors.primary.copy(alpha = .08f)).padding(horizontal = 6.dp, vertical = 3.dp),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(post.authorNickname ?: post.authorUsername ?: post.author?.nickname ?: "居民",
                            modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = secondaryInk,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(post.createdAt.take(10), style = MaterialTheme.typography.labelSmall, color = secondaryInk,
                            maxLines = 1)
                    }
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
