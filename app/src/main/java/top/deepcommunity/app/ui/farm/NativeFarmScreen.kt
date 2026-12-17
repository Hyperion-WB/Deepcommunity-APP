package top.deepcommunity.app.ui.farm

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
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.deepcommunity.app.data.model.*
import top.deepcommunity.app.ui.toolbox.ToolboxEmptyBox
import top.deepcommunity.app.ui.toolbox.ToolboxLoadingBox
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NativeFarmScreen(onBack: () -> Unit, onWeb: () -> Unit, vm: NativeFarmViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    val farm = ui.farm
    var zone by rememberSaveable { mutableStateOf(FarmZone.Outdoor) }
    var module by rememberSaveable { mutableStateOf<FarmModule?>(null) }
    var careOwner by rememberSaveable { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (vm.ui.value.farm?.river?.cast != null) vm.refresh() else vm.refreshIfStale()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    ToolboxPageScaffold(title = "社区菜园", subtitle = farm?.let { "${it.world.season}季 · ${it.world.weather}" },
        onBackClick = onBack, onRefreshClick = vm::refresh) {
        if (farm == null) {
            if (ui.busy || ui.error == null) ToolboxLoadingBox()
            else Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ui.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = vm::refresh) { Text("重试") }
                    TextButton(onClick = onWeb) { Text("打开网页版") }
                }
            }
        } else {
            val ripe = farm.state.plots.count { farm.state.unlocked(it) && it.ready && (!it.tea || "tea_shears" in farm.state.equipment) }
            val locked = farm.jail?.case != null
            val zoneWave = rememberContentWave(active = true, contentReady = true, key = zone)
            LazyColumn(modifier = Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "garden-summary") {
                    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("今日农务", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                QuietActivityDots(ui.busy)
                                TextButton(onClick = onWeb, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 4.dp)) {
                                    Text("网页版 ↗")
                                }
                            }
                            val summary = listOf("${farm.state.coins} 金币", "体力 ${farm.stamina}/24", "$ripe 块待收")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                summary.forEach { value ->
                                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .52f)) {
                                        Text(value, Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Button(onClick = vm::harvestAll, enabled = !ui.busy && ripe > 0) { Text("一键收获") }
                                FilledTonalButton(onClick = vm::openBarn, enabled = !ui.busy) { Text("仓库与出售") }
                                if ((farm.state.tools["watering_can_level"] ?: 0) >= 3 && farm.state.plots.any {
                                    farm.state.unlocked(it) && FarmAction.Water in it.actions(false, false)
                                }) TextButton(onClick = { vm.batchCare("water") }, enabled = !ui.busy) { Text("一键浇水") }
                                if ((farm.state.tools["sprayer_level"] ?: 0) >= 3 && farm.state.plots.any {
                                    farm.state.unlocked(it) && FarmAction.Debug in it.actions(false, false)
                                }) TextButton(onClick = { vm.batchCare("debug") }, enabled = !ui.busy) { Text("一键除虫") }
                                if (farm.state.grandpaDay != farm.world.day) {
                                    TextButton(onClick = vm::grandpa, enabled = !ui.busy) { Text("找爷爷") }
                                }
                            }
                            if (locked) Text("当前在小黑屋，部分农务暂不可用。", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (module == null && ui.selected == null && ui.sowing == null && ui.barnSale == null && (ui.error != null || ui.message != null)) item(key = "garden-feedback") {
                    FarmFeedback(ui.error, ui.message)
                }
                item(key = "workspaces") {
                    FarmWorkspaceGrid(ui.busy) { careOwner = null; module = it }
                }
                item(key = "zones") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlassTabs(FarmZone.entries.map(FarmZone::label), zone.ordinal, { zone = FarmZone.entries[it] })
                        val count = farm.sowingPlots(zone).size
                        Row(Modifier.fillMaxWidth().padding(start = 3.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("${zone.label} · $count 块可播", Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = { vm.beginBatchSowing(zone) }, enabled = !ui.busy && count > 0) {
                                Text("批量播种")
                            }
                        }
                    }
                }
                val visible = farm.state.plots.filter { it.zone == zone && farm.state.unlocked(it) }.sortedBy { it.id }
                itemsIndexed(visible, key = { _, plot -> plot.id }, contentType = { _, _ -> "farm-plot" }) { index, plot ->
                    val contact = remember(plot.id) { MutableInteractionSource() }
                    GlassBox(
                        modifier = Modifier.fillMaxWidth().animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = tween(190))
                            .contentWave(zoneWave, index).surfacePress(contact, enabled = !ui.busy)
                            .clickable(contact, LocalIndication.current, enabled = !ui.busy, role = Role.Button) { vm.select(plot.id) },
                        shape = DeepCorners.Card
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                    Text(plot.number.toString(), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(plot.crop?.let { farm.catalog[it]?.name ?: "作物" } ?: "空地", style = MaterialTheme.typography.titleMedium)
                                val status = when {
                                    plot.evil -> "邪恶植物"
                                    plot.rotten || plot.withered -> "需要清理"
                                    plot.ready && plot.tea && "tea_shears" !in farm.state.equipment -> "已成熟 · 需要茶剪"
                                    plot.ready -> "可收获"
                                    plot.crop == null && plot.soil == "tilled" -> "可播种"
                                    plot.crop == null -> "待翻土"
                                    else -> listOfNotNull("生长 ${plot.progress}%", "缺水".takeIf { plot.soil == "dry" },
                                        "有虫".takeIf { plot.bugs }, "有杂草".takeIf { plot.weeds }).joinToString(" · ")
                                }
                                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("查看 ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (visible.isEmpty()) item(key = "empty-zone") { ToolboxEmptyBox("这一区还未解锁") }
                item(key = "web-more") {
                    GlassBox(Modifier.fillMaxWidth().glyphClickable(onClick = onWeb), shape = DeepCorners.Card) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("在网页版打开菜园 ↗", style = MaterialTheme.typography.titleSmall)
                            Text("更多农务、完整导览和特殊活动仍可在网页使用。", style = MaterialTheme.typography.bodySmall)
                        }
                    }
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
}

private enum class FarmModule(val label: String, val hint: String, val icon: ImageVector) {
    Orchard("果园", "种树、修枝、摘果", Icons.Outlined.Park),
    River("河湾", "钓鱼、补饵、鱼谱", Icons.Outlined.Water),
    Neighbors("邻居菜地", "串门、帮忙、采摘", Icons.Outlined.PeopleOutline),
    Workshop("工坊与订单", "料理、烘干、交单", Icons.Outlined.OutdoorGrill),
    Bounty("订单悬赏", "发布、交付或撤回", Icons.Outlined.AssignmentTurnedIn),
    Market("集市", "种子、道具、设施", Icons.Outlined.Storefront),
    Calendar("农夫日历", "天气、推荐、种子礼包", Icons.Outlined.CalendarToday),
    Storage("冷藏与保鲜", "查看临期批次", Icons.Outlined.Inventory2),
    Cooperative("合作社活动", "节庆捐赠与历届收藏", Icons.Outlined.Celebration),
    Commission("全服委托", "交货进度与结算", Icons.Outlined.Assignment),
    Ranks("榜单与勋章", "菜园排名与收藏", Icons.Outlined.EmojiEvents),
    Estate("庄园账本", "储备、流水与藏品", Icons.Outlined.AccountBalance),
    Care("委托照料", "设权限、代收与代浇", Icons.Outlined.VolunteerActivism),
    Exchange("邻里交换箱", "交换种子与加工品", Icons.Outlined.SwapHoriz),
    Preferences("菜园设置", "访客、提醒与防护", Icons.Outlined.Tune)
}

@Composable
private fun FarmWorkspaceGrid(busy: Boolean, onSelect: (FarmModule) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val wave = rememberContentWave(true, true, key = expanded)
    val entriesToShow = if (expanded) FarmModule.entries else FarmModule.entries.take(4)
    Column(Modifier.animateContentSize(tween(225)), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("农场功能", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton({ expanded = !expanded }) { Text(if (expanded) "收起" else "更多农务") }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val columns = when {
                fontScale >= 1.35f || maxWidth < 310.dp -> 1
                maxWidth >= 600.dp -> 3
                else -> 2
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                entriesToShow.chunked(columns).forEachIndexed { row, entries ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        entries.forEachIndexed { index, item ->
                            val source = remember(item) { MutableInteractionSource() }
                            val haptic = LocalHapticFeedback.current
                            val glyph = rememberMicroIconPress(source, enabled = !busy)
                            GlassBox(Modifier.weight(1f).heightIn(min = 66.dp)
                                .contentWave(wave, row * columns + index).surfacePress(source, !busy)
                                .clickable(source, LocalIndication.current, enabled = !busy, role = Role.Button) {
                                    haptic.givePulse(Pulse.Selection)
                                    onSelect(item)
                                }, shape = DeepCorners.Card) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MicroIcon(item.icon, null, Modifier.size(22.dp), MaterialTheme.colorScheme.primary, glyph)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(item.label, style = MaterialTheme.typography.titleSmall)
                                        Text(item.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        repeat(columns - entries.size) { Spacer(Modifier.weight(1f)) }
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
                Text(module.label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                QuietActivityDots(ui.busy)
                TextButton(onClick = onWeb, enabled = !ui.busy) { Text("网页版 ↗") }
            }
            if (module != FarmModule.Orchard) FarmFeedback(ui.error, ui.message)
            when (module) {
                FarmModule.Orchard -> Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
                    FarmOrchard(farm, ui.busy, vm::orchardAction, vm::harvestOrchard, ui.error)
                }
                FarmModule.River -> Box(Modifier.weight(1f, false)) { FarmRiver(farm, vm.farmApi, vm.farmChatApi, ui.busy, vm::runModuleAction) }
                FarmModule.Workshop -> Box(Modifier.weight(1f, false)) { FarmWorkshopPanel(farm, vm.farmApi, ui.busy, vm::runModuleAction, onBounty) }
                FarmModule.Bounty -> Box(Modifier.weight(1f, false)) { FarmBountyPanel(farm, vm, ui.busy) }
                FarmModule.Market -> Box(Modifier.weight(1f, false)) { FarmMarketPanel(farm, ui.busy, vm::runModuleAction) }
                FarmModule.Calendar -> Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
                    FarmCalendarPanel(vm.farmApi, vm::refresh)
                    if (farm.forecast.size > 1) FarmGlassCard {
                        Text("明日天气：${farm.forecast[1].weather}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                FarmModule.Storage -> Box(Modifier.weight(1f, false)) { FarmStorageCarePanel(farm, ui.busy, vm::runModuleAction) }
                FarmModule.Cooperative -> Box(Modifier.weight(1f, false)) { FarmCooperativePanel(farm, vm.farmApi, ui.busy, vm::runModuleAction) }
                FarmModule.Commission -> Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
                    FarmCommissionPanel(farm, vm.farmApi, ui.busy, vm::runModuleAction)
                }
                FarmModule.Ranks -> Box(Modifier.weight(1f, false)) { FarmRankPanel(vm.farmApi, farm.badges) }
                FarmModule.Estate -> Box(Modifier.weight(1f, false)) { FarmEstatePanel(farm, ui.busy, vm::runModuleAction) }
                FarmModule.Exchange -> Box(Modifier.weight(1f, false)) { FarmExchangePanel(farm, vm.farmApi, ui.busy, vm::runModuleAction) }
                FarmModule.Preferences -> Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState())) {
                    FarmPrefsPanel(farm.preferences, ui.busy, vm::runModuleAction)
                    Spacer(Modifier.height(8.dp))
                    FarmDefensePanel(farm, ui.busy, vm::runModuleAction)
                }
                FarmModule.Care -> Box(Modifier.weight(1f, false)) { FarmCare(farm, vm.farmApi, ui.busy, vm::runModuleAction, careOwner) }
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
    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())
        .navigationBarsPadding().padding(start = 17.dp, end = 17.dp, bottom = 17.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("${plot.zone.label} ${plot.number} · " + (farm.catalog[plot.crop]?.name ?: "空地"),
            style = MaterialTheme.typography.titleLarge)
        FarmFeedback(ui.error, ui.message)
        if (actions.isEmpty() && supplies.isEmpty() && !shovel) Text("这块地暂时没有要做的农务。")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            actions.forEach { act -> FilledTonalButton(enabled = !ui.busy, onClick = { vm.action(plot, act) }) { Text(act.label) } }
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
    val quote = sow.quote
    val selected = sow.seedId
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 540.dp).navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "sowing-title") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val title = if (sow.batch) "${sow.zone.label} · 批量播种" else
                    "给 ${sow.zone.label} ${(sow.plotIds.firstOrNull() ?: sow.zone.start) - sow.zone.start + 1} 播种"
                Text(title, style = MaterialTheme.typography.titleLarge)
                if (sow.batch) {
                    val allIds = available.map(FarmPlot::id)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { vm.setSowingPlots(if (sow.plotIds == allIds) emptyList() else allIds) },
                            enabled = !ui.busy && allIds.isNotEmpty()) {
                            Text(if (sow.plotIds == allIds) "取消全选" else "全选可播地块")
                        }
                        Text("已选 ${sow.plotIds.size} 块", modifier = Modifier.padding(top = 12.dp))
                    }
                    if (available.isEmpty()) Text("本区没有已翻好的空地。")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        available.forEach { plot ->
                            FarmSelectableTile(plot.id in sow.plotIds, !ui.busy, { vm.toggleSowingPlot(plot.id) }) {
                                Text("${plot.number} 号", Modifier.padding(horizontal = 10.dp, vertical = 9.dp))
                            }
                        }
                    }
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
                    else if (quote.missing == 0) Button(onClick = vm::plant, enabled = !ui.busy && !sow.loading) { Text("播种 ${sow.plotIds.size} 块") }
                    else if (selected != null && quote.buyRequest(sow.plotIds, selected) != null)
                        Button(onClick = vm::buy, enabled = !ui.busy && !sow.loading) { Text("补 ${quote.missing} 粒种子 · ${quote.cost} 金币") }
                } else if (!sow.loading && selected != null && sow.plotIds.isNotEmpty()) {
                    TextButton(enabled = !ui.busy, onClick = { vm.chooseSeed(selected) }) { Text("刷新种植预览") }
                }
                Text("选择种子", style = MaterialTheme.typography.titleSmall)
            }
        }
        if (choices.isEmpty()) item(key = "no-seeds") { Text("暂无适合这块地的种子。") }
        items(choices, key = { it.key }, contentType = { "seed" }) { (id, crop) ->
            FarmSelectableTile(id == selected, !ui.busy && sow.plotIds.isNotEmpty(), { vm.chooseSeed(id) },
                Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(crop.name)
                    Text("库存 ${farm.state.barn.seeds[id] ?: 0}")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarnDetails(farm: FarmSnapshot, sale: BarnSaleState, ui: FarmUiState, vm: NativeFarmViewModel) {
    var selling by rememberSaveable { mutableStateOf(false) }
    val lots = remember(farm.storage) { farm.storage.saleableLots() }
    val selectedIds = remember(sale.selection) { sale.selection.mapTo(hashSetOf(), FarmSaleLine::lotId) }
    val busy = ui.busy || sale.loading
    Column(Modifier.fillMaxWidth().heightIn(max = 530.dp).navigationBarsPadding()
        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(if (selling) "仓库 · 批量出售" else "我的仓库", style = MaterialTheme.typography.titleLarge)
        FarmFeedback(ui.error, ui.message)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = !busy, onClick = {
                selling = !selling
                if (!selling) vm.setSaleLots(emptySet())
            }) { Text(if (selling) "查看库存" else "批量出售") }
            if (selling) {
                val allIds = remember(lots) { lots.mapTo(hashSetOf(), FarmStorageLot::id) }
                val allSelected = selectedIds.isNotEmpty() && selectedIds.size == minOf(allIds.size, 1000)
                TextButton(enabled = !busy && allIds.isNotEmpty(),
                    onClick = { vm.setSaleLots(if (allSelected) emptySet() else allIds) }) {
                    Text(if (allSelected) "清空选择" else if (allIds.size > 1000) "选前 1,000 批" else "全选可售")
                }
                TextButton(enabled = !busy, onClick = vm::refresh) { Text("刷新仓库") }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (selling) {
                if (lots.isEmpty()) item("no-sale-lots") { Text("没有可出售的批次，预留、绑定和变质的物品不会列出。") }
                items(lots, key = FarmStorageLot::id) { lot ->
                    val checked = lot.id in selectedIds
                    FarmSelectableTile(checked, !busy && (checked || selectedIds.size < 1000), { vm.toggleSaleLot(lot.id) },
                        Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = null, enabled = !busy, modifier = Modifier.padding(10.dp))
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(farmItemName(farm, lot.item))
                                lot.expiresAt?.let { Text("${farmClock(it)} 到期（北京时间）" + if (lot.preserved) " · 保鲜" else "",
                                    style = MaterialTheme.typography.bodySmall) }
                            }
                            Text("×${lot.count}", Modifier.padding(start = 8.dp))
                        }
                    }
                }
            } else {
                val barn = farm.state.barn
                listOf("种子" to barn.seeds, "收成" to barn.harvested, "加工品" to barn.processed, "道具" to barn.consumables)
                    .forEach { (label, values) ->
                        val entries = values.filterValues { it > 0 }.entries.toList()
                        item(key = label) { Text(label, style = MaterialTheme.typography.titleSmall) }
                        if (entries.isEmpty()) item(key = "$label-empty") { Text("暂无", style = MaterialTheme.typography.bodySmall) }
                        items(entries, key = { label + it.key }) { (key, amount) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(farmItemName(farm, key), Modifier.weight(1f))
                                Text("×$amount")
                            }
                        }
                    }
            }
        }
        if (selling && sale.selection.isNotEmpty()) {
            Text("已选 ${sale.selection.size} 批 · ${sale.selection.sumOf { it.amount.toLong() }} 份")
            val quote = sale.quote
            if (quote == null) {
                Button(onClick = vm::previewSale, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (sale.loading) "正在估价…" else "查看批量报价")
                }
            } else {
                Text("总价 ${quote.gross} 金币 · 预计到账 ${quote.wallet} 金币")
                if (quote.tax > 0 || quote.reserve > 0 || quote.discount > 0)
                    Text("税费 ${quote.tax} · 储备 ${quote.reserve} · 保鲜扣减 ${quote.discount}", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::sell, enabled = !busy && quote.gross > 0) { Text("确认出售") }
                    TextButton(onClick = vm::cancelSaleQuote, enabled = !busy) { Text("取消报价") }
                }
            }
        }
    }
}

@Composable
private fun FarmSelectableTile(active: Boolean, enabled: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val theme = MaterialTheme.colorScheme
    val base = DeepTheme.extended.glassBackground
    val tone by animateColorAsState(
        if (active) lerp(base, theme.primary.copy(alpha = base.alpha), .20f) else base,
        animationSpec = tween(190), label = "farm-selection")
    val border by animateColorAsState(if (active) theme.primary.copy(alpha = .48f) else Color.Transparent,
        animationSpec = tween(190), label = "farm-selection-rim")
    val source = remember { MutableInteractionSource() }
    GlassBox(modifier.semantics { selected = active }.surfacePress(source, enabled)
        .clickable(source, LocalIndication.current, enabled, role = Role.Button, onClick = onClick),
        shape = DeepCorners.Control, backgroundColor = tone, borderColor = border, content = content)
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
