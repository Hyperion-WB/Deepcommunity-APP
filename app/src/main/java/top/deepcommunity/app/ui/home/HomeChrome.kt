package top.deepcommunity.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassChassis
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.glassFaceLighting
import top.deepcommunity.app.core.designsystem.component.glassNeutralBody
import top.deepcommunity.app.core.designsystem.component.surfacePress
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

/** Don't let the four controls squeeze the wordmark on a narrow phone. */
internal fun stackHomeActions(widthDp: Float, fontScale: Float): Boolean = widthDp < 377f || fontScale > 1.25f

@Composable
internal fun HomeChrome(
    searching: Boolean,
    openSettings: () -> Unit,
    reload: () -> Unit,
    scan: () -> Unit,
    discover: () -> Unit,
    search: () -> Unit,
    leaderboards: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (stackHomeActions(maxWidth.value, LocalDensity.current.fontScale)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                HomeWordmark(openSettings, reload, abbreviated = true)
                HomeActions(searching, scan, discover, search, leaderboards, spread = true)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                HomeWordmark(openSettings, reload, Modifier.weight(1f))
                HomeActions(searching, scan, discover, search, leaderboards, spread = false)
            }
        }
    }
}

@Composable
private fun HomeWordmark(settings: () -> Unit, reload: () -> Unit,
                         modifier: Modifier = Modifier, abbreviated: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val touch = remember { MutableInteractionSource() }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        GlassIconButton(settings) { Icon(Icons.Default.Menu, "打开设置", Modifier.size(22.dp)) }
        Column(Modifier.weight(1f, fill = false)
            .clip(DeepCorners.Detail)
            .clickable(touch, indication = null, role = Role.Button, onClickLabel = "回到首页顶部并刷新") {
                haptic.givePulse(Pulse.Click)
                reload()
            }.surfacePress(touch).padding(horizontal = 3.dp, vertical = 4.dp)) {
            Text("深度社区", style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
            if (!abbreviated) Text("DEEP COMMUNITY", fontSize = 9.sp, maxLines = 1,
                letterSpacing = .8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HomeActions(
    searching: Boolean, scan: () -> Unit, discover: () -> Unit, search: () -> Unit, leaderboards: () -> Unit,
    spread: Boolean
) {
    Box(if (spread) Modifier.fillMaxWidth() else Modifier) {
        GlassChassis(Modifier.matchParentSize(), GlassPlane.Segments)
        Row(Modifier.padding(horizontal = 3.dp, vertical = 2.dp)) {
            val slot = if (spread) Modifier.weight(1f) else Modifier.width(49.dp)
            HomeAction(slot, Icons.Outlined.QrCodeScanner, "扫码", "扫码登录网站", scan)
            HomeAction(slot, Icons.Outlined.Explore, "发现", "发现与百宝箱", discover)
            HomeAction(slot, if (searching) Icons.Default.Close else Icons.Outlined.Search,
                "搜索", if (searching) "关闭搜索" else "搜索帖子和用户", search, active = searching)
            HomeAction(slot, Icons.Outlined.Leaderboard, "榜单", "全站榜单", leaderboards)
        }
    }
}

@Composable
private fun HomeAction(modifier: Modifier, icon: ImageVector, title: String, label: String,
                       run: () -> Unit, active: Boolean = false) {
    val motion = remember { MutableInteractionSource() }
    val down by motion.collectIsPressedAsState()
    val focused by motion.collectIsFocusedAsState()
    val pressure = animateFloatAsState(if (down) 1f else 0f, DeepMotion.press(down), label = label)
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val dark = DeepTheme.extended.dark
    Column(modifier.heightIn(min = 52.dp)
        .semantics { contentDescription = label; if (active) stateDescription = "已展开" }
        .clickable(motion, indication = null, role = Role.Button, onClickLabel = label) {
            haptic.givePulse(Pulse.Click)
            run()
        }.padding(top = 3.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(31.dp).graphicsLayer {
            val p = pressure.value
            scaleX = 1f + p * .109f
            scaleY = 1f + p * .109f
            translationY = -2.dp.toPx() * p
        }.clip(DeepCorners.Pill)
            .background(if (active) colors.primary.copy(alpha = .15f) else glassNeutralBody(GlassPlane.Tool, dark))
            .glassFaceLighting(GlassPlane.Tool, dark, tension = { pressure.value })
            .then(if (focused) Modifier.border(1.dp, colors.primary, DeepCorners.Pill) else Modifier),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(19.dp), tint = if (active) colors.primary else colors.onSurface)
        }
        Text(title, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelSmall,
            color = if (active) colors.primary else colors.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
