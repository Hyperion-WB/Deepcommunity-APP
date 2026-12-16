package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.watchMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import kotlin.math.roundToInt

enum class MainTab { HOME, CHAT, CREATE, NOTIFICATION, PROFILE }

private val DockInset = 12.dp
internal val DockBallSize = 56.dp

private data class DockMask(val right: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = minOf(right, size.height) * .5f
        return Outline.Rounded(RoundRect(0f, 0f, right, size.height, CornerRadius(radius)))
    }
}

/**
 * A floating dock with stationary hit targets.
 * Keep the background and visual effects behind the interactive content.
 */
@Composable
internal fun GlassFloatingNavigationBar(
    currentTab: MainTab,
    visibility: DockVisibility,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: DockBackdrop? = null,
    unreadMessageCount: Int = 0,
    unreadNotificationCount: Int = 0,
    onCreateClick: () -> Unit = {}
) {
    val scrub = remember { GlassScrub() }
    // Crossing the independent create button should not flash the old tab.
    val highlighted = if (scrub.held) scrub.preview else currentTab.ordinal
    val pressure = animateFloatAsState(
        if (scrub.held) 1f else 0f,
        spring(dampingRatio = .64f, stiffness = if (scrub.held) 915f else 610f), label = "dock-pressure"
    )
    val frames = LocalFrameVotes.current
    val minimized = visibility.hidden
    val motion = animateFloatAsState(
        if (minimized) 1f else 0f,
        spring(dampingRatio = if (minimized) .82f else .77f, stiffness = if (minimized) 480f else 415f),
        visibilityThreshold = .0005f, label = "dock-to-ball"
    )
    // One reversible spring. Read every pixel of it in placement / drawing;
    // only handoff between the two sets of semantics needs a recomposition.
    val compact = remember(motion) { derivedStateOf { motion.value.coerceIn(0f, 1f) } }
    val tabsEnabled by remember(visibility, compact) {
        derivedStateOf { dockTabsEnabled(visibility.hidden, compact.value) }
    }
    LaunchedEffect(motion, frames) {
        frames?.watchMotion(snapshotFlow { motion.value != 0f && motion.value != 1f })
    }
    val accent = MaterialTheme.colorScheme.primary
    val orbBody = MaterialTheme.colorScheme.surface
    val darkOrb = DeepTheme.extended.dark
    val expandSource = remember { MutableInteractionSource() }
    val pressingBall by expandSource.collectIsPressedAsState()
    val pulse = animateFloatAsState(if (pressingBall) 1f else 0f,
        spring(dampingRatio = .62f, stiffness = 860f), label = "dock-ball-touch")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 17.dp, end = 17.dp, top = 18.dp, bottom = DockInset)
            .layout { measurable, constraints ->
                // Centre the expanded dock on a tablet. Move the same retained
                // layer to the physical left without relaying out page content.
                val width = constraints.maxWidth
                val rail = minOf(width, 428.dp.roundToPx())
                val child = measurable.measure(constraints.copy(minWidth = rail, maxWidth = rail))
                layout(width, child.height) {
                    child.place(dockLeft((width - rail) * .5f, compact.value).roundToInt(), 0)
                }
            }
            .drawWithContent {
                // Keep the hit area fixed even when the pressed icon lifts.
                val amount = pressure.value
                val zoom = dockZoom(amount)
                val swell = 1f + pulse.value * .075f
                val centre = Offset(DockBallSize.toPx() * .5f, size.height * .5f)
                translate(0f, -4.dp.toPx() * amount - 2.dp.toPx() * pulse.value) {
                    scale(swell, swell, pivot = centre) {
                        scale(zoom, zoom) { this@drawWithContent.drawContent() }
                    }
                }
            }
            .graphicsLayer { clip = false }
    ) {
        // Clip a shrinking, always-round window onto the same optical layer.
        // Never reallocate a backdrop shader or replace the glass with a FAB.
        GlassChassis(
            Modifier.matchParentSize().graphicsLayer {
                val surface = dockSurface(size.width, size.height, DockBallSize.toPx(), compact.value)
                transformOrigin = TransformOrigin(0f, .5f)
                scaleX = surface.scale
                scaleY = surface.scale
                shape = DockMask(surface.clipRight)
                clip = true
                shadowElevation = 7.dp.toPx()
                ambientShadowColor = Color(0x24000000)
                spotShadowColor = Color(0x43000000)
            }.drawWithCache {
                val r = size.height * .5f
                val glow = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = if (darkOrb) .28f else .34f), Color.Transparent),
                    center = Offset(r * 1.51f, r * 1.72f), radius = (r * .86f).coerceAtLeast(1f)
                )
                val rimInk = if (darkOrb) Color(0xFFE6EDF2) else Color(0xFF5B6978)
                val litRim = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (darkOrb) .44f else .78f),
                    .32f to Color.White.copy(alpha = .12f),
                    .70f to Color.Transparent,
                    1f to Color.White.copy(alpha = if (darkOrb) .26f else .40f),
                    endY = size.height
                )
                onDrawWithContent {
                    drawContent()
                    val t = compact.value
                    val paint = dockOrbExposure(t)
                    if (paint > 0f && r > 2f) {
                        // The chassis is still one sampled rail. Its full-width
                        // rim is clipped, so paint a second, compact contour
                        // against the actual moving mask, not that rail width.
                        val shell = dockSurface(size.width, size.height, DockBallSize.toPx(), t)
                        val w = shell.clipRight
                        val h = size.height
                        val corner = minOf(w, h) * .5f
                        drawRoundRect(orbBody, size = Size(w, h), cornerRadius = CornerRadius(corner),
                            alpha = (if (darkOrb) .39f else .33f) * paint)
                        translate(w - 2f * r, 0f) {
                            drawCircle(glow, r, Offset(r, r), alpha = paint)
                            drawCircle(accent, r, Offset(r, r), alpha = .027f * paint)
                        }
                        // Full 360-degree rim never falls to zero on the
                        // unlit side. Only the inner reflection is directional.
                        val line = .95.dp.toPx() / shell.scale
                        val inset = line * .74f
                        val bounds = Size((w - 2f * inset).coerceAtLeast(0f), (h - 2f * inset).coerceAtLeast(0f))
                        val radius = CornerRadius((corner - inset).coerceAtLeast(0f))
                        drawRoundRect(rimInk, topLeft = Offset(inset, inset), size = bounds,
                            cornerRadius = radius, alpha = (if (darkOrb) .48f else .33f) * paint,
                            style = Stroke(line))
                        val inner = inset + line * .83f
                        drawRoundRect(litRim, topLeft = Offset(inner, inner),
                            size = Size((w - 2f * inner).coerceAtLeast(0f), (h - 2f * inner).coerceAtLeast(0f)),
                            cornerRadius = CornerRadius((corner - inner).coerceAtLeast(0f)),
                            alpha = paint, style = Stroke(line * .66f))
                    }
                }
            }, GlassPlane.Dock, backdrop, DockInset, scrub.held || pressingBall,
            contactX = {
                when {
                    pressingBall -> 0f
                    scrub.held -> scrub.physicalTouchX
                    else -> null
                }
            }
        )
        val selected = currentTab.ordinal
        Layout(
            modifier = Modifier.fillMaxWidth().zIndex(1f).padding(5.dp)
                .then(if (tabsEnabled) Modifier else Modifier.clearAndSetSemantics { })
                .glassSelection(
                    selected = selected,
                    count = MainTab.entries.size,
                    scrub = scrub,
                    onSelect = { onTabSelected(MainTab.entries[it]) },
                    excluded = MainTab.CREATE.ordinal,
                    visibility = visibility,
                    dockPressure = pressure,
                    compact = compact,
                    interactive = tabsEnabled
                ),
            content = {
                DockAction(tabsEnabled, compact, "首页", Icons.Outlined.Home, Icons.Filled.Home,
                    currentTab == MainTab.HOME, accent,
                    highlighted = highlighted == MainTab.HOME.ordinal, lifting = scrub.held) { onTabSelected(MainTab.HOME) }
                DockAction(tabsEnabled, compact, "会话", Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble,
                    currentTab == MainTab.CHAT, accent, unreadMessageCount,
                    highlighted = highlighted == MainTab.CHAT.ordinal, lifting = scrub.held) { onTabSelected(MainTab.CHAT) }
                DockAction(tabsEnabled, compact, "发布", Icons.Filled.Add, Icons.Filled.Add,
                    false, accent, compose = true, onClick = onCreateClick)
                DockAction(tabsEnabled, compact, "通知", Icons.Outlined.Notifications, Icons.Filled.Notifications,
                    currentTab == MainTab.NOTIFICATION, accent, unreadNotificationCount,
                    highlighted = highlighted == MainTab.NOTIFICATION.ordinal, lifting = scrub.held) { onTabSelected(MainTab.NOTIFICATION) }
                DockAction(tabsEnabled, compact, "我的", Icons.Outlined.Person, Icons.Filled.Person,
                    currentTab == MainTab.PROFILE, accent,
                    highlighted = highlighted == MainTab.PROFILE.ordinal, lifting = scrub.held) { onTabSelected(MainTab.PROFILE) }
            }
        ) { actions, constraints ->
            val width = constraints.maxWidth
            val count = actions.size
            val rtl = layoutDirection == LayoutDirection.Rtl
            val cells = actions.mapIndexed { i, action ->
                val slot = if (rtl) count - 1 - i else i
                val left = slot * width / count
                val w = (slot + 1) * width / count - left
                left to action.measure(constraints.copy(minWidth = w, maxWidth = w, minHeight = 0))
            }
            val height = cells.maxOf { it.second.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
            val ballCentre = DockBallSize.toPx() * .5f - 5.dp.roundToPx()
            layout(width, height) {
                cells.forEachIndexed { index, (left, item) ->
                    val current = index == selected
                    val offset = ballCentre - (left + item.width * .5f)
                    item.placeWithLayer(left, (height - item.height) / 2, if (current) 1f else 0f) {
                        val t = compact.value
                        translationX = offset * t
                        // Fade inactive symbols before their paths converge.
                        // Only one persistent icon and its real badge remain.
                        if (!current) alpha = (1f - 3.25f * t).coerceIn(0f, 1f)
                    }
                }
            }
        }
        if (!tabsEnabled) {
            val haptic = LocalHapticFeedback.current
            val label = when (currentTab) {
                MainTab.HOME -> "首页"
                MainTab.CHAT -> "会话"
                MainTab.NOTIFICATION -> "通知"
                MainTab.PROFILE -> "我的"
                MainTab.CREATE -> "发布"
            }
            val unread = when (currentTab) {
                MainTab.CHAT -> unreadMessageCount
                MainTab.NOTIFICATION -> unreadNotificationCount
                else -> 0
            }
            // Only the actual glass area handles touches; the old four slots
            // are free for scrolling and tapping the content underneath.
            Box(Modifier.matchParentSize().zIndex(2f)
                .layout { measurable, constraints ->
                    val w = constraints.maxWidth
                    val h = constraints.maxHeight
                    val surface = dockSurface(w.toFloat(), h.toFloat(), DockBallSize.toPx(), compact.value)
                    val target = measurable.measure(Constraints.fixed(
                        surface.width.roundToInt(), surface.height.roundToInt()
                    ))
                    layout(w, h) { target.place(0, (h - target.height) / 2) }
                }
                .semantics { contentDescription = if (unread > 0) "$label，未读 $unread 条" else label }
                .clickable(expandSource, indication = null, role = Role.Button, onClickLabel = "展开导航栏") {
                    haptic.givePulse(Pulse.Click)
                    visibility.reveal()
                })
        }
    }
}

@Composable
private fun DockAction(
    enabled: Boolean,
    compact: State<Float>,
    label: String,
    outline: ImageVector,
    filled: ImageVector,
    selected: Boolean,
    accent: Color,
    count: Int = 0,
    compose: Boolean = false,
    highlighted: Boolean = selected,
    lifting: Boolean = false,
    onClick: () -> Unit
) {
    val feedback = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            highlighted && lifting -> 1.18f
            pressed && compose -> 1.16f
            highlighted -> 1.08f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = .59f, stiffness = if (pressed || (lifting && highlighted)) 1260f else 780f),
        label = "dock-icon-scale"
    )
    val raised = (highlighted && lifting) || (compose && pressed)
    val height by animateFloatAsState(if (raised) 1f else 0f,
        spring(dampingRatio = .66f, stiffness = if (raised) 1100f else 760f), label = "dock-label-lift")
    // Keep the label's metrics stable. Animate only the isolated icon layer.
    val color = if (highlighted) accent else MaterialTheme.colorScheme.onSurface
    val composeFace = if (compose) {
        val face = DeepTheme.accentBrush
        val dark = DeepTheme.extended.dark
        Modifier.clip(CircleShape).background(face)
            .glassFaceLighting(GlassPlane.Action, dark, tension = { (scale - 1f) / .16f })
            .padding(2.dp)
    } else Modifier
    val click = {
        feedback.givePulse(if (compose || selected) Pulse.Click else Pulse.Selection)
        onClick()
    }
    val action = if (!enabled) Modifier else if (compose) {
        Modifier.clickable(source, indication = null, role = Role.Button, onClick = click)
    } else {
        Modifier.selectable(selected, source, indication = null, role = Role.Tab, onClick = click)
    }
    Column(
        modifier = Modifier.heightIn(min = 54.dp).then(action).graphicsLayer {
            translationY = -4.25.dp.toPx() * height
            scaleX = 1f + .045f * height
            scaleY = scaleX
        }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        BadgedBox(
            modifier = Modifier.graphicsLayer {
                // Move the whole icon/badge unit to the optical centre as the
                // label fades. Retain the text node for keyboard / TalkBack.
                translationY = (14.sp.toPx() + 2.dp.toPx()) * .5f * compact.value
            },
            badge = { UnreadCountBadge(count) }
        ) {
            Icon(
                imageVector = if (highlighted) filled else outline,
                contentDescription = null,
                tint = if (compose) MaterialTheme.colorScheme.onPrimary else color,
                modifier = Modifier.size(24.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        if (compose) rotationZ = (scale - 1f) * 70f
                    }
                    .then(composeFace)
            )
        }
        Text(
            modifier = Modifier.graphicsLayer {
                alpha = (1f - compact.value * 3f).coerceIn(0f, 1f)
                translationY = 2.dp.toPx() * compact.value
            },
            text = label, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            fontSize = 11.sp, lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
