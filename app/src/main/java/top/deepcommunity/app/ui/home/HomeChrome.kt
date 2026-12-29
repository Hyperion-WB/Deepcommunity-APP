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
import top.deepcommunity.app.core.designsystem.component.SettingsMenuGlyph
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.MicroIcon
import top.deepcommunity.app.core.designsystem.component.rememberMicroIconPress
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.GlassChassis
import top.deepcommunity.app.core.designsystem.component.GlassContextAction
import top.deepcommunity.app.core.designsystem.component.GlassContextMenu
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.SearchMorphGlyph
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.glassFaceLighting
import top.deepcommunity.app.core.designsystem.component.glassNeutralBody
import top.deepcommunity.app.core.designsystem.component.surfacePress
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

private const val HOME_TITLE = "深度社区"
private const val SLOT_DP = 48f
private const val GAP_DP = 4f

internal enum class HomeShortcut { Scan, Discover, Search, Leaderboards }

internal data class HomeShortcutLayout(
    val visible: List<HomeShortcut>,
    val overflow: List<HomeShortcut>,
    val sidePaddingDp: Float
)

/** Allocate in actual dp after measuring the wordmark with the user's font.
 * Use one overflow target on narrow windows; don't shrink any touch target
 * or move the shortcuts to a second row. */
internal fun homeShortcutLayout(widthDp: Float, titleDp: Float): HomeShortcutLayout {
    val padding = if (widthDp < 352f) 8f else 12f
    val room = widthDp - 2f * padding - SLOT_DP - 2f * GAP_DP - titleDp
    val slots = (room / SLOT_DP).toInt().coerceIn(1, HomeShortcut.entries.size)
    val all = HomeShortcut.entries.toList()
    val keep = if (slots == all.size) all else
        listOf(HomeShortcut.Scan, HomeShortcut.Search, HomeShortcut.Discover).take(slots - 1)
    return HomeShortcutLayout(visible = all.filter { it in keep }, overflow = all - keep.toSet(), sidePaddingDp = padding)
}

@Composable
internal fun HomeChrome(
    searching: Boolean,
    openSettings: () -> Unit,
    settingsOpen: Boolean,
    reload: () -> Unit,
    scan: () -> Unit,
    discover: () -> Unit,
    search: () -> Unit,
    leaderboards: () -> Unit
) {
    val style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val titleDp = with(density) { measurer.measure(HOME_TITLE, style = style, maxLines = 1, softWrap = false).size.width.toDp().value } + 6f
    val touch = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val placement = homeShortcutLayout(maxWidth.value, titleDp)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = placement.sidePaddingDp.dp,
                vertical = if (top.deepcommunity.app.ui.navigation.LocalTabletWindow.current.compactLandscape) 1.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(GAP_DP.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(openSettings, liveGlass = true) { SettingsMenuGlyph(settingsOpen, LocalContentColor.current, "打开设置", Modifier.size(21.dp)) }
            Box(Modifier.weight(1f).heightIn(min = SLOT_DP.dp)
                .clip(DeepCorners.Control)
                .clickable(touch, indication = null, role = Role.Button, onClickLabel = "回到首页顶部并刷新") {
                    haptic.givePulse(Pulse.Click)
                    reload()
                }.surfacePress(touch).padding(horizontal = 3.dp),
                contentAlignment = Alignment.CenterStart) {
                Text(HOME_TITLE, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            HomeActions(placement, searching, scan, discover, search, leaderboards)
        }
    }
}

@Composable
private fun HomeActions(
    placement: HomeShortcutLayout,
    searching: Boolean,
    scan: () -> Unit,
    discover: () -> Unit,
    search: () -> Unit,
    leaderboards: () -> Unit
) {
    var showMore by remember(placement.overflow) { mutableStateOf(false) }
    fun icon(action: HomeShortcut): ImageVector = when (action) {
        HomeShortcut.Scan -> Icons.Outlined.QrCodeScanner
        HomeShortcut.Discover -> Icons.Outlined.Explore
        HomeShortcut.Search -> if (searching) Icons.Default.Close else Icons.Outlined.Search
        HomeShortcut.Leaderboards -> Icons.Outlined.Leaderboard
    }
    fun label(action: HomeShortcut): String = when (action) {
        HomeShortcut.Scan -> "扫码登录网站"
        HomeShortcut.Discover -> "发现与百宝箱"
        HomeShortcut.Search -> if (searching) "关闭搜索" else "搜索帖子和用户"
        HomeShortcut.Leaderboards -> "全站榜单"
    }
    fun run(action: HomeShortcut) = when (action) {
        HomeShortcut.Scan -> scan()
        HomeShortcut.Discover -> discover()
        HomeShortcut.Search -> search()
        HomeShortcut.Leaderboards -> leaderboards()
    }
    Box {
        GlassChassis(Modifier.matchParentSize(), GlassPlane.Segments)
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (action in placement.visible) {
                HomeAction(icon(action), label(action), run = { run(action) },
                    active = action == HomeShortcut.Search && searching, morphSearch = action == HomeShortcut.Search)
            }
            if (placement.overflow.isNotEmpty()) {
                Box {
                    HomeAction(Icons.Outlined.MoreHoriz, "更多首页快捷操作", run = { showMore = true }, active = showMore)
                    GlassContextMenu(showMore, { showMore = false }, "首页快捷操作") {
                        for (action in placement.overflow) {
                            GlassContextAction(label(action), icon = {
                                Icon(icon(action), null, Modifier.size(19.dp))
                            }, onClick = {
                                showMore = false
                                run(action)
                            })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeAction(icon: ImageVector, label: String, run: () -> Unit, active: Boolean = false, morphSearch: Boolean = false) {
    val motion = remember { MutableInteractionSource() }
    val glyphPress = rememberMicroIconPress(motion)
    val down by motion.collectIsPressedAsState()
    val focused by motion.collectIsFocusedAsState()
    val pressure = animateFloatAsState(if (down) 1f else 0f, DeepMotion.press(down), label = label)
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val dark = DeepTheme.extended.dark
    Box(Modifier.size(SLOT_DP.dp)
        .semantics { contentDescription = label; if (active) stateDescription = "已展开" }
        .clickable(motion, indication = null, role = Role.Button, onClickLabel = label) {
            haptic.givePulse(Pulse.Click)
            run()
        },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(35.dp).clip(DeepCorners.Pill)
            .background(if (active) colors.primary.copy(alpha = .15f) else glassNeutralBody(GlassPlane.Tool, dark))
            .glassFaceLighting(GlassPlane.Tool, dark, tension = { pressure.value })
            .then(if (focused) Modifier.border(1.dp, colors.primary, DeepCorners.Pill) else Modifier),
            contentAlignment = Alignment.Center) {
            val ink = if (active) colors.primary else colors.onSurface
            if (morphSearch) SearchMorphGlyph(active, ink, glyphPress, Modifier.size(21.dp))
            else MicroIcon(icon, null, Modifier.size(21.dp), ink, glyphPress)
        }
    }
}
