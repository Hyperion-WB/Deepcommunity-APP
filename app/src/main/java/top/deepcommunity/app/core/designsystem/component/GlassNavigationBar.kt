package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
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
import top.deepcommunity.app.core.designsystem.theme.AccentError
import androidx.compose.animation.core.tween

enum class MainTab { HOME, CHAT, CREATE, NOTIFICATION, PROFILE }

private val DockInset = 10.dp

/**
 * A stationary, labelled dock. The selection moves, not the hit targets.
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
    val highlighted = scrub.preview ?: currentTab.ordinal
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .widthIn(max = 490.dp)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = DockInset)
    ) {
        GlassChassis(Modifier.matchParentSize(), GlassPlane.Dock, backdrop, DockInset, scrub.held)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(1f)
                .padding(5.dp)
                .glassSelection(
                    selected = currentTab.ordinal,
                    count = MainTab.entries.size,
                    scrub = scrub,
                    onSelect = { onTabSelected(MainTab.entries[it]) },
                    excluded = MainTab.CREATE.ordinal,
                    visibility = visibility
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockAction(Modifier.weight(1f), "首页", Icons.Outlined.Home, Icons.Filled.Home,
                currentTab == MainTab.HOME, accent,
                highlighted = highlighted == MainTab.HOME.ordinal, lifting = scrub.held) { onTabSelected(MainTab.HOME) }
            DockAction(Modifier.weight(1f), "会话", Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble,
                currentTab == MainTab.CHAT, accent, unreadMessageCount,
                highlighted = highlighted == MainTab.CHAT.ordinal, lifting = scrub.held) { onTabSelected(MainTab.CHAT) }
            DockAction(Modifier.weight(1f), "发布", Icons.Filled.Add, Icons.Filled.Add,
                false, accent, compose = true, onClick = onCreateClick)
            DockAction(Modifier.weight(1f), "通知", Icons.Outlined.Notifications, Icons.Filled.Notifications,
                currentTab == MainTab.NOTIFICATION, accent, unreadNotificationCount,
                highlighted = highlighted == MainTab.NOTIFICATION.ordinal, lifting = scrub.held) { onTabSelected(MainTab.NOTIFICATION) }
            DockAction(Modifier.weight(1f), "我的", Icons.Outlined.Person, Icons.Filled.Person,
                currentTab == MainTab.PROFILE, accent,
                highlighted = highlighted == MainTab.PROFILE.ordinal, lifting = scrub.held) { onTabSelected(MainTab.PROFILE) }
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
        animationSpec = tween(if (pressed || (lifting && highlighted)) 85 else 145),
        label = "dock-icon-scale"
    )
    val raised = (highlighted && lifting) || (compose && pressed)
    val height by animateFloatAsState(if (raised) 1f else 0f,
        tween(if (raised) 90 else 170), label = "dock-label-lift")
    // Keep the label's metrics stable. Animate only the isolated icon layer.
    val color = if (highlighted) accent else MaterialTheme.colorScheme.onSurface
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
        BadgedBox(badge = {
            if (count > 0) Badge(containerColor = AccentError, contentColor = Color.White) {
                Text(if (count > 99) "99+" else count.toString(), fontSize = 9.sp, maxLines = 1)
            }
        }) {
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
            text = label, color = color, maxLines = 1, fontSize = 11.sp, lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
