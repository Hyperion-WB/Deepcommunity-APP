package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import java.util.Locale
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.ui.admin.MobileAdminScope
import top.deepcommunity.app.ui.navigation.Screen

// Anchor indices mirror SettingsList's existing five stable sections.
internal enum class SettingsAnchor(val itemIndex: Int) { Appearance(0), Cache(2), Toolbox(3), About(4) }
internal sealed interface SettingsEntryTarget {
    data class Anchor(val anchor: SettingsAnchor) : SettingsEntryTarget
    data class Route(val route: String) : SettingsEntryTarget
    data object Colors : SettingsEntryTarget
    data object Discover : SettingsEntryTarget
    data object Update : SettingsEntryTarget
}
internal data class SettingsEntry(
    val title: String,
    val category: String,
    val target: SettingsEntryTarget,
    val aliases: List<String>,
    val level: Int = 0,
)

private fun route(route: String) = SettingsEntryTarget.Route(route)
private fun anchor(anchor: SettingsAnchor) = SettingsEntryTarget.Anchor(anchor)
private fun entry(title: String, category: String, target: SettingsEntryTarget, vararg aliases: String, level: Int = 0) =
    SettingsEntry(title, category, target, aliases.toList(), level)

/** Local, searchable aliases for actual Android entry points only. No Web pages or network lookup. */
internal val nativeSettingsEntries = listOf(
    entry("外观与主题", "外观", anchor(SettingsAnchor.Appearance), "浅色", "深色", "黑色", "跟随系统", "亮色", "夜间", "暗色"),
    entry("主题与强调色", "外观", SettingsEntryTarget.Colors, "配色", "主题色", "液态玻璃", "主题套装", "节日主题"),
    entry("交互与体验", "设置", route(Screen.InteractionSettings.route), "触感反馈", "振动", "震动", "灵动图标", "动画", "动效", "预测性返回", "稳定性诊断"),
    entry("桌面图标", "外观", route(Screen.DesktopIcons.route), "图标样式", "app图标", "应用图标", "通知图标"),
    entry("清理图片与离线缓存", "存储", anchor(SettingsAnchor.Cache), "空间", "存储", "清理缓存", "离线", "图片缓存"),
    entry("通知偏好", "通知与安全", route(Screen.NoticePreferences.route), "通知", "推送", "提醒", "免打扰"),
    entry("账户安全", "通知与安全", route(Screen.AccountSecurity.route), "密码", "安全", "账号", "修改密码", "注销账号"),
    entry("扫码登录网站", "通知与安全", route(Screen.WebsiteQrLogin.route), "二维码", "网页登录", "扫码登录"),
    entry("我的举报", "通知与安全", route(Screen.OwnReports.route), "举报", "举报记录"),
    entry("恢复站外链接提醒", "通知与安全 · 百宝箱", anchor(SettingsAnchor.Toolbox), "外链", "站外链接", "信任链接"),
    entry("社区发现", "社区", SettingsEntryTarget.Discover, "发现", "搜索帖子", "最近回复"),
    entry("发布动态", "社区", route(Screen.CreatePost.createRoute()), "发帖", "写帖子", "发布帖子", "草稿"),
    entry("创作作品", "社区", route(Screen.CreateWork.createRoute(null)), "写小说", "写作", "发布作品"),
    entry("社区书架", "社区", route(Screen.Bookshelf.route), "阅读", "小说", "书籍", "书架"),
    entry("社区菜园", "社区 · 福签、农场与仓库", route(Screen.NativeFarm.route), "菜园", "农场", "种菜", "福签", "刮刮乐", "仓库", "偷菜", "农场经营", "农场币"),
    entry("习惯打卡", "社区", route(Screen.HabitCheckin.route), "习惯", "日常打卡", "自律排行"),
    entry("D小妹旅行邮局", "社区", route(Screen.TravelOffice.route), "旅行", "邮局", "明信片", "纪念品", "寄信", "D小妹"),
    entry("全站祝福墙", "社区", route(Screen.BlessingHistory.createRoute()), "全站横幅", "祝福", "弹幕", "留言墙", "活动记录"),
    entry("边境当铺", "游戏", route(Screen.BorderPawn.route), "当铺", "经营鉴宝"),
    entry("摸鱼大作战", "游戏", route(Screen.GengBrawl.createRoute()), "放置游戏", "卡牌", "摸鱼"),
    entry("棋类对战", "游戏", route(Screen.NativeChess.createRoute()), "五子棋", "象棋", "下棋"),
    entry("消息通知", "社区", route(Screen.Inbox.route), "未读通知", "互动通知", "消息中心"),
    entry("友情链接", "帮助与反馈", route(Screen.FriendLinks.route), "友链"),
    entry("帮助中心", "帮助与反馈", route(Screen.HelpCenter.route), "问题帮助", "使用说明"),
    entry("反馈与建议", "帮助与反馈", route(Screen.Feedback.route), "意见反馈", "问题反馈", "bug", "建议"),
    entry("社区规范与免责声明", "帮助与反馈", route(Screen.Rules.route), "社区规则", "社区规范", "免责声明"),
    entry("检查更新", "关于", SettingsEntryTarget.Update, "版本更新", "升级", "新版本"),
    entry("关于深度社区", "关于", anchor(SettingsAnchor.About), "版本号", "app版本"),
    entry("管理工作台", "管理", route(Screen.AdminWorkspace.route), "管理员后台", "管理后台", level = 1),
    entry("举报处理", "管理", route(Screen.AdminReports.route), "举报审核", "管理举报", level = 1),
    entry("内容审核", "管理", route(Screen.AdminModeration.route), "审核", "违规内容", level = 1),
    entry("成员管理", "超级管理员", route(Screen.SuperAdminMembers.route), "用户管理", "超管", level = 2),
    entry("全站祝福墙管理", "超级管理员", route(Screen.BlessingAdmin.route), "横幅管理", "设置全站横幅", "祝福墙管理", "祝福审核", level = 2),
)

private fun norm(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFKC)
    .lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

internal fun searchNativeSettings(query: String, scope: MobileAdminScope?): List<SettingsEntry> {
    val normalized = norm(query)
    if (normalized.isEmpty()) return emptyList()
    val terms = query.trim().split(Regex("\\s+")).map(::norm).filter { it.isNotEmpty() }
    val level = when (scope) { MobileAdminScope.Super -> 2; MobileAdminScope.Admin -> 1; null -> 0 }
    return nativeSettingsEntries.filter { it.level <= level }
        .mapNotNull { entry ->
            val title = norm(entry.title)
            val aliases = entry.aliases.map(::norm)
            val fields = listOf(title) + aliases + norm(entry.category)
            val rank = when {
                title == normalized -> 0
                normalized in aliases -> 1
                title.startsWith(normalized) -> 2
                aliases.any { it.startsWith(normalized) } -> 3
                fields.any { normalized in it } -> 4
                terms.all { term -> fields.any { term in it } } -> 5
                else -> return@mapNotNull null
            }
            entry to rank
        }.sortedBy { it.second }.map { it.first }
}

@Composable
internal fun SettingsEntrySearchResults(
    query: String,
    scope: MobileAdminScope?,
    modifier: Modifier = Modifier,
    onSelect: (SettingsEntryTarget) -> Unit,
) {
    val entries = remember(query, scope) { searchNativeSettings(query, scope) }
    FeatheredLazyColumn(modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)) {
        item("search-heading") {
            Text(if (entries.isEmpty()) "没有匹配的原生功能，试试其他关键词" else "找到 ${entries.size} 项功能",
                Modifier.semantics { heading() }.padding(horizontal = 2.dp),
                style = MaterialTheme.typography.labelLarge, color = DeepTheme.extended.textSecondary)
        }
        entries.forEach { entry ->
            item(entry.title) {
                GlassSettingsSurface {
                    GlassSettingsRow(title = entry.title, icon = Icons.Outlined.Search,
                        explanation = entry.category, onClick = { onSelect(entry.target) })
                }
            }
        }
    }
}
