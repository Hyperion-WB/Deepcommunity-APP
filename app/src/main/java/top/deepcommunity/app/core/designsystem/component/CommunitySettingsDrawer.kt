package top.deepcommunity.app.core.designsystem.component

import coil.imageLoader

import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.HorizontalDivider
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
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
import top.deepcommunity.app.ui.admin.MobileAdminScope
import top.deepcommunity.app.ui.admin.VerifiedMobileAdmin
import top.deepcommunity.app.ui.admin.rememberVerifiedMobileAdmin
import top.deepcommunity.app.ui.admin.showWorkbenchInSettingsMenu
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
    val motion = rememberThemeMotionAllowed()
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val checkUpdates = LocalCheckUpdates.current
    val adminProof = rememberVerifiedMobileAdmin(enabled = true, surface = "community-settings")
    val settingsScroll = rememberLazyListState()
    val paletteScroll = rememberLazyGridState()
    var choosingColor by rememberSaveable { mutableStateOf(false) }
    var bodyReady by remember { mutableStateOf(false) }
    val bodyOpacity = animateFloatAsState(if (bodyReady) 1f else 0f,
        if (motion) tween(165, easing = DeepMotion.glide) else snap(), label = "settings-open-ink")

    GlassOperationSheet(title = "社区设置", onDismissRequest = onCloseDrawer,
        sheetState = sheet, animatePhoneDismiss = true) { expanded, closeThen ->
        LaunchedEffect(sheet) { awaitGlassShell(); bodyReady = true }
        BackHandler(enabled = choosingColor) { choosingColor = false }
        // Leave a clear scrim region above the sheet, also on shorter displays.
        // Both pages share this viewport so the native bottom anchor stays put.
        Column(modifier.fillMaxWidth().fillMaxHeight(if (expanded) 1f else .72f).navigationBarsPadding()) {
            SettingsHeader(
                choosingColor = choosingColor,
                adminProof = adminProof,
                onBack = { choosingColor = false },
                onClose = { closeThen {} },
                onCheckUpdates = { closeThen(checkUpdates) },
                onOpenWorkbench = { closeThen { onNavigateRoute(Screen.AdminWorkspace.route) } },
            )
            HorizontalDivider(color = DeepTheme.extended.border, thickness = 0.6.dp)
            if (!bodyReady) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    QuietActivityDots(true)
                }
            } else {
                val scene: @Composable (Boolean) -> Unit = { showColors ->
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
                        adminScope = adminProof?.scope,
                        onOpenColors = { choosingColor = true },
                        onOpenDiscover = { closeThen(onOpenDiscover) },
                        onNavigateRoute = { route -> closeThen { onNavigateRoute(route) } },
                        onCheckUpdates = { closeThen(checkUpdates) }
                    )
                }
                }
                if (expanded) TabletStageMotion(choosingColor, Modifier.fillMaxWidth().weight(1f),
                    backwards = !choosingColor, content = scene)
                else AnimatedContent(
                    targetState = choosingColor,
                    modifier = Modifier.fillMaxWidth().weight(1f).graphicsLayer {
                        alpha = if (motion) bodyOpacity.value else 1f
                        translationY = if (motion) 6.dp.toPx() * (1f - bodyOpacity.value) else 0f
                    },
                    transitionSpec = {
                        if (!motion) EnterTransition.None togetherWith ExitTransition.None
                        else (fadeIn(tween(205, easing = DeepMotion.glide), initialAlpha = .62f) +
                            slideInHorizontally(tween(205, easing = DeepMotion.glide)) {
                                (if (targetState) it else -it) / 24
                            }) togetherWith fadeOut(tween(125))
                    },
                    label = "settings-content",
                ) { showColors -> scene(showColors) }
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
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier.size(42.dp).background(DeepTheme.accentBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "深", color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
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
                maxLines = if (LocalDensity.current.fontScale >= 1.3f) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                color = DeepTheme.extended.textTertiary
            )
        }
        // One fixed target regardless of permission, with the role-only choice confined to a popup.
        if (!choosingColor) {
            SettingsMoreMenu(adminProof, onCheckUpdates, onOpenWorkbench)
        }
        GlassIconButton(onClick = onClose) {
            ComposerToolGlyph(ComposerGlyph.Close, "关闭设置", Modifier.size(21.dp))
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
            MoreDotsGlyph("更多设置", Modifier.size(21.dp))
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
internal fun SettingsList(
    modifier: Modifier,
    listState: LazyListState,
    adminScope: MobileAdminScope?,
    onOpenColors: () -> Unit,
    onOpenDiscover: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onCheckUpdates: () -> Unit
) {
    val context = LocalContext.current
    val currentThemeMode by ThemeManager.themeMode.collectAsState()
    var cacheSizeText by remember { mutableStateOf<String?>(null) }
    var cacheClearedToast by remember { mutableStateOf(false) }
    var cacheClearing by remember { mutableStateOf(false) }
    var cacheClearFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf("") }
    var anchor by remember { mutableStateOf<SettingsAnchor?>(null) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(anchor, query) {
        val target = anchor
        if (target != null && query.isBlank()) {
            withFrameNanos { }
            listState.scrollToItem(target.itemIndex)
            anchor = null
        }
    }

    // Walking a large cache on the UI thread would block the entrance animation.
    LaunchedEffect(context) {
        cacheSizeText = withContext(Dispatchers.IO) { getCacheSize(context) }
    }
    Column(modifier) {
        GlassSearchField(value = query, onValueChange = { query = it.take(120) },
            hint = "搜索设置与社区功能",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            onClear = { query = "" }, onSearch = { focusManager.clearFocus() })
        if (query.isNotBlank()) {
            SettingsEntrySearchResults(query, adminScope, Modifier.weight(1f)) { target ->
                focusManager.clearFocus()
                query = ""
                when (target) {
                    is SettingsEntryTarget.Anchor -> anchor = target.anchor
                    is SettingsEntryTarget.Route -> onNavigateRoute(target.route)
                    SettingsEntryTarget.Colors -> onOpenColors()
                    SettingsEntryTarget.Discover -> onOpenDiscover()
                    SettingsEntryTarget.Update -> onCheckUpdates()
                }
            }
        } else FeatheredLazyColumn(Modifier.weight(1f), state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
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
                themeGlyphs = ThemeControlGlyph.entries,
                adaptiveLabels = true,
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
        item("interaction") {
            GlassSettingsSurface {
                DrawerActionItem(
                    icon = Icons.Outlined.Vibration,
                    title = "交互与体验",
                    onClick = { onNavigateRoute(Screen.InteractionSettings.route) }
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
        item("cache") { Column {
            val cacheEnabled = cacheSizeText != null && !cacheClearing
            // 缓存管理
            Text(
                text = "存储与清理",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = DeepTheme.extended.textSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            GlassSettingsSurface {
                GlassSettingsRow(
                    title = "清理图片与离线缓存", icon = Icons.Outlined.CleaningServices,
                    explanation = cacheSizeText?.let { "已占用 $it" } ?: "正在统计…",
                    value = when {
                        cacheClearing -> "正在清理"
                        cacheClearedToast -> "已清空"
                        cacheClearFailed -> "清理未完成 · 重试"
                        else -> "立即清理"
                    },
                    enabled = cacheEnabled, showChevron = false,
                    onClick = {
                        if (!cacheClearing) {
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
                    },
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

        } }
        item("community") {
            CommunityToolboxSection(
                onNavigateRoute = onNavigateRoute,
                onOpenDiscover = onOpenDiscover,
                onRestoreExternalLinkAlerts = {
                    clearRememberedExternalOrigins(context)
                    Toast.makeText(context, "已恢复站外链接提醒", Toast.LENGTH_SHORT).show()
                },
                onCheckUpdates = onCheckUpdates,
                drawListRow = { icon, title, action ->
                    DrawerActionItem(icon = icon, title = title, onClick = action)
                },
            )
        }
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
}

@Composable
private fun AccentPicker(onOpen: () -> Unit) {
    val palette = DeepTheme.extended
    GlassSettingsSurface {
        GlassSettingsRow(
            title = "主题与强调色", icon = null,
            value = if (palette.preset == AppThemePreset.CLASSIC) palette.accent.title else palette.preset.title,
            onClickLabel = "选择全局主题", onClick = onOpen,
            leading = { glyph ->
                AccentPreviewLens(brush = DeepTheme.accentBrush, glyph = glyph, modifier = Modifier.size(20.dp))
            },
        )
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
    FeatheredLazyVerticalGrid(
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
            ThemeCheckGlyph(selected, colors.onPrimary, Modifier.size(18.dp))
        }
        Text(accent.title, color = if (selected) colors.primary else colors.onSurface,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun DrawerActionItem(icon: ImageVector, title: String, onClick: () -> Unit) {
    GlassSettingsRow(title = title, icon = icon, onClick = onClick)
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
    runCatching {
        context.imageLoader.memoryCache?.clear()
        context.imageLoader.diskCache?.clear()
        // Other disposable caches may still be removed; don't destroy the open journal.
        context.cacheDir.listFiles().orEmpty().filter { it.name != "artwork_v2" }
            .all { it.deleteRecursively() }
    }.getOrDefault(false)
