package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.theme.AccentError
import top.deepcommunity.app.core.designsystem.theme.DeepMotion

enum class MainTab { HOME, CHAT, CREATE, NOTIFICATION, PROFILE }

private val DockInset = 10.dp

/**
 * A stationary, labelled dock. The selection moves, not the hit targets.
 * Keep the background and visual effects behind the interactive content.
 */
@Composable
internal fun GlassFloatingNavigationBar(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: DockBackdrop? = null,
    unreadMessageCount: Int = 0,
    unreadNotificationCount: Int = 0,
    onCreateClick: () -> Unit = {}
) {
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    val accent = if (dark) Color(0xFFE4F5FF) else Color(0xFF00346F)
    val tint = if (dark) Color(0xFF0E1929) else Color(0xFFF8FBFF)
    val rim = remember(dark) {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = if (dark) 0.72f else 1f),
            0.24f to Color.White.copy(alpha = if (dark) 0.24f else 0.78f),
            0.68f to if (dark) Color(0x405F83AD) else Color(0x42697F99),
            1f to Color.White.copy(alpha = if (dark) 0.54f else 0.95f)
        )
    }
    val live = backdrop != null
    val veil = remember(tint, live) {
        // A clear perimeter lets the lens bend the scene. Keep a denser
        // band behind the symbols and labels, even over a black or white photo.
        val centre = if (!live) 1f else if (dark) 0.71f else 0.65f
        val edge = if (!live) 1f else if (dark) 0.32f else 0.23f
        Brush.verticalGradient(
            0f to tint.copy(alpha = edge),
            0.22f to tint.copy(alpha = centre),
            0.83f to tint.copy(alpha = centre),
            1f to tint.copy(alpha = edge)
        )
    }
    val position by animateFloatAsState(
        targetValue = currentTab.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 620f),
        label = "selected-dock-position"
    )
    val tail by animateFloatAsState(
        targetValue = currentTab.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 355f),
        label = "selected-dock-tail"
    )
    Box(
        modifier = modifier
            .widthIn(max = 490.dp)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = DockInset)
            .shadow(8.dp, CircleShape, clip = false, spotColor = Color(0x600D253D))
            .clip(CircleShape)
            .border(1.dp, rim, CircleShape)
    ) {
        if (backdrop != null) {
            Box(Modifier.matchParentSize().background(tint).dockGlass(backdrop, DockInset))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(veil)
                .padding(5.dp)
                .drawWithCache {
                    val slot = size.width / MainTab.entries.size
                    val selected = Brush.verticalGradient(
                        if (dark) listOf(Color(0xB5365C81), Color(0xB11C4069))
                        else listOf(Color(0xD5F1F9FF), Color(0xADB1D9FF))
                    )
                    val stroke = Stroke(0.9.dp.toPx())
                    val sheen = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.56f else 0.98f),
                            Color.White.copy(alpha = 0.07f),
                            if (dark) Color(0x446D98D4) else Color(0x3721568D)
                        )
                    )
                    onDrawBehind {
                        // Let the two ends settle at different rates, without
                        // spanning several tabs on a quick HOME -> PROFILE tap.
                        val track = dockTrack(position, tail, MainTab.entries.size, layoutDirection == LayoutDirection.Rtl)
                        val inset = (track.width - 1f) * size.height * 0.14f
                        val origin = Offset(track.start * slot, inset)
                        val pill = Size(track.width * slot, size.height - 2f * inset)
                        val radius = CornerRadius(minOf(pill.height, pill.width) / 2f)
                        drawRoundRect(selected, origin, pill, radius)
                        drawRoundRect(sheen, origin, pill, radius, style = stroke)
                    }
                }
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockAction(Modifier.weight(1f), "首页", Icons.Outlined.Home, Icons.Filled.Home,
                currentTab == MainTab.HOME, accent) { onTabSelected(MainTab.HOME) }
            DockAction(Modifier.weight(1f), "会话", Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble,
                currentTab == MainTab.CHAT, accent, unreadMessageCount) { onTabSelected(MainTab.CHAT) }
            DockAction(Modifier.weight(1f), "发布", Icons.Filled.Add, Icons.Filled.Add,
                false, accent, compose = true, onClick = onCreateClick)
            DockAction(Modifier.weight(1f), "通知", Icons.Outlined.Notifications, Icons.Filled.Notifications,
                currentTab == MainTab.NOTIFICATION, accent, unreadNotificationCount) { onTabSelected(MainTab.NOTIFICATION) }
            DockAction(Modifier.weight(1f), "我的", Icons.Outlined.Person, Icons.Filled.Person,
                currentTab == MainTab.PROFILE, accent) { onTabSelected(MainTab.PROFILE) }
        }
    }
}

@Composable
private fun DockAction(
    modifier: Modifier,
    label: String,
    outline: ImageVector,
    filled: ImageVector,
    selected: Boolean,
    accent: Color,
    count: Int = 0,
    compose: Boolean = false,
    onClick: () -> Unit
) {
    val feedback = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.88f
            selected -> 1.06f
            else -> 1f
        },
        animationSpec = DeepMotion.press(pressed),
        label = "dock-icon-scale"
    )
    val color by animateColorAsState(
        if (selected) accent else MaterialTheme.colorScheme.onSurface,
        tween(150), label = "dock-tint"
    )
    val composeFace = if (compose) {
        val primary = MaterialTheme.colorScheme.primary
        val light = MaterialTheme.colorScheme.onPrimary
        val face = remember(primary, light) {
            Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(primary, light, 0.22f), primary))
        }
        Modifier.background(face, CircleShape)
            .border(0.8.dp, light.copy(alpha = 0.38f), CircleShape).padding(2.dp)
    } else Modifier
    val click = {
        ThemeManager.hapticIfEnabled(feedback)
        onClick()
    }
    val action = if (compose) {
        Modifier.clickable(source, indication = null, role = Role.Button, onClick = click)
    } else {
        Modifier.selectable(selected, source, indication = null, role = Role.Tab, onClick = click)
    }
    Column(
        modifier = modifier.heightIn(min = 54.dp).then(action).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        BadgedBox(badge = {
            if (count > 0) Badge(containerColor = AccentError, contentColor = Color.White) {
                Text(if (count > 99) "99+" else count.toString(), fontSize = 9.sp, maxLines = 1)
            }
        }) {
            Icon(
                imageVector = if (selected) filled else outline,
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
            text = label, color = color, maxLines = 1, fontSize = 11.sp, lineHeight = 14.sp,
            fontWeight = if (selected || compose) FontWeight.Bold else FontWeight.Medium
        )
    }
}
