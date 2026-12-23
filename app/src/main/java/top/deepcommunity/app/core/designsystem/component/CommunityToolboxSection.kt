package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.ui.navigation.Screen

private data class ToolboxShortcut(val icon: ImageVector, val name: String, val action: () -> Unit)

@Composable
internal fun CommunityToolboxSection(
    onNavigateRoute: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onRestoreExternalLinkAlerts: () -> Unit,
    onCheckUpdates: () -> Unit,
    drawListRow: @Composable (ImageVector, String, () -> Unit) -> Unit,
) {
    val dayTools = listOf(
        ToolboxShortcut(Icons.Outlined.Explore, "社区发现", onOpenDiscover),
        ToolboxShortcut(Icons.Outlined.AutoStories, "社区书架") { onNavigateRoute(Screen.Bookshelf.route) },
        ToolboxShortcut(Icons.Outlined.Eco, "社区菜园") { onNavigateRoute(Screen.NativeFarm.route) },
        ToolboxShortcut(Icons.Outlined.FactCheck, "习惯打卡") { onNavigateRoute(Screen.HabitCheckin.route) },
        ToolboxShortcut(Icons.Outlined.Storefront, "边境当铺") { onNavigateRoute(Screen.BorderPawn.route) },
        ToolboxShortcut(Icons.Outlined.SportsEsports, "摸鱼大作战") { onNavigateRoute(Screen.GengBrawl.createRoute()) },
        ToolboxShortcut(Icons.Outlined.SportsEsports, "棋类对战") { onNavigateRoute(Screen.NativeChess.createRoute()) },
    )
    val safety = listOf(
        ToolboxShortcut(Icons.Outlined.NotificationsNone, "通知偏好") { onNavigateRoute(Screen.NoticePreferences.route) },
        ToolboxShortcut(Icons.Outlined.Flag, "我的举报") { onNavigateRoute(Screen.OwnReports.route) },
        ToolboxShortcut(Icons.Outlined.Link, "恢复站外链接提醒", onRestoreExternalLinkAlerts),
    )
    val help = listOf(
        ToolboxShortcut(Icons.Outlined.HelpOutline, "帮助中心") { onNavigateRoute(Screen.HelpCenter.route) },
        ToolboxShortcut(Icons.Outlined.Feedback, "反馈与建议") { onNavigateRoute(Screen.Feedback.route) },
        ToolboxShortcut(Icons.Outlined.Gavel, "社区规范与免责声明") { onNavigateRoute(Screen.Rules.route) },
    )
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("社区百宝箱", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface)
        ToolboxCategory("常用工具") {
            BoxWithConstraints {
                val columns = if (maxWidth >= 298.dp && LocalDensity.current.fontScale <= 1.3f) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    dayTools.chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            row.forEach { item -> ToolboxShortcutCard(item, Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        ToolboxCategory("通知与安全") {
            ToolboxLinkGroup(safety, drawListRow)
        }
        ToolboxCategory("帮助与反馈") {
            ToolboxLinkGroup(help, drawListRow)
        }
        ToolboxLinkGroup(listOf(ToolboxShortcut(Icons.Outlined.Info, "检查更新", onCheckUpdates)), drawListRow)
    }
}

@Composable
private fun ToolboxCategory(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, Modifier.padding(start = 2.dp).semantics { heading() },
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun ToolboxLinkGroup(
    items: List<ToolboxShortcut>,
    drawListRow: @Composable (ImageVector, String, () -> Unit) -> Unit,
) {
    GlassSettingsSurface {
        Column(Modifier.fillMaxWidth()) {
            for ((index, item) in items.withIndex()) {
                if (index > 0) HorizontalDivider(thickness = .5.dp, color = DeepTheme.extended.border,
                    modifier = Modifier.padding(horizontal = 12.dp))
                drawListRow(item.icon, item.name, item.action)
            }
        }
    }
}

@Composable
private fun ToolboxShortcutCard(item: ToolboxShortcut, modifier: Modifier) {
    GlassSettingsSurface(modifier) {
        GlassSettingsRow(item.name, item.icon, onClick = item.action, showChevron = false)
    }
}

