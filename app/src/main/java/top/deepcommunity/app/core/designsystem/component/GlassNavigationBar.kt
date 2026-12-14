package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.common.LocalFrameVotes
import top.deepcommunity.app.core.common.duringMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import kotlin.math.roundToInt

enum class MainTab { HOME, CHAT, CREATE, NOTIFICATION, PROFILE }

private val DockInset = 12.dp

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
    val collapse = remember { Animatable(0f) }
    val compact = collapse.asState()
    val pressed = visibility.touched
    val minimized = visibility.hidden
    LaunchedEffect(minimized, pressed, frames) {
        // Touching a moving dock freezes the exact geometry under the finger.
        // It remains a real, five-button bar, not a second hidden click target.
        if (pressed) return@LaunchedEffect
        val target = if (minimized) 1f else 0f
        if (collapse.value != target) frames.duringMotion {
            collapse.animateTo(target, tween(if (minimized) 205 else 245))
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .widthIn(max = 462.dp)
            .fillMaxWidth()
            .padding(start = 17.dp, end = 17.dp, top = 18.dp, bottom = DockInset)
            .drawWithContent {
                // Transform a retained drawing, not the pointer-input node.
                // Scaling the latter changes the coordinates under a still finger.
                val amount = pressure.value
                val zoom = dockZoom(amount)
                translate(0f, -4.dp.toPx() * amount) {
                    scale(zoom, zoom) { this@drawWithContent.drawContent() }
                }
            }
            .graphicsLayer { clip = false }
    ) {
        // Leave sampling dimensions fixed: rebuilding a shader on every
        // scroll animation frame would be more costly than the motion itself.
        GlassChassis(Modifier.matchParentSize().graphicsLayer {
            val amount = compact.value
            val inset = 5.dp.roundToPx()
            val inner = dockContentWidth(size.width.roundToInt(), inset, 48.dp.roundToPx(), amount)
            transformOrigin = TransformOrigin(.5f, 1f)
            scaleX = ((inner + 2f * inset) / size.width.coerceAtLeast(1f)).coerceIn(.5f, 1f)
            scaleY = (1f - 2f * inset * amount / size.height.coerceAtLeast(1f)).coerceIn(.5f, 1f)
        }, GlassPlane.Dock, backdrop, DockInset, scrub.held)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(1f)
                // Resize the five actual slots with the glass. The parent
                // overlay keeps constant dimensions, so the list never reflows.
                .layout { measurable, constraints ->
                    val inset = 5.dp.roundToPx()
                    val width = constraints.maxWidth
                    val amount = compact.value
                    val inner = dockContentWidth(width, inset, 48.dp.roundToPx(), amount)
                    val child = measurable.measure(constraints.copy(minWidth = inner, maxWidth = inner))
                    layout(width, (child.height + 2 * inset).coerceIn(constraints.minHeight, constraints.maxHeight)) {
                        child.placeRelative((width - inner) / 2, inset + (inset * amount).roundToInt())
                    }
                }
                .glassSelection(
                    selected = currentTab.ordinal,
                    count = MainTab.entries.size,
                    scrub = scrub,
                    onSelect = { onTabSelected(MainTab.entries[it]) },
                    excluded = MainTab.CREATE.ordinal,
                    visibility = visibility,
                    dockPressure = pressure,
                    compact = compact
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockAction(Modifier.weight(1f), compact, "首页", Icons.Outlined.Home, Icons.Filled.Home,
                currentTab == MainTab.HOME, accent,
                highlighted = highlighted == MainTab.HOME.ordinal, lifting = scrub.held) { onTabSelected(MainTab.HOME) }
            DockAction(Modifier.weight(1f), compact, "会话", Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble,
                currentTab == MainTab.CHAT, accent, unreadMessageCount,
                highlighted = highlighted == MainTab.CHAT.ordinal, lifting = scrub.held) { onTabSelected(MainTab.CHAT) }
            DockAction(Modifier.weight(1f), compact, "发布", Icons.Filled.Add, Icons.Filled.Add,
                false, accent, compose = true, onClick = onCreateClick)
            DockAction(Modifier.weight(1f), compact, "通知", Icons.Outlined.Notifications, Icons.Filled.Notifications,
                currentTab == MainTab.NOTIFICATION, accent, unreadNotificationCount,
                highlighted = highlighted == MainTab.NOTIFICATION.ordinal, lifting = scrub.held) { onTabSelected(MainTab.NOTIFICATION) }
            DockAction(Modifier.weight(1f), compact, "我的", Icons.Outlined.Person, Icons.Filled.Person,
                currentTab == MainTab.PROFILE, accent,
                highlighted = highlighted == MainTab.PROFILE.ordinal, lifting = scrub.held) { onTabSelected(MainTab.PROFILE) }
        }
    }
}

@Composable
private fun DockAction(
    modifier: Modifier,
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
        Modifier.background(face, CircleShape)
            .drawWithCache {
                val gleam = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = .28f), Color.Transparent),
                    center = Offset(size.width * .33f, size.height * .02f),
                    radius = size.minDimension.coerceAtLeast(1f) * .48f
                )
                onDrawBehind { drawCircle(gleam) }
            }
            .padding(2.dp)
    } else Modifier
    val click = {
        feedback.givePulse(if (compose || selected) Pulse.Click else Pulse.Selection)
        onClick()
    }
    val action = if (compose) {
        Modifier.clickable(source, indication = null, role = Role.Button, onClick = click)
    } else {
        Modifier.selectable(selected, source, indication = null, role = Role.Tab, onClick = click)
    }
    Column(
        modifier = modifier.heightIn(min = 54.dp).then(action).graphicsLayer {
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
                alpha = (1f - compact.value * 1.5f).coerceIn(0f, 1f)
                translationY = 2.dp.toPx() * compact.value
            },
            text = label, color = color, maxLines = 1, fontSize = 11.sp, lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
