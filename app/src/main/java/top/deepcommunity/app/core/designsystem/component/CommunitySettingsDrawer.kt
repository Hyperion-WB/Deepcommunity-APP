package top.deepcommunity.app.core.designsystem.component

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.deepcommunity.app.core.common.AppAccent
import top.deepcommunity.app.core.common.AppThemeMode
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.ui.navigation.Screen

@Composable
fun CommunitySettingsDrawer(
    onCloseDrawer: () -> Unit,
    onOpenDiscover: () -> Unit = {},
    onNavigateRoute: (String) -> Unit = {},
    onOpenWebPage: (url: String, title: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentThemeMode by ThemeManager.themeMode.collectAsState()
    val isHapticEnabled by ThemeManager.hapticEnabled.collectAsState()
    var cacheSizeText by remember { mutableStateOf(getCacheSize(context)) }
    var cacheClearedToast by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(310.dp)
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // 顶部品牌区
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "深",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "深度极客社区",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "deepcommunity.top",
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary
                )
            }
        }

        HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.6.dp)

        Spacer(modifier = Modifier.height(20.dp))

        // 外观与主题设置
        Text(
            text = "外观与主题",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = DeepTheme.extended.textSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        val modes = AppThemeMode.entries
        GlassTabs(
            tabs = listOf("系统", "浅色", "深色"),
            icons = listOf(Icons.Outlined.BrightnessAuto, Icons.Outlined.LightMode, Icons.Outlined.DarkMode),
            selectedIndex = modes.indexOf(currentThemeMode),
            onSelect = { if (modes[it] != currentThemeMode) ThemeManager.setThemeMode(context, modes[it]) }
        )
        val appearance = when (currentThemeMode) {
            AppThemeMode.FOLLOW_SYSTEM -> if (isSystemInDarkTheme()) "跟随系统 · 当前深色" else "跟随系统 · 当前浅色"
            AppThemeMode.LIGHT, AppThemeMode.DARK -> "固定使用" + currentThemeMode.title
        }
        Text(appearance, modifier = Modifier.padding(top = 6.dp), color = DeepTheme.extended.textSecondary,
            style = MaterialTheme.typography.bodySmall)

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "主题色",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = DeepTheme.extended.textSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        AccentPicker { ThemeManager.setAccent(context, it) }

        Spacer(modifier = Modifier.height(24.dp))

        // 触感反馈设置
        Text(
            text = "触感与交互",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = DeepTheme.extended.textSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DeepTheme.extended.surfaceElevated)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Vibration,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "触感反馈",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            GlassSwitch(
                checked = isHapticEnabled,
                onCheckedChange = { ThemeManager.setHapticEnabled(context, it) },
                modifier = Modifier.semantics { contentDescription = "触感反馈" }
            )
        }

        Text(if (isHapticEnabled) "已启用，遵循系统的触感设置" else "应用内触感反馈已关闭", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(16.dp))

        // 缓存管理
        Text(
            text = "存储与清理",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = DeepTheme.extended.textSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DeepTheme.extended.surfaceElevated)
                .clickable {
                    clearImageCache(context)
                    cacheSizeText = "0.0 MB"
                    cacheClearedToast = true
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CleaningServices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "清理图片与离线缓存",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "已占用 $cacheSizeText",
                        fontSize = 11.sp,
                        color = DeepTheme.extended.textTertiary
                    )
                }
            }
            Text(
                text = if (cacheClearedToast) "已清空" else "立即清理",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 社区功能百宝箱
        Text(
            text = "社区百宝箱",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = DeepTheme.extended.textSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DeepTheme.extended.surfaceElevated)
        ) {
            DrawerActionItem(icon = Icons.Outlined.NotificationsNone, title = "通知偏好", onClick = { onNavigateRoute(Screen.NoticePreferences.route) })
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.5.dp)
            DrawerActionItem(icon = Icons.Outlined.Flag, title = "我的举报", onClick = { onNavigateRoute(Screen.OwnReports.route) })
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.5.dp)
            DrawerActionItem(
                icon = Icons.Outlined.Explore,
                title = "发现与全站百宝箱",
                onClick = onOpenDiscover
            )
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.5.dp)
            DrawerActionItem(
                icon = Icons.Outlined.FactCheck,
                title = "习惯打卡",
                onClick = { onNavigateRoute(Screen.HabitCheckin.route) }
            )
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.5.dp)
            DrawerActionItem(
                icon = Icons.Outlined.AutoStories,
                title = "社区书架",
                onClick = { onNavigateRoute(Screen.Bookshelf.route) }
            )
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.5.dp)
            DrawerActionItem(
                icon = Icons.Outlined.Feedback,
                title = "反馈与建议",
                onClick = { onNavigateRoute(Screen.Feedback.route) }
            )
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.5.dp)
            DrawerActionItem(
                icon = Icons.Outlined.HelpOutline,
                title = "帮助中心",
                onClick = { onNavigateRoute(Screen.HelpCenter.route) }
            )
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.5.dp)
            DrawerActionItem(
                icon = Icons.Outlined.Gavel,
                title = "社区规范与免责声明",
                onClick = { onNavigateRoute(Screen.Rules.route) }
            )
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.5.dp)
            DrawerActionItem(
                icon = Icons.Outlined.Eco,
                title = "社区菜园",
                onClick = { onNavigateRoute(Screen.NativeFarm.route) }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        DrawerActionItem(
            icon = Icons.Outlined.Info,
            title = "检查更新",
            onClick = top.deepcommunity.app.ui.update.LocalCheckUpdates.current
        )

        // 底部关于
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = DeepTheme.extended.textTertiary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            val versionName = remember(context) {
                runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName
                }.getOrNull() ?: "2.0.4"
            }
            Text(
                text = "深度社区 Android v$versionName",
                fontSize = 11.sp,
                color = DeepTheme.extended.textTertiary
            )
        }
    }
}

/** Two rows keep all six choices visible without squeezing the touch targets. */
@Composable
private fun AccentPicker(onSelect: (AppAccent) -> Unit) {
    val palette = DeepTheme.extended
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AppAccent.entries.chunked(3).forEach { accents ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                accents.forEach { accent ->
                    val selected = accent == palette.accent
                    val ink = Color(accent.argb(palette.dark))
                    val fill = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else palette.surfaceElevated.copy(alpha = 0.52f)
                    Row(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .clip(shape)
                            .background(fill)
                            .border(1.dp, if (selected) ink.copy(alpha = 0.6f) else palette.border, shape)
                            .selectable(selected = selected, role = Role.RadioButton) {
                                if (!selected) {
                                    haptic.givePulse(Pulse.Selection)
                                    onSelect(accent)
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(22.dp).background(ink, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Outlined.Check, contentDescription = null,
                                modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
                        }
                        Text(
                            text = accent.title,
                            modifier = Modifier.weight(1f, fill = false),
                            color = if (selected) ink else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerActionItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = DeepTheme.extended.textTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun getCacheSize(context: Context): String {
    return try {
        val size = context.cacheDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
        val mb = size / (1024.0 * 1024.0)
        String.format(java.util.Locale.getDefault(), "%.1f MB", mb)
    } catch (_: Exception) {
        "0.0 MB"
    }
}

private fun clearImageCache(context: Context) {
    try {
        context.cacheDir.deleteRecursively()
    } catch (_: Exception) {}
}
