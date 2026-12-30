package top.deepcommunity.app.ui.farm

import top.deepcommunity.app.core.designsystem.component.FarmActionIcon
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.graphicsLayer
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
import android.os.SystemClock
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import top.deepcommunity.app.core.designsystem.component.GlyphFilledTonalButton as FilledTonalButton
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.QuietActivityDots
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.deepcommunity.app.data.model.*
import top.deepcommunity.app.ui.toolbox.ToolboxEmptyBox
import top.deepcommunity.app.ui.toolbox.ToolboxLoadingBox
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NativeFarmScreen(onBack: () -> Unit, onWeb: () -> Unit, vm: NativeFarmViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    val farm = ui.farm
    var plainGame by rememberSaveable { mutableStateOf(false) }
    var zone by rememberSaveable { mutableStateOf(FarmZone.Outdoor) }
    var fieldFilter by rememberSaveable { mutableStateOf(FarmFieldFilter.All) }
    var mapOpen by rememberSaveable { mutableStateOf(false) }
    var module by rememberSaveable { mutableStateOf<FarmModule?>(null) }
    var harvestZone by rememberSaveable { mutableStateOf<FarmZone?>(null) }
    var careOwner by rememberSaveable { mutableStateOf<String?>(null) }
    var settlementPrompt by remember { mutableStateOf(false) }
    val canAct = !ui.busy && !ui.needsRefresh
    LaunchedEffect(ui.needsRefresh) {
        settlementPrompt = ui.needsRefresh
        if (ui.needsRefresh) {
            // Close stale confirmations and prevent another resource-consuming action.
            module = null
            mapOpen = false
            harvestZone = null
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !vm.ui.value.needsRefresh) {
                if (vm.ui.value.farm?.river?.cast != null) vm.refresh() else vm.refreshIfStale()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    FarmGameScaffold(plainGame, { plainGame = !plainGame }, title = "社区菜园",
        subtitle = farm?.let { "第 ${it.world.day} 天 · ${it.world.season}季 ${it.world.weather}" },
        onBack = onBack, onRefresh = vm::refresh) {
        if (farm == null) {
            if (ui.busy || ui.error == null) ToolboxLoadingBox()
            else Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ui.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = vm::refresh) { Text("重试") }
                    TextButton(onClick = onWeb) { FarmActionLabel(FarmGlyph.Web, "打开网页版") }
                }
            }
        } else {
            val hasShears = "tea_shears" in farm.state.equipment
            val fields = remember(farm.state) { FarmZone.entries.flatMap(farm::visibleFields) }
            val ripe = FarmZone.entries.sumOf { farm.harvestablePlots(it).size }
            val now by produceState(farm.nowSeconds(), farm, lifecycle) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (isActive) {
                        value = farm.nowSeconds()
                        delay(15_000)
                    }
                }
            }
            val maturity = remember(fields, now) { FarmMaturity.from(fields, now) }
            val zoneFields = remember(fields, zone) { fields.filter { it.zone == zone } }
            val counts = remember(zoneFields, hasShears) {
                FarmFieldFilter.entries.associateWith { filter -> zoneFields.count { filter.accepts(it, hasShears) } }
            }
            val motion = rememberThemeMotionAllowed()
            val harvest = ui.harvestReceipt
            var activeHarvest by remember { mutableStateOf<FarmHarvestReceipt?>(null) }
            LaunchedEffect(harvest, motion) {
                val left = (harvest?.timeMs ?: 0L) + 780L - SystemClock.elapsedRealtime()
                activeHarvest = harvest?.takeIf { motion && left > 0L }
                if (activeHarvest != null) delay(left)
                activeHarvest = null
            }
            val settling = activeHarvest?.plotIds.orEmpty()
            val visible = remember(zoneFields, fieldFilter, hasShears, settling) {
                zoneFields.filter { fieldFilter.accepts(it, hasShears) ||
                    (fieldFilter == FarmFieldFilter.Ready && it.id in settling) }
            }
            val locked = farm.jail?.case != null
            FeatheredLazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "garden-summary") {
                    FarmGamePanel(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("今日农事", style = MaterialTheme.typography.titleLarge)
                                    Text("${farm.world.season}季 · ${farm.world.weather}", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    QuietActivityDots(ui.busy)
                                }
                                if (!plainGame && LocalDensity.current.fontScale < 1.4f)
                                    FarmPastoralArt(Modifier.width(104.dp).height(55.dp), farm.world.weather)
                            }
                            FarmResourceHud(farm, ripe)
                            HarvestCount(farm.state.barn.harvested.values.sumOf { it.toLong() }, motion && harvest != null)
                            if (locked) Text("当前在小黑屋，部分农务暂不可用。", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (module == null && ui.selected == null && ui.sowing == null && ui.barnSale == null && (ui.error != null || ui.message != null)) item(key = "garden-feedback") {
                    FarmFeedback(ui.error, ui.message)
                }
                if (ui.needsRefresh) item(key = "pending-ledger") {
                    FarmGamePanel(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("操作结果待核对", style = MaterialTheme.typography.titleSmall)
                            Text("请重新读取菜园账本，确认地块和库存后再继续操作。")
                            Button(onClick = vm::refresh, enabled = !ui.busy) { Text("读取当前账本") }
                        }
                    }
                }
                if (farm.wanderingTrader != null) item(key = "garden-trader") {
                    FarmTraderSummary(farm, now, canAct) { module = FarmModule.Trader }
                }
                item(key = "garden-tools") {
                    FarmGamePanel(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                FarmActionIcon(FarmGlyph.Tools, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("随身农具", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            }
                            FarmQuickToolsPanel(farm, now, canAct,
                                onMeal = { module = FarmModule.Meals },
                                onWater = { vm.batchCare("water") },
                                onDebug = { vm.batchCare("debug") },
                                onGrandpa = vm::grandpa)
                            Text(if (ripe == 0) "一键收获 · 暂无可收获地块" else "一键收获 · $ripe 块可收",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            maturity?.let { batch ->
                                if (batch.time <= now) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("有 ${batch.count} 块已到预计成熟时间", Modifier.align(Alignment.CenterVertically),
                                            style = MaterialTheme.typography.bodySmall)
                                        TextButton(onClick = vm::refresh, enabled = canAct,
                                            contentPadding = PaddingValues(horizontal = 6.dp)) { FarmActionLabel(FarmGlyph.Refresh, "刷新确认") }
                                    }
                                } else Text("下一批 · ${farmClock(batch.time)} · ${batch.count} 块（北京时间）",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item(key = "zones") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FarmLandTabs(zone, onSelect = { zone = it })
                        val count = farm.sowingPlots(zone).size
                        val zoneRipe = farm.harvestablePlots(zone).size
                        Row(Modifier.fillMaxWidth().padding(start = 3.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("${zone.label} · $count 块可播 · $zoneRipe 块待收", Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { vm.beginBatchSowing(zone) }, enabled = canAct && count > 0) {
                                FarmActionLabel(FarmGlyph.Seed, "批量播种")
                            }
                            TextButton(onClick = {
                                vm.clearHarvestSelectionFeedback()
                                harvestZone = zone
                            }, enabled = canAct && zoneRipe > 0) {
                                FarmActionLabel(FarmGlyph.Harvest, "选地收获")
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FarmFieldFilter.entries.forEach { filter ->
                                FilterChip(selected = fieldFilter == filter, onClick = { fieldFilter = filter },
                                    label = { Text("${filter.label} ${counts.getValue(filter)}") })
                            }
                        }
                    }
                }
                if (visible.isNotEmpty()) item(key = "garden-field-${zone.name}") {
                    GardenFieldBoard(
                        plots = visible, farm = farm, now = now, canAct = canAct,
                        hasShears = hasShears, settling = settling, receipt = activeHarvest,
                        motion = motion, onSelect = vm::select
                    )
                }
                if (visible.isEmpty()) item(key = "empty-zone") { ToolboxEmptyBox(if (zoneFields.isEmpty()) FarmFieldFilter.All.empty else fieldFilter.empty) }
                item(key = "web-more") {
                    FarmGamePanel(Modifier.fillMaxWidth().glyphClickable(onClick = onWeb)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("在网页版打开菜园 ↗", style = MaterialTheme.typography.titleSmall)
                            Text("更多农务、完整导览和特殊活动仍可在网页使用。", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            FarmActionDeck(canAct, ripe, onHarvest = vm::harvestAll, onBarn = vm::openBarn,
                onMarket = { module = FarmModule.Market }, onMap = { mapOpen = true })
            if (mapOpen) GlassBottomSheet(onDismissRequest = { mapOpen = false }, emphasis = ModalGlassEmphasis.Reading) {
                FarmWorkspaceMap(!canAct, onClose = { mapOpen = false }) {
                    mapOpen = false
                    careOwner = null
                    module = it
                }
            }

            val plot = farm.state.plots.firstOrNull { it.id == ui.selected }
            if (plot != null || ui.sowing != null) GlassBottomSheet(onDismissRequest = vm::closePlot) {
                val sow = ui.sowing
                if (sow == null && plot != null) {
                    FarmPlotDetails(farm, plot, locked, ui, vm)
                } else if (sow != null) {
                    SowingDetails(farm, sow, ui, vm)
                }
            }

            harvestZone?.let { picking ->
                val offered = remember(farm, picking) { farm.harvestablePlots(picking) }
                var selected by rememberSaveable(picking) { mutableStateOf<List<Int>>(emptyList()) }
                val ids = remember(offered) { offered.mapTo(hashSetOf(), FarmPlot::id) }
                val valid = selected.filter(ids::contains)
                var sweeping by remember(picking) { mutableStateOf(false) }
                GlassBottomSheet(onDismissRequest = { if (!ui.busy) harvestZone = null }) {
                    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).featheredVerticalScroll(rememberScrollState())
                        .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FarmLocationHeading(FarmGlyph.Harvest, "${picking.label} · 选地收获")
                        FarmPlotSweep(offered, valid, canAct,
                            onSelect = { selected = it.toList() },
                            onToggle = { selected = if (it in valid) valid - it else valid + it },
                            emptyLabel = "本区没有可收获的地块。", selectLabel = "全选可收地块",
                            onSweeping = { sweeping = it })
                        FarmFeedback(ui.error, ui.message)
                        Button(onClick = { vm.harvestSelection(picking, valid) },
                            enabled = canAct && !sweeping && valid.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                            Text(if (ui.busy) "正在收获…" else "收获 ${valid.size} 块")
                        }
                    }
                }
            }

            module?.let { selected ->
                if (selected == FarmModule.Neighbors) {
                    FarmNeighbors(onClose = { module = null }, cropName = { farmItemName(farm, it) },
                        onFarmChanged = vm::refresh, basketAvailable = (farm.state.barn.consumables["extra_basket"] ?: 0) > 0,
                        onCare = { id -> careOwner = id; module = FarmModule.Care })
                } else {
                    FarmWorkspaceSheet(selected, farm, ui, vm, careOwner, onClose = { module = null },
                        onWeb = { module = null; onWeb() }, onBounty = { module = FarmModule.Bounty })
                }
            }

            ui.barnSale?.let { sale ->
                GlassBottomSheet(onDismissRequest = vm::closeBarn) { BarnDetails(farm, sale, ui, vm) }
            }

        }
    }
    if (ui.needsRefresh && settlementPrompt) LiquidDialog(onDismissRequest = { settlementPrompt = false }) {
        Text("菜园操作结果待核对", style = MaterialTheme.typography.titleLarge)
        Text("可能是网络中断。不会自动重发这次操作。请重新读取地块、余额和库存；读取成功后仍要确认是否已结算，再决定是否重新操作。")
        LiquidDialogButton("读取当前账本", true, onClick = { settlementPrompt = false; vm.refresh() })
        LiquidDialogButton("稍后查看", false, onClick = { settlementPrompt = false })
    }
}

/**
 * The garden is a spatial board, not an administrative list. Only one zone is
 * rendered; every action still opens the existing server-backed plot details.
 */
@Composable
private fun GardenFieldBoard(
    plots: List<FarmPlot>, farm: FarmSnapshot, now: Long, canAct: Boolean,
    hasShears: Boolean, settling: Set<Int>, receipt: FarmHarvestReceipt?,
    motion: Boolean, onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val look = LocalFarmGameLook.current
    val wave = rememberContentWave(active = motion, contentReady = true, key = plots.firstOrNull()?.zone)
    val shape = RoundedCornerShape(17.dp)
    Column(Modifier.fillMaxWidth().background(look?.board ?: colors.surfaceVariant, shape)
        .border(1.dp, look?.rim ?: colors.outlineVariant, shape).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            FarmActionIcon(FarmGlyph.Seed, Modifier.size(18.dp), tint = colors.primary)
            Text("农田 · 点击地块进行农务", style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 5.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val scale = LocalDensity.current.fontScale
            val columns = farmBoardColumns(maxWidth.value, scale)
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                plots.chunked(columns).forEachIndexed { rowIndex, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        row.forEachIndexed { columnIndex, plot ->
                            key(plot.id) {
                                GardenPlotTile(
                                    plot, farm.catalog[plot.crop]?.name, now, canAct, hasShears,
                                    plot.id in settling, receipt?.timeMs, motion,
                                    Modifier.weight(1f).contentWave(wave, rowIndex * columns + columnIndex), onClick = { onSelect(plot.id) }
                                )
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GardenPlotTile(
    plot: FarmPlot, cropName: String?, now: Long, canAct: Boolean, hasShears: Boolean,
    harvested: Boolean, receiptTime: Long?, motion: Boolean, modifier: Modifier, onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val look = LocalFarmGameLook.current
    val source = remember(plot.id) { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val glyphMotion = motion && LocalGlyphMotionEnabled.current
    val phase = remember(plot.id) { Animatable(1f) }
    LaunchedEffect(harvested, receiptTime, glyphMotion) {
        if (harvested && glyphMotion) {
            phase.snapTo(0f)
            phase.animateTo(1f, tween(360))
        } else phase.snapTo(1f)
    }
    val status = plot.fieldStatus(hasShears)
    val warnings = plot.fieldWarnings()
    val title = cropName ?: if (plot.crop != null) "作物" else "空地"
    val ready = plot.ready && (!plot.tea || hasShears)
    val trouble = plot.evil || plot.rotten || plot.withered || plot.bugs || plot.weeds
    val visual = when {
        harvested -> FarmGlyph.Harvest
        trouble -> FarmGlyph.Shield
        ready -> FarmGlyph.Harvest
        plot.crop != null -> if (plot.soil == "dry") FarmGlyph.Water else FarmGlyph.Seed
        plot.soil == "tilled" -> FarmGlyph.Seed
        else -> FarmGlyph.Tools
    }
    val tone = when {
        trouble -> colors.error
        harvested || ready -> colors.primary
        plot.soil == "dry" && plot.crop != null -> colors.tertiary
        else -> colors.secondary
    }
    val tileTone by animateColorAsState(
        if (harvested) colors.primaryContainer else look?.paper ?: colors.surface,
        tween(if (motion) 250 else 0), label = "field harvest color"
    )
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.heightIn(min = 112.dp).clip(shape).background(tileTone)
        .border(1.dp, tone.copy(alpha = if (ready || trouble || harvested) .74f else .25f), shape)
        .surfacePress(source, enabled = canAct)
        .clickable(source, LocalIndication.current, enabled = canAct, role = Role.Button) {
            haptic.givePulse(Pulse.Selection)
            onClick()
        }.semantics {
            stateDescription = (listOf(if (harvested) "已收获" else status) + warnings).joinToString(" · ")
            contentDescription = "${plot.zone.label} ${plot.number} 号地，$title"
        }.padding(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("#${plot.number}", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant)
            if (ready || trouble || harvested) Box(Modifier.size(6.dp).background(tone, RoundedCornerShape(50)))
        }
        Box(Modifier.fillMaxWidth().height(if (look?.plain == false) 54.dp else 40.dp).clip(RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
            if (look != null && !look.plain) {
                FarmPlotArt(plot, Modifier.fillMaxSize())
                if (trouble || harvested || plot.soil == "dry" && plot.crop != null) {
                    Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp)
                        .background(look.paper, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                        FarmActionIcon(visual, Modifier.size(16.dp), tint = tone)
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().background(colors.surfaceVariant))
                FarmActionIcon(visual, Modifier.size(28.dp), tint = colors.primary)
            }
            if (harvested && glyphMotion) {
                FarmActionIcon(FarmGlyph.Harvest, Modifier.size(34.dp).graphicsLayer {
                    val value = phase.value
                    alpha = (1f - value) * .90f
                    scaleX = 1f + .36f * value
                    scaleY = 1f + .36f * value
                    translationY = -12.dp.toPx() * value
                }, tint = Color(0xFFFFE49D))
            }
        }
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = colors.onSurface)
        Text(if (harvested) "已收获" else status, style = MaterialTheme.typography.labelSmall,
            color = tone, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (warnings.isNotEmpty()) {
            Text(warnings.joinToString(" · "), style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (plot.crop != null && !plot.ready && !plot.evil && !plot.rotten && !plot.withered) {
            val progress = (plot.progress.coerceIn(0, 100) / 100f)
            Box(Modifier.fillMaxWidth().height(4.dp).background(colors.surfaceVariant, RoundedCornerShape(4.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(tone, RoundedCornerShape(4.dp)))
            }
            plot.growingEstimate()?.let { readyAt ->
                Text(if (readyAt > now) farmClock(readyAt) else "预计已到 · 刷新确认",
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private data class FarmQuickTile(
    val glyph: FarmGlyph, val label: String, val detail: String,
    val enabled: Boolean, val action: () -> Unit,
)

/** Controls never disappear when no work is due. A disabled tool is explained
 * by actual current data, rather than attempting a pointless mutation. */
@Composable
internal fun FarmQuickToolsPanel(farm: FarmSnapshot, now: Long, canAct: Boolean,
    onMeal: () -> Unit, onWater: () -> Unit, onDebug: () -> Unit, onGrandpa: () -> Unit) {
    val water = remember(farm.state, farm.jail) { farm.quickCareAvailability(FarmQuickCare.Water) }
    val debug = remember(farm.state, farm.jail) { farm.quickCareAvailability(FarmQuickCare.Debug) }
    val mealCount = remember(farm, now / 15L) { farm.mealChoices(now).size }
    val grandpaReady = farm.state.grandpaDay != farm.world.day
    val tools = listOf(
        FarmQuickTile(FarmGlyph.Water, "一键浇水", water.detail, water.available, onWater),
        FarmQuickTile(FarmGlyph.Shield, "一键除虫", debug.detail, debug.available, onDebug),
        FarmQuickTile(FarmGlyph.Workshop, "料理与体力", if (mealCount > 0) "$mealCount 种料理可用" else "暂无料理 · 可查看加成", true, onMeal),
        FarmQuickTile(FarmGlyph.Care, "找爷爷", if (grandpaReady) "今天还没拜访" else "今日已拜访", grandpaReady, onGrandpa),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 260.dp || LocalDensity.current.fontScale >= 1.45f) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            tools.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { tool ->
                        val active = canAct && tool.enabled
                        val source = remember(tool.label) { MutableInteractionSource() }
                        val haptic = LocalHapticFeedback.current
                        val detail = if (!canAct) "账本同步完成后可用" else tool.detail
                        FarmGamePanel(Modifier.weight(1f).heightIn(min = 64.dp)
                            .semantics { stateDescription = detail }
                            .surfacePress(source, active)
                            .clickable(source, LocalIndication.current, enabled = active, role = Role.Button) {
                                haptic.givePulse(Pulse.Selection)
                                tool.action()
                            }) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FarmActionIcon(tool.glyph, Modifier.size(19.dp), tint = if (active)
                                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(tool.label, style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface)
                                }
                                Text(detail, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmResourceHud(farm: FarmSnapshot, ripe: Int) {
    val colors = MaterialTheme.colorScheme
    val look = LocalFarmGameLook.current
    val values = listOf(
        Triple(FarmGlyph.Market, "金币", farm.state.coins.toString()),
        Triple(FarmGlyph.Care, "体力", "${farm.stamina}/24"),
        Triple(FarmGlyph.Harvest, "待收", "$ripe 块"),
        Triple(FarmGlyph.Neighbors, "友谊点", farm.state.friendshipPoints.toString())
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = farmResourceColumns(maxWidth.value, LocalDensity.current.fontScale)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            values.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { (glyph, label, value) ->
                        val shape = RoundedCornerShape(7.dp)
                        Row(Modifier.weight(1f).background(look?.board ?: colors.surfaceVariant, shape)
                            .border(1.dp, look?.rim ?: colors.outlineVariant, shape).padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FarmActionIcon(glyph, Modifier.size(18.dp), tint = colors.primary)
                            Column(Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                Text(value, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmLandTabs(zone: FarmZone, onSelect: (FarmZone) -> Unit) {
    val glyphs = listOf(FarmGlyph.Seed, FarmGlyph.Shield, FarmGlyph.Orchard)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = LocalDensity.current.fontScale < 1.4f && maxWidth >= 290.dp
        if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FarmZone.entries.forEach { FarmLandTile(it, glyphs[it.ordinal], zone == it, { onSelect(it) }, Modifier.weight(1f)) }
        } else Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            FarmZone.entries.forEach { FarmLandTile(it, glyphs[it.ordinal], zone == it, { onSelect(it) }, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun FarmLandTile(zone: FarmZone, glyph: FarmGlyph, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    FarmSelectableTile(selected, true, onClick, modifier.heightIn(min = 48.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            FarmActionIcon(glyph, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(zone.label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FarmActionDeck(enabled: Boolean, ripe: Int, onHarvest: () -> Unit, onBarn: () -> Unit, onMarket: () -> Unit, onMap: () -> Unit) {
    val look = LocalFarmGameLook.current
    Surface(color = look?.paper ?: MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, look?.rim ?: MaterialTheme.colorScheme.outlineVariant)) {
        FlowRow(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Button(onClick = onHarvest, enabled = enabled && ripe > 0) { FarmActionLabel(FarmGlyph.Harvest, "一键收获") }
            FilledTonalButton(onClick = onBarn, enabled = enabled) { FarmActionLabel(FarmGlyph.Barn, "仓库与出售") }
            TextButton(onClick = onMarket, enabled = enabled) { FarmActionLabel(FarmGlyph.Market, "集市") }
            TextButton(onClick = onMap, enabled = enabled) { FarmActionLabel(FarmGlyph.Neighbors, "地点") }
        }
    }
}

internal enum class FarmModule(val label: String, val hint: String, val icon: FarmGlyph) {
    Orchard("果园", "种树、修枝、摘果", FarmGlyph.Orchard),
    Scratch("丰收刮刮乐", "菜园福签 · 查看今日额度", FarmGlyph.Prize),
    River("河湾", "钓鱼、补饵、鱼谱", FarmGlyph.Fish),
    Neighbors("邻居菜地", "串门、帮忙、采摘", FarmGlyph.Neighbors),
    Workshop("工坊与订单", "料理、烘干、交单", FarmGlyph.Workshop),
    Bounty("订单悬赏", "发布、交付或撤回", FarmGlyph.Orders),
    Market("集市", "种子、道具、设施", FarmGlyph.Market),
    Calendar("农夫日历", "天气、推荐、种子礼包", FarmGlyph.Clock),
    Storage("冷藏与保鲜", "查看临期批次", FarmGlyph.Barn),
    Meals("料理与体力", "享用料理、查看加成", FarmGlyph.Workshop),
    Cooperative("合作社活动", "节庆捐赠与历届收藏", FarmGlyph.Prize),
    Commission("全服委托", "交货进度与结算", FarmGlyph.Orders),
    Ranks("榜单与勋章", "菜园排名与收藏", FarmGlyph.Prize),
    Estate("庄园账本", "储备、流水与藏品", FarmGlyph.Barn),
    Care("委托照料", "设权限、代收与代浇", FarmGlyph.Care),
    Exchange("邻里交换箱", "交换种子与加工品", FarmGlyph.Neighbors),
    Trader("流浪商人", "蓝袍旅商与旅行纪念戳", FarmGlyph.Market),
    Visitors("访客手记", "来客委托与云端纪念章", FarmGlyph.Care),
    Courtyard("我的庭院", "布置已收藏的装饰", FarmGlyph.Orchard),
    Analytics("经营报表", "净利润、库存估值与经营趋势", FarmGlyph.Barn),
    Preferences("菜园设置", "访客、提醒与防护", FarmGlyph.Settings)
}

/** A fixed sheet viewport and one LazyColumn: no animated content height,
 * wave translation, or fade mask on scrolling rows. This keeps sheet anchors
 * and touch targets stable even while the farm snapshot ticks. */
@Composable
internal fun FarmWorkspaceMap(busy: Boolean, onClose: () -> Unit, onSelect: (FarmModule) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val shortcuts = remember { listOf(FarmModule.Orchard, FarmModule.River, FarmModule.Neighbors, FarmModule.Market) }
    val entriesToShow = if (expanded) shortcuts + FarmModule.entries.filterNot(shortcuts::contains) else shortcuts
    val listState = rememberLazyListState()
    val height = farmMapBodyHeight(LocalConfiguration.current.screenHeightDp).dp
    val look = LocalFarmGameLook.current
    val background = look?.ground ?: MaterialTheme.colorScheme.background
    Column(Modifier.fillMaxWidth().height(height).background(background).navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FarmLocationHeading(FarmGlyph.Neighbors, "农场地图", "地点导航", Modifier.weight(1f))
            TextButton(onClick = onClose, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("关闭") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("共 ${entriesToShow.size} 个地点", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { expanded = !expanded }) {
                FarmActionLabel(FarmGlyph.Expand, if (expanded) "只看常用" else "全部地点", selected = expanded)
            }
        }
        LaunchedEffect(expanded) { if (!expanded) listState.scrollToItem(0) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val columns = when {
                fontScale >= 1.35f || maxWidth < 310.dp -> 1
                maxWidth >= 600.dp -> 3
                else -> 2
            }
            val rows = remember(entriesToShow, columns) { entriesToShow.chunked(columns) }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag("farm-location-list"),
                contentPadding = PaddingValues(top = 2.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(rows, key = { row -> row.first().name }) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        row.forEach { item ->
                            key(item) {
                                val source = remember(item) { MutableInteractionSource() }
                                val haptic = LocalHapticFeedback.current
                                FarmGamePanel(Modifier.weight(1f).heightIn(min = 78.dp)
                                    .surfacePress(source, !busy)
                                    .clickable(source, LocalIndication.current, enabled = !busy, role = Role.Button) {
                                        haptic.givePulse(Pulse.Selection)
                                        onSelect(item)
                                    }) {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        FarmLocationArt(item.icon, Modifier.size(42.dp))
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(item.label, style = MaterialTheme.typography.titleSmall)
                                            Text(item.hint, style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmWorkspaceSheet(module: FarmModule, farm: FarmSnapshot, ui: FarmUiState, vm: NativeFarmViewModel,
    careOwner: String?, onClose: () -> Unit, onWeb: () -> Unit, onBounty: () -> Unit) {
    GlassBottomSheet(onDismissRequest = { if (!ui.busy) onClose() }, emphasis = ModalGlassEmphasis.Reading) {
        Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FarmLocationHeading(module.icon, module.label, module.hint, Modifier.weight(1f))
                QuietActivityDots(ui.busy)
                TextButton(onClick = onWeb, enabled = !ui.busy) { FarmActionLabel(FarmGlyph.Web, "网页版 ↗") }
            }
            if (module != FarmModule.Orchard) FarmFeedback(ui.error, ui.message)
            when (module) {
                FarmModule.Orchard -> Column(Modifier.weight(1f, false).featheredVerticalScroll(rememberScrollState())) {
                    FarmOrchard(farm, ui.busy, vm.ownerId, vm::orchardAction, vm::harvestOrchard, ui.error)
                }
                FarmModule.Scratch -> Box(Modifier.weight(1f, false)) { ScratchPanel(vm.scratch) }
                FarmModule.River -> Box(Modifier.weight(1f, false)) { FarmRiver(farm, vm.farmApi, vm.farmChatApi, ui.busy, vm::runModuleAction) }
                FarmModule.Workshop -> Box(Modifier.weight(1f, false)) { FarmWorkshopPanel(farm, vm.farmApi, ui.busy, vm::runModuleAction, onBounty) }
                FarmModule.Bounty -> Box(Modifier.weight(1f, false)) { FarmBountyPanel(farm, vm, ui.busy) }
                FarmModule.Market -> Box(Modifier.weight(1f, false)) { FarmMarketPanel(farm, vm.farmApi, ui.busy, vm::runModuleAction) }
                FarmModule.Calendar -> Column(Modifier.weight(1f, false).featheredVerticalScroll(rememberScrollState())) {
                    FarmCalendarPanel(vm.farmApi, vm::refresh)
                    if (farm.forecast.size > 1) FarmGlassCard {
                        Text("明日天气：${farm.forecast[1].weather}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                FarmModule.Meals -> Box(Modifier.weight(1f, false)) { FarmMealsPanel(farm, ui.busy, vm::runModuleAction) }
                FarmModule.Storage -> Box(Modifier.weight(1f, false)) { FarmStorageCarePanel(farm, ui.busy, vm::runModuleAction) }
                FarmModule.Cooperative -> Box(Modifier.weight(1f, false)) { FarmCooperativePanel(farm, vm.farmApi, ui.busy, vm::runModuleAction) }
                FarmModule.Commission -> Column(Modifier.weight(1f, false).featheredVerticalScroll(rememberScrollState())) {
                    FarmCommissionPanel(farm, vm.farmApi, ui.busy, vm::runModuleAction)
                }
                FarmModule.Ranks -> Box(Modifier.weight(1f, false)) { FarmRankPanel(vm.farmApi, farm.badges) }
                FarmModule.Estate -> Box(Modifier.weight(1f, false)) { FarmEstatePanel(farm, ui.busy, vm::runModuleAction) }
                FarmModule.Exchange -> Box(Modifier.weight(1f, false)) { FarmExchangePanel(farm, vm.farmApi, ui.busy, vm::runModuleAction) }
                FarmModule.Preferences -> Column(Modifier.weight(1f, false).featheredVerticalScroll(rememberScrollState())) {
                    FarmPrefsPanel(farm.preferences, ui.busy, vm::runModuleAction)
                    Spacer(Modifier.height(8.dp))
                    FarmDefensePanel(farm, ui.busy, vm::runModuleAction)
                }
                FarmModule.Care -> Box(Modifier.weight(1f, false)) { FarmCare(farm, vm.farmApi, ui.busy, vm::runModuleAction, careOwner) }
                FarmModule.Trader -> Box(Modifier.weight(1f, false)) { FarmTraderPanel(farm, ui.busy, vm::runModuleAction, vm::refresh) }
                FarmModule.Visitors -> Box(Modifier.weight(1f, false)) { FarmVisitorPanel(vm.farmApi, vm.ownerId, { vm.ownerId }) }
                FarmModule.Courtyard -> Box(Modifier.weight(1f, false)) { FarmCourtyardPanel(farm, vm.farmApi, ui.busy, vm::runModuleAction) }
                FarmModule.Analytics -> Box(Modifier.weight(1f, false)) { FarmAnalyticsPanel(vm.farmApi, vm.ownerId, { vm.ownerId }) }
                FarmModule.Neighbors -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FarmPlotDetails(farm: FarmSnapshot, plot: FarmPlot, locked: Boolean, ui: FarmUiState, vm: NativeFarmViewModel) {
    var confirm by remember(plot.id) { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val actions = plot.actions(locked, "tea_shears" in farm.state.equipment)
    val supplies = farm.plotSupplies(plot, farm.nowSeconds())
    val shovel = plot.plantedAt != null && plot.crop != null && !plot.ready && !plot.evil && !plot.rotten && !plot.withered && !locked
    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).featheredVerticalScroll(rememberScrollState())
        .navigationBarsPadding().padding(start = 17.dp, end = 17.dp, bottom = 17.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        FarmLocationHeading(FarmGlyph.Seed, "${plot.zone.label} ${plot.number} · " + (farm.catalog[plot.crop]?.name ?: "空地"))
        Text((listOf(plot.fieldStatus("tea_shears" in farm.state.equipment)) + plot.fieldWarnings()).joinToString(" · "),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        plot.growingEstimate()?.let { Text("预计成熟：${farmClock(it)}（北京时间）", style = MaterialTheme.typography.bodySmall) }
        plot.expectedYield?.takeIf { plot.ready && it > 0 }?.let { Text("预计收获：$it 份", style = MaterialTheme.typography.bodySmall) }
        FarmFeedback(ui.error, ui.message)
        if (actions.isEmpty() && supplies.isEmpty() && !shovel) Text("这块地暂时没有要做的农务。")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            actions.forEach { act ->
                val glyph = when (act) {
                    FarmAction.Till, FarmAction.Weed, FarmAction.UpRoot -> FarmGlyph.Tools
                    FarmAction.Plant -> FarmGlyph.Seed
                    FarmAction.Water -> FarmGlyph.Water
                    FarmAction.Debug -> FarmGlyph.Shield
                    FarmAction.Harvest -> FarmGlyph.Harvest
                }
                FilledTonalButton(enabled = !ui.busy, onClick = { vm.action(plot, act) }) { FarmActionLabel(glyph, act.label) }
            }
        }
        if (supplies.isNotEmpty()) FarmGlassCard {
            Text("施肥与防护", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                supplies.forEach { choice ->
                    TextButton(onClick = { confirm = ("在此地使用 1 份${farmSupplyName(choice.id)}。") to { vm.applySupply(plot.id, choice) } },
                        enabled = !ui.busy) { Text("${farmSupplyName(choice.id)} ×${farm.state.barn.consumables[choice.id] ?: 0}") }
                }
            }
        }
        if (shovel) TextButton(onClick = { confirm = "铲除后不会退还种子，土地可直接再播种。" to { vm.shovel(plot) } },
            enabled = !ui.busy) { Text("铲除误种作物", color = MaterialTheme.colorScheme.error) }
    }
    confirm?.let { (text, action) -> FarmConfirmation("确认农务操作？", text, { confirm = null }, {
        confirm = null
        if (!ui.busy) action()
    }) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SowingDetails(farm: FarmSnapshot, sow: SowingState, ui: FarmUiState, vm: NativeFarmViewModel) {
    val choices = remember(farm.catalog, farm.state.barn.seeds, farm.shop, sow.zone) {
        farm.catalog.entries.asSequence().filter { (id, crop) ->
            !crop.orchard && crop.tea == (sow.zone == FarmZone.Tea) && ((farm.state.barn.seeds[id] ?: 0) > 0 || farm.shop[id]?.kind == "seed")
        }.sortedWith(compareByDescending<Map.Entry<String, FarmCrop>> { (farm.state.barn.seeds[it.key] ?: 0) > 0 }.thenBy { it.value.name }).toList()
    }
    val available = remember(farm, sow.zone) { farm.sowingPlots(sow.zone) }
    var sweeping by remember(sow.zone) { mutableStateOf(false) }
    val quote = sow.quote
    val selected = sow.seedId
    FeatheredLazyColumn(Modifier.fillMaxWidth().heightIn(max = 540.dp).navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "sowing-title") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val title = if (sow.batch) "${sow.zone.label} · 批量播种" else
                    "给 ${sow.zone.label} ${(sow.plotIds.firstOrNull() ?: sow.zone.start) - sow.zone.start + 1} 播种"
                FarmLocationHeading(FarmGlyph.Seed, title)
                if (sow.batch) {
                    FarmPlotSweep(available, sow.plotIds, !ui.busy, vm::setSowingPlots, vm::toggleSowingPlot,
                        onSweeping = { sweeping = it })
                }
                FarmFeedback(ui.error ?: sow.error, ui.message)
                if (sow.loading) Text("正在计算成熟时间和种子缺口…", style = MaterialTheme.typography.bodySmall)
                if (quote != null) {
                    Text(farm.catalog[selected]?.name.orEmpty(), style = MaterialTheme.typography.titleMedium)
                    Text("库存 ${quote.stock} · 需 ${sow.plotIds.size} 粒 · ${quote.season}季 ${quote.weather}")
                    quote.earliest?.let { earliest ->
                        val later = quote.latest?.takeIf { it > earliest }?.let { " 至 ${farmClock(it)}" }.orEmpty()
                        Text("预计成熟：${farmClock(earliest)}$later（北京时间）")
                    }
                    if (quote.offSeason > 0) Text("反季种植，成熟时间可能受影响。", style = MaterialTheme.typography.bodySmall)
                    if (quote.needsShears) Text("收获时需要茶剪。", style = MaterialTheme.typography.bodySmall)
                    if (quote.blocked.isNotBlank()) Text(quote.blocked, color = MaterialTheme.colorScheme.error)
                    else if (quote.missing == 0) Button(onClick = vm::plant, enabled = !ui.busy && !sweeping && !sow.loading) { Text("播种 ${sow.plotIds.size} 块") }
                    else if (selected != null && quote.buyRequest(sow.plotIds, selected) != null)
                        Button(onClick = vm::buy, enabled = !ui.busy && !sweeping && !sow.loading) { Text("补 ${quote.missing} 粒种子 · ${quote.cost} 金币") }
                } else if (!sow.loading && selected != null && sow.plotIds.isNotEmpty()) {
                    TextButton(enabled = !ui.busy && !sweeping, onClick = { vm.chooseSeed(selected) }) { Text("刷新种植预览") }
                }
                Text("选择种子", style = MaterialTheme.typography.titleSmall)
            }
        }
        if (choices.isEmpty()) item(key = "no-seeds") { Text("暂无适合这块地的种子。") }
        items(choices, key = { it.key }, contentType = { "seed" }) { (id, crop) ->
            FarmSelectableTile(id == selected, !ui.busy && !sweeping && sow.plotIds.isNotEmpty(), { vm.chooseSeed(id) },
                Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    FarmLocationArt(FarmGlyph.Seed, Modifier.size(34.dp))
                    Text(crop.name, Modifier.weight(1f))
                    Text("库存 ${farm.state.barn.seeds[id] ?: 0}")
                }
            }
        }
    }
}

@Composable
internal fun FarmSelectableTile(active: Boolean, enabled: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val theme = MaterialTheme.colorScheme
    val look = LocalFarmGameLook.current
    val base = if (look != null && !look.plain) look.paper else DeepTheme.extended.glassBackground
    val motion = rememberThemeMotionAllowed()
    val tone by animateColorAsState(
        if (active) lerp(base, theme.primary.copy(alpha = base.alpha), .20f) else base,
        animationSpec = tween(if (motion) 190 else 0), label = "farm-selection")
    val rim by animateColorAsState(if (active) theme.primary.copy(alpha = .82f) else look?.rim ?: Color.Transparent,
        animationSpec = tween(if (motion) 190 else 0), label = "farm-selection-rim")
    val source = remember { MutableInteractionSource() }
    val click = modifier.semantics { selected = active }.surfacePress(source, enabled)
        .clickable(source, LocalIndication.current, enabled, role = Role.Button, onClick = onClick)
    if (look?.plain == false) {
        val shape = RoundedCornerShape(9.dp)
        Box(click.clip(shape).background(tone).border(if (active) 2.dp else 1.dp, rim, shape), content = content)
    } else GlassBox(click, shape = DeepCorners.Control, backgroundColor = tone, borderColor = rim, content = content)
}

@Composable
private fun FarmFeedback(error: String?, message: String?) {
    val text = error ?: message ?: return
    Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
}

internal fun farmClock(seconds: Long): String = runCatching {
    Instant.ofEpochSecond(seconds).atZone(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
}.getOrDefault("暂不可估")

internal fun farmItemName(farm: FarmSnapshot, id: String): String {
    farm.catalog[id]?.let { return it.name }
    farm.recipes[id]?.let { return it.name }
    farm.orchard?.catalog?.get(id)?.let { return it.name }
    val suffix = id.substringAfterLast('_')
    val base = id.substringBeforeLast('_')
    return farm.catalog[base]?.let { crop ->
        crop.name + when (suffix) { "diamond" -> " · 钻石"; "gold" -> " · 金色"; else -> "" }
    } ?: farmSupplyName(id)
}

@Composable
private fun HarvestCount(count: Long, animate: Boolean) {
    val label = "仓库收成 $count"
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .52f)) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 4.dp).clearAndSetSemantics { contentDescription = label },
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val style = MaterialTheme.typography.labelLarge
            Text("仓库收成", style = style)
            AnimatedContent(targetState = count, transitionSpec = {
                if (animate && targetState > initialState) {
                    (slideInVertically(tween(270)) { it / 2 } + fadeIn(tween(230)) togetherWith
                        slideOutVertically(tween(210)) { -it / 2 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = true))
                } else androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            }, label = "harvest count") { value -> Text(value.toString(), style = style) }
        }
    }
}

