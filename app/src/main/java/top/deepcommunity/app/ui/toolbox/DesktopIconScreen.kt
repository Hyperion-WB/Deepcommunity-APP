package top.deepcommunity.app.ui.toolbox

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.deepcommunity.app.R
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassSwitch
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.launcher.DesktopIcon
import top.deepcommunity.app.launcher.DesktopIconChoice
import top.deepcommunity.app.launcher.DesktopIcons
import java.time.LocalDate

@Composable
internal fun DesktopIconScreen(onBackClick: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var choice by remember(app) { mutableStateOf(DesktopIcons.choice(app)) }
    val current by DesktopIcons.current.collectAsState()
    var saving by remember(app) { mutableStateOf(false) }
    var error by remember(app) { mutableStateOf(false) }

    fun apply(next: DesktopIconChoice) {
        if (saving) return
        saving = true
        error = false
        val result = DesktopIcons.worker.submit<Pair<Boolean, DesktopIconChoice>> {
            DesktopIcons.set(app, next) to DesktopIcons.choice(app)
        }
        scope.launch {
            try {
                val (applied, saved) = withContext(Dispatchers.IO) { result.get() }
                choice = saved
                error = !applied
            } catch (_: java.util.concurrent.ExecutionException) {
                error = true
            } finally {
                saving = false
            }
        }
    }

    ToolboxPageScaffold(title = "桌面图标", onBackClick = onBackClick) {
        val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
        LazyVerticalGrid(
            columns = GridCells.Adaptive((102 * fontScale).dp),
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "controls", span = { GridItemSpan(maxLineSpan) }) {
                GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            current?.let { "当前桌面图标：${it.title}" } ?: "桌面图标",
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.titleMedium, color = colors.onSurface,
                        )
                        Text(
                            "下方按圆角方形预览。手机桌面的形状由系统决定；切换后桌面可能稍后刷新。",
                            Modifier.padding(top = 5.dp, bottom = 6.dp),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        )
                        IconSwitchRow(
                            "每周轮换", "只在日常款中轮换。",
                            choice.rotationSince != null, !saving,
                        ) { on -> apply(choice.copy(rotationSince = if (on) LocalDate.now() else null)) }
                        IconSwitchRow(
                            "节日自动换", "节日优先，结束后恢复原来的选择。",
                            choice.holidays, !saving,
                        ) { on -> apply(choice.copy(holidays = on)) }
                        if (error) {
                            Text(
                                "桌面图标未能切换，请重试。",
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodySmall, color = colors.error,
                            )
                        }
                    }
                }
            }
            item(key = "materials", span = { GridItemSpan(maxLineSpan) }) {
                IconSectionTitle("新款材质", "点选任意图标会立即使用它，并关闭自动切换。")
            }
            items(DesktopIcon.newMaterials, key = { it.name }) { icon ->
                DesktopIconTile(icon, current == icon, !saving) { apply(DesktopIconChoice(manual = icon)) }
            }
            item(key = "daily", span = { GridItemSpan(maxLineSpan) }) {
                IconSectionTitle("经典与日常", "原来的样式都保留了。")
            }
            items(DesktopIcon.everyday.filterNot { it in DesktopIcon.newMaterials }, key = { it.name }) { icon ->
                DesktopIconTile(icon, current == icon, !saving) { apply(DesktopIconChoice(manual = icon)) }
            }
            item(key = "festive", span = { GridItemSpan(maxLineSpan) }) {
                IconSectionTitle("节日款", "也可以手动选用，不必等到节日。")
            }
            items(DesktopIcon.entries.filter { it.festive }, key = { it.name }) { icon ->
                DesktopIconTile(icon, current == icon, !saving) { apply(DesktopIconChoice(manual = icon)) }
            }
        }
    }
}

@Composable
private fun IconSwitchRow(title: String, hint: String, selected: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GlassSwitch(selected, onChange, enabled = enabled, modifier = Modifier.semantics { contentDescription = title })
    }
}

@Composable
private fun IconSectionTitle(title: String, hint: String) {
    Column(Modifier.padding(start = 3.dp, top = 9.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DesktopIconTile(icon: DesktopIcon, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val mask = RoundedCornerShape(24)
    GlassBox(
        Modifier.fillMaxWidth().clip(DeepCorners.Card).selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        shape = DeepCorners.Card,
        backgroundColor = if (selected) colors.primaryContainer.copy(alpha = .82f) else colors.surface.copy(alpha = .73f),
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 118.dp).padding(horizontal = 5.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(58.dp).clip(mask).background(colors.surfaceVariant)) {
                Image(
                    painterResource(icon.previewResource()), null,
                    Modifier.fillMaxSize().graphicsLayer {
                        val scale = if (icon == DesktopIcon.CLASSIC) 1f else 1.5f
                        scaleX = scale
                        scaleY = scale
                    },
                    contentScale = ContentScale.Crop,
                )
            }
            Text(
                icon.title, Modifier.padding(top = 6.dp),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            )
            Text(
                if (selected) "使用中" else " ", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            )
        }
    }
}

private fun DesktopIcon.previewResource(): Int = when (this) {
    DesktopIcon.CLASSIC -> R.drawable.ic_dc_classic_preview
    DesktopIcon.PIXEL -> R.drawable.ic_dc_pixel
    DesktopIcon.FELT -> R.drawable.ic_dc_felt
    DesktopIcon.CLAY -> R.drawable.ic_dc_clay
    DesktopIcon.GLASS -> R.drawable.ic_dc_glass
    DesktopIcon.ACRYLIC -> R.drawable.ic_dc_acrylic
    DesktopIcon.WATERCOLOR -> R.drawable.ic_dc_watercolor
    DesktopIcon.KRAFT -> R.drawable.ic_dc_kraft
    DesktopIcon.DOT -> R.drawable.ic_dc_dot
    DesktopIcon.CARTOON -> R.drawable.ic_dc_cartoon
    DesktopIcon.TOY -> R.drawable.ic_dc_toy
    DesktopIcon.DEPTH -> R.drawable.ic_dc_depth
    DesktopIcon.NEON -> R.drawable.ic_dc_neon
    DesktopIcon.ENAMEL -> R.drawable.ic_dc_enamel
    DesktopIcon.CHROME -> R.drawable.ic_dc_chrome
    DesktopIcon.OBSIDIAN -> R.drawable.ic_dc_obsidian
    DesktopIcon.JADE -> R.drawable.ic_dc_jade
    DesktopIcon.DENIM -> R.drawable.ic_dc_denim
    DesktopIcon.ORIGAMI -> R.drawable.ic_dc_origami
    DesktopIcon.HOLOGRAM -> R.drawable.ic_dc_hologram
    DesktopIcon.PORCELAIN -> R.drawable.ic_dc_porcelain
    DesktopIcon.CARBON -> R.drawable.ic_dc_carbon
    DesktopIcon.AMBER -> R.drawable.ic_dc_amber
    DesktopIcon.BLUEPRINT -> R.drawable.ic_dc_blueprint
    DesktopIcon.TERRACOTTA -> R.drawable.ic_dc_terracotta
    DesktopIcon.NEWYEAR -> R.drawable.ic_dc_newyear
    DesktopIcon.SPRING -> R.drawable.ic_dc_spring
    DesktopIcon.LANTERN -> R.drawable.ic_dc_lantern
    DesktopIcon.DRAGONBOAT -> R.drawable.ic_dc_dragonboat
    DesktopIcon.MIDAUTUMN -> R.drawable.ic_dc_midautumn
    DesktopIcon.NATIONAL -> R.drawable.ic_dc_national
    DesktopIcon.HALLOWEEN -> R.drawable.ic_dc_halloween
    DesktopIcon.CHRISTMAS -> R.drawable.ic_dc_christmas
}
