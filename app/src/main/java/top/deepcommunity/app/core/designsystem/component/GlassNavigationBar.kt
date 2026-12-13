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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val accent = if (dark) Color(0xFFACD6FF) else Color(0xFF004FAD)
    val tint = if (dark) Color(0xFF101D2E) else Color(0xFFF8FBFF)
    val rim = remember(dark) {
        Brush.verticalGradient(listOf(
            Color.White.copy(alpha = if (dark) 0.45f else 0.98f),
            Color.White.copy(alpha = if (dark) 0.09f else 0.55f),
            if (dark) Color(0x364D78AC) else Color(0x4D9BAFC8)
        ))
    }
    val position by animateFloatAsState(
        targetValue = currentTab.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 540f),
        label = "selected-dock-position"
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
        Box(
            Modifier.matchParentSize()
                .background(tint)
                .dockGlass(backdrop, DockInset)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(tint.copy(alpha = if (backdrop == null) 1f else if (dark) 0.68f else 0.61f))
                .padding(5.dp)
                .drawBehind {
                    val slot = size.width / 5
                    val x = if (layoutDirection == LayoutDirection.Rtl) 4f - position else position
                    val radius = CornerRadius(size.height / 2f)
                    drawRoundRect(
                        color = accent.copy(alpha = if (dark) 0.18f else 0.11f),
                        topLeft = Offset(x.coerceIn(0f, 4f) * slot, 0f),
                        size = Size(slot, size.height),
                        cornerRadius = radius
                    )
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
            pressed -> 0.91f
            selected -> 1.06f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 720f),
        label = "dock-icon-scale"
    )
    val color by animateColorAsState(
        if (selected) accent else MaterialTheme.colorScheme.onSurface,
        tween(150), label = "dock-tint"
    )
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
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .then(if (compose) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(2.dp) else Modifier)
            )
        }
        Text(
            text = label, color = color, maxLines = 1, fontSize = 11.sp, lineHeight = 14.sp,
            fontWeight = if (selected || compose) FontWeight.Bold else FontWeight.Medium
        )
    }
}
