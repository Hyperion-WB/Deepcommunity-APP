package top.deepcommunity.app.core.designsystem.component

import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.deepcommunity.app.core.common.AppAccent
import top.deepcommunity.app.core.common.AppThemeMode
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.core.designsystem.theme.rememberAccentBrush
import top.deepcommunity.app.core.navigation.clearRememberedExternalOrigins
import top.deepcommunity.app.ui.admin.VerifiedMobileAdmin
import top.deepcommunity.app.ui.admin.rememberVerifiedMobileAdmin
import top.deepcommunity.app.ui.admin.showWorkbenchInSettingsMenu
import top.deepcommunity.app.ui.navigation.BackMotionPreference
import top.deepcommunity.app.ui.navigation.supportsDestinationBackPreview
import top.deepcommunity.app.ui.navigation.Screen
import top.deepcommunity.app.ui.update.LocalCheckUpdates

@Composable
fun CommunitySettingsDrawer(
    onCloseDrawer: () -> Unit,
    onOpenDiscover: () -> Unit = {},
    onNavigateRoute: (String) -> Unit = {},
    onOpenWebPage: (url: String, title: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val checkUpdates = LocalCheckUpdates.current
    val adminProof = rememberVerifiedMobileAdmin(enabled = true, surface = "community-settings")
    val settingsScroll = rememberLazyListState()
    val paletteScroll = rememberLazyGridState()
    var choosingColor by rememberSaveable { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var bodyReady by remember { mutableStateOf(false) }

    // Do not navigate through a moving dialog or enqueue a second route on a double tap.
    fun closeThen(action: () -> Unit = {}) {
        if (closing) return
        closing = true
        scope.launch {
            try {
                sheet.hide()
                if (!sheet.isVisible) {
                    onCloseDrawer()
                    action()
                }
            } finally {
                closing = false
            }
        }
    }

    GlassBottomSheet(onDismissRequest = onCloseDrawer, sheetState = sheet) {
        LaunchedEffect(sheet) { awaitGlassShell(); bodyReady = true }
        BackHandler(enabled = choosingColor) { choosingColor = false }
        // Leave a clear scrim region above the sheet, also on shorter displays.
        // Both pages share this viewport so the native bottom anchor stays put.
        Column(modifier.fillMaxWidth().fillMaxHeight(.72f).navigationBarsPadding()) {
            SettingsHeader(
                choosingColor = choosingColor,
                adminProof = adminProof,
                onBack = { choosingColor = false },
                onClose = { closeThen() },
                onCheckUpdates = { closeThen(checkUpdates) },
                onOpenWorkbench = { closeThen { onNavigateRoute(Screen.AdminWorkspace.route) } },
            )
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.6.dp)
            if (!bodyReady) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    QuietActivityDots(true)
                }
            } else Crossfade(
                targetState = choosingColor,
                modifier = Modifier.fillMaxWidth().weight(1f),
                animationSpec = tween(145),
                label = "settings-content"
            ) { showColors ->
                if (showColors) {
                    AccentGrid(
                        paletteScroll,
                        onPreset = { ThemeManager.setPreset(context, it) },
                        onSelect = {
                            ThemeManager.setAccent(context, it)
                            ThemeManager.setPreset(context, AppThemePreset.CLASSIC)
                        }
                    )
                } else {
                    SettingsList(
                        modifier = Modifier.fillMaxSize(),
                        listState = settingsScroll,
                        onOpenColors = { choosingColor = true },
                        onOpenDiscover = { closeThen(onOpenDiscover) },
                        onNavigateRoute = { route -> closeThen { onNavigateRoute(route) } },
                        onCheckUpdates = { closeThen(checkUpdates) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsHeader(
    choosingColor: Boolean,
    adminProof: VerifiedMobileAdmin?,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenWorkbench: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, bottom = 10.dp)
    ) {
        if (choosingColor) {
            GlassBackButton(onClick = onBack, label = "返回设置")
        } else {
            Box(
                modifier = Modifier.size(42.dp).background(DeepTheme.accentBrush, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "深", color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (choosingColor) "外观主题" else "深度极客社区",
                modifier = Modifier.semantics { heading() },
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = if (LocalDensity.current.fontScale >= 1.28f) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (choosingColor) DeepTheme.extended.preset.title else "deepcommunity.top",
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = DeepTheme.extended.textTertiary
            )
        }
        // One fixed target regardless of permission, with the role-only choice confined to a popup.
        if (!choosingColor) {
            SettingsMoreMenu(adminProof, onCheckUpdates, onOpenWorkbench)
        }
        GlassIconButton(onClick = onClose) {
            Icon(Icons.Outlined.Close, contentDescription = "关闭设置", modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SettingsMoreMenu(
    verifiedNow: VerifiedMobileAdmin?,
    onCheckUpdates: () -> Unit,
    onOpenWorkbench: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var openedWith by remember { mutableStateOf<VerifiedMobileAdmin?>(null) }
    val workbenchVisible = showWorkbenchInSettingsMenu(openedWith, verifiedNow)
    // If a privileged snapshot is revoked, dismiss rather than leave stale content onscreen.
    val menuVisible = menuOpen && (openedWith == null || workbenchVisible)
    LaunchedEffect(menuVisible) { if (!menuVisible) menuOpen = false }
    Box {
        GlassIconButton(onClick = {
            openedWith = verifiedNow
            menuOpen = true
        }) {
            Icon(Icons.Outlined.MoreHoriz, contentDescription = "更多设置", modifier = Modifier.size(20.dp))
        }
        GlassContextMenu(expanded = menuVisible, title = "更多设置", onDismissRequest = { menuOpen = false }) {
            GlassContextAction(text = "检查更新", icon = { Icon(Icons.Outlined.Info, null) }, onClick = {
                menuOpen = false
                onCheckUpdates()
            })
            if (workbenchVisible) {
                GlassContextAction(text = "管理工作台", icon = { Icon(Icons.Outlined.AdminPanelSettings, null) }, onClick = {
                    menuOpen = false
                    if (showWorkbenchInSettingsMenu(openedWith, verifiedNow)) onOpenWorkbench()
                })
            }
        }
    }
}

@Composable
private fun SettingsList(
    modifier: Modifier,
    listState: LazyListState,
    onOpenColors: () -> Unit,
    onOpenDiscover: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onCheckUpdates: () -> Unit
) {
    val context = LocalContext.current
    val currentThemeMode by ThemeManager.themeMode.collectAsState()
    val isHapticEnabled by ThemeManager.hapticEnabled.collectAsState()
    var cacheSizeText by remember { mutableStateOf<String?>(null) }
    var cacheClearedToast by remember { mutableStateOf(false) }
    var cacheClearing by remember { mutableStateOf(false) }
    var cacheClearFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Walking a large cache on the UI thread would block the entrance animation.
    LaunchedEffect(context) {
        cacheSizeText = withContext(Dispatchers.IO) { getCacheSize(context) }
    }
    LazyColumn(modifier, state = listState, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        item("appearance") { Column {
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
            AccentPicker(onOpenColors)

            Spacer(modifier = Modifier.height(24.dp))

        } }
        item("haptics") { Column {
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
                    .clip(DeepCorners.Control)
                    .background(DeepTheme.extended.surfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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

            val supportsBackPreview = supportsDestinationBackPreview(Build.VERSION.SDK_INT)
            val backPreview by remember(context.applicationContext) {
                BackMotionPreference.observe(context)
            }.collectAsState()
            Row(
                Modifier.fillMaxWidth().clip(DeepCorners.Control)
                    .background(DeepTheme.extended.surfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("预测性返回", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (supportsBackPreview) "从屏幕边缘返回时，随手势预览上一页"
                        else "需要 Android 14 或更高版本",
                        fontSize = 11.sp, color = DeepTheme.extended.textSecondary
                    )
                }
                GlassSwitch(
                    checked = supportsBackPreview && backPreview,
                    onCheckedChange = { if (supportsBackPreview) BackMotionPreference.set(context, it) },
                    enabled = supportsBackPreview,
                    modifier = Modifier.semantics { contentDescription = "预测性返回" }
                )
            }
            Spacer(modifier = Modifier.height(14.dp))


        } }
        item("cache") { Column {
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
                    .clip(DeepCorners.Control)
                    .background(DeepTheme.extended.surfaceElevated)
                    .clickable(enabled = cacheSizeText != null && !cacheClearing, role = Role.Button) {
                        if (cacheClearing) return@clickable
                        cacheClearing = true
                        cacheClearedToast = false
                        cacheClearFailed = false
                        scope.launch {
                            try {
                                val (cleared, currentSize) = withContext(Dispatchers.IO) {
                                    clearImageCache(context) to getCacheSize(context)
                                }
                                cacheSizeText = currentSize
                                cacheClearedToast = cleared
                                cacheClearFailed = !cleared
                            } finally {
                                cacheClearing = false
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                            text = cacheSizeText?.let { "已占用 $it" } ?: "正在统计…",
                            fontSize = 11.sp,
                            color = DeepTheme.extended.textTertiary
                        )
                    }
                }
                Text(
                    text = when {
                        cacheClearing -> "正在清理"
                        cacheClearedToast -> "已清空"
                        cacheClearFailed -> "清理未完成 · 重试"
                        else -> "立即清理"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

        } }
        item("community") { Column {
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
                    .clip(DeepCorners.Control)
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
                    icon = Icons.Outlined.NotificationsNone,
                    title = "恢复站外链接提醒",
                    onClick = {
                        clearRememberedExternalOrigins(context)
                        Toast.makeText(context, "已恢复站外链接提醒", Toast.LENGTH_SHORT).show()
                    }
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
                onClick = onCheckUpdates
            )

        } }
        item("about") {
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
                    }.getOrNull() ?: "2.0.9"
                }
                Text(
                    text = "深度社区 Android v$versionName",
                    fontSize = 11.sp,
                    color = DeepTheme.extended.textTertiary
                )
            }
        }
    }
}

@Composable
private fun AccentPicker(onOpen: () -> Unit) {
    val palette = DeepTheme.extended
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth().clip(DeepCorners.Control)
            .background(palette.surfaceElevated)
            .clickable(role = Role.Button, onClickLabel = "选择全局主题") {
                haptic.givePulse(Pulse.Click)
                onOpen()
            }
            .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(22.dp).background(DeepTheme.accentBrush, CircleShape))
        Text("主题与强调色", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface)
        Text(if (palette.preset == AppThemePreset.CLASSIC) palette.accent.title else palette.preset.title, color = palette.accentStart, style = MaterialTheme.typography.labelLarge)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            modifier = Modifier.size(18.dp), tint = palette.textTertiary)
    }
}

@Composable
private fun AccentGrid(
    scroll: LazyGridState, onPreset: (AppThemePreset) -> Unit, onSelect: (AppAccent) -> Unit
) {
    val selectedPreset by ThemeManager.preset.collectAsState()
    val savedAccent by ThemeManager.accent.collectAsState()
    val palette = DeepTheme.extended
    val haptic = LocalHapticFeedback.current
    val sections = remember {
        listOf("纯色" to AppAccent.entries.filterNot { it.isGradient },
            "渐变" to AppAccent.entries.filter { it.isGradient })
    }
    // Never squeeze large text or turn swatches into tiny targets on narrow screens.
    val cellWidth = 44.dp + 24.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = cellWidth),
        state = scroll,
        modifier = Modifier.fillMaxSize().selectableGroup(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "global-theme-gallery", span = { GridItemSpan(maxLineSpan) }) {
            ThemePresetGallery(selectedPreset, savedAccent, onPreset)
        }
        item(key = "classic-description", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(top = 13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("自定义强调色", Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall)
                Text("仅更换按钮、链接与选中态颜色。选择色卡时，页面底色恢复原色。",
                    style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }
        sections.forEach { (title, colors) ->
            item(key = title, span = { GridItemSpan(maxLineSpan) }) {
                Text(title, Modifier.padding(top = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
            }
            items(colors, key = { it.key }) { accent ->
                AccentSwatch(accent, selected = selectedPreset == AppThemePreset.CLASSIC && accent == savedAccent) {
                    haptic.givePulse(Pulse.Selection)
                    onSelect(accent)
                }
            }
        }
    }
}

@Composable
private fun AccentSwatch(accent: AppAccent, selected: Boolean, onSelect: () -> Unit) {
    val palette = DeepTheme.extended
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(DeepCorners.Control)
            .then(if (selected) Modifier.background(colors.primaryContainer) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton) {
                if (!selected) onSelect()
            }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
    ) {
        Box(
            Modifier.size(width = 58.dp, height = 30.dp)
                .background(rememberAccentBrush(accent, palette.dark), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(Icons.Outlined.Check, contentDescription = null,
                modifier = Modifier.size(18.dp), tint = colors.onPrimary)
        }
        Text(accent.title, color = if (selected) colors.primary else colors.onSurface,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun DrawerActionItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val feedback = LocalHapticFeedback.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = source, indication = null, role = Role.Button) {
                feedback.givePulse(Pulse.Click)
                onClick()
            }
            .surfacePress(source)
            .glassFaceLighting(GlassPlane.Panel, dark, opticalGain = .25f)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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

private fun clearImageCache(context: Context): Boolean =
    runCatching { context.cacheDir.deleteRecursively() }.getOrDefault(false)
