package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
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
        ToolboxShortcut(Icons.Outlined.MailOutline, "D小妹旅行邮局") { onNavigateRoute(Screen.TravelOffice.route) },
        ToolboxShortcut(Icons.Outlined.NotificationsNone, "全站祝福墙") { onNavigateRoute(Screen.BlessingHistory.createRoute()) },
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
                    dayTools.take(6).chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            row.forEach { item -> ToolboxShortcutCard(item, Modifier.weight(1f)) }
                        }
                    }
                    // Keep the established toolbox order (below garden/habits), but
                    // give the games their own launch art instead of identical utility icons.
                    dayTools.drop(6).chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            row.forEach { item -> ToolboxGameCard(item, Modifier.weight(1f)) }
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


private enum class ToolboxGameKind(val label: String) {
    PAWN("经营鉴宝"), BRAWL("收集养成"), CHESS("象棋 · 五子棋")
}

@Composable
private fun ToolboxGameCard(item: ToolboxShortcut, modifier: Modifier) {
    val kind = when (item.name) {
        "边境当铺" -> ToolboxGameKind.PAWN
        "摸鱼大作战" -> ToolboxGameKind.BRAWL
        else -> ToolboxGameKind.CHESS
    }
    GlassSettingsSurface(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp)
                .clickable(role = Role.Button, onClick = item.action).padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolboxGameGlyph(kind, Modifier.size(42.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.name, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(kind.label, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Original, small native canvas emblems. One static layer per launcher, no downloaded assets. */
@Composable
private fun ToolboxGameGlyph(kind: ToolboxGameKind, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 42f
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        fun extent(w: Float, h: Float) = Size(w * u, h * u)
        fun tile(c: Color, x: Float, y: Float, w: Float, h: Float, radius: Float = 2f) =
            drawRoundRect(c, at(x, y), extent(w, h), CornerRadius(radius * u))
        fun line(c: Color, x: Float, y: Float, endX: Float, endY: Float, width: Float = 1.2f) =
            drawLine(c, at(x, y), at(endX, endY), strokeWidth = width * u, cap = StrokeCap.Round)
        when (kind) {
            ToolboxGameKind.PAWN -> {
                tile(Color(0xFF594038), 0f, 0f, 42f, 42f, 9f)
                tile(Color(0xFFC7A072), 9f, 15f, 24f, 19f)
                tile(Color(0xFFE5BC85), 6f, 10f, 30f, 6f)
                for (i in 0..4) tile(if (i % 2 == 0) Color(0xFF9B5540) else Color(0xFFF2D4A1), 6f + i * 6f, 12f, 6f, 7f, 1f)
                tile(Color(0xFF513923), 12f, 23f, 8f, 11f, 1f)
                tile(Color(0xFFFFDA96), 23f, 22f, 7f, 6f, 1f)
                line(Color(0xFF513923), 26.5f, 22f, 26.5f, 28f)
            }
            ToolboxGameKind.BRAWL -> {
                tile(Color(0xFF25374D), 0f, 0f, 42f, 42f, 9f)
                val steel = Color(0xFFE7F0F8); val gold = Color(0xFFE6BB62)
                line(steel, 10f, 10f, 29f, 29f, 4.5f)
                line(steel, 32f, 10f, 13f, 29f, 4.5f)
                line(gold, 24f, 31f, 31f, 24f, 2.5f)
                line(gold, 11f, 24f, 18f, 31f, 2.5f)
                line(Color(0xFF9E7149), 29f, 29f, 33f, 33f, 3f)
                line(Color(0xFF9E7149), 13f, 29f, 9f, 33f, 3f)
                drawCircle(gold, radius = 2f * u, center = at(21f, 7f))
            }
            ToolboxGameKind.CHESS -> {
                tile(Color(0xFF4C3E32), 0f, 0f, 42f, 42f, 9f)
                tile(Color(0xFFE0B97D), 6f, 6f, 30f, 30f, 4f)
                for (i in 0..4) {
                    val x = 9f + i * 6f
                    line(Color(0xFF805F39), x, 9f, x, 33f, .75f)
                    line(Color(0xFF805F39), 9f, x, 33f, x, .75f)
                }
                drawCircle(Color(0xFF262932), radius = 4f * u, center = at(15f, 15f))
                drawCircle(Color(0xFFF9F3DF), radius = 4f * u, center = at(27f, 21f))
                drawCircle(Color(0xFF262932), radius = 4f * u, center = at(21f, 27f))
            }
        }
    }
}
