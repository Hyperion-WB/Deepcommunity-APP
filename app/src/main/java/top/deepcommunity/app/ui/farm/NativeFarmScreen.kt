package top.deepcommunity.app.ui.farm

import top.deepcommunity.app.core.designsystem.component.GlyphFilledTonalButton as FilledTonalButton
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import top.deepcommunity.app.core.designsystem.component.GlassProgress
import androidx.compose.animation.core.tween
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.contentWave
import top.deepcommunity.app.core.designsystem.component.rememberContentWave
import top.deepcommunity.app.core.designsystem.component.surfacePress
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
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
    var showBarn by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshIfStale() }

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
            if (ui.busy) GlassProgress(Modifier.fillMaxWidth())
            LazyColumn(modifier = Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "garden-summary") {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("今天的菜地", style = MaterialTheme.typography.titleLarge)
                            Text("${farm.state.coins} 金币  ·  体力 ${farm.stamina}/24  ·  ${ripe} 块待收",
                                style = MaterialTheme.typography.bodyMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = vm::harvestAll, enabled = !ui.busy && ripe > 0) { Text("一键收获") }
                                FilledTonalButton(onClick = { showBarn = true }, enabled = !ui.busy) { Text("查看仓库") }
                                if (farm.state.grandpaDay != farm.world.day) TextButton(onClick = vm::grandpa, enabled = !ui.busy) { Text("找爷爷聊天") }
                            }
                            if (locked) Text("当前在小黑屋，部分菜园操作暂不可用。", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (ui.selected == null && (ui.error != null || ui.message != null)) item(key = "garden-feedback") {
                    FarmFeedback(ui.error, ui.message)
                }
                item(key = "zones") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FarmZone.entries.forEach { type ->
                            FilterChip(selected = zone == type, onClick = { zone = type }, label = { Text(type.label) })
                        }
                    }
                }
                val visible = farm.state.plots.filter { it.zone == zone && farm.state.unlocked(it) }.sortedBy { it.id }
                itemsIndexed(visible, key = { _, plot -> plot.id }, contentType = { _, _ -> "farm-plot" }) { index, plot ->
                    val contact = remember(plot.id) { MutableInteractionSource() }
                    Surface(onClick = { vm.select(plot.id) }, enabled = !ui.busy,
                        interactionSource = contact,
                        modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = tween(190))
                            .contentWave(zoneWave, index).surfacePress(contact, enabled = !ui.busy),
                        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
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
                    Surface(onClick = onWeb, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("串门、河湾与其他农务 ›", style = MaterialTheme.typography.titleSmall)
                            Text("需要这些功能时打开站内网页版", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            val plot = farm.state.plots.firstOrNull { it.id == ui.selected }
            if (plot != null) GlassBottomSheet(onDismissRequest = vm::closePlot) {
                val sow = ui.sowing
                if (sow == null) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${plot.zone.label} ${plot.number} · " + (farm.catalog[plot.crop]?.name ?: "空地"),
                            style = MaterialTheme.typography.titleLarge)
                        FarmFeedback(ui.error, ui.message)
                        val actions = plot.actions(locked, "tea_shears" in farm.state.equipment)
                        if (actions.isEmpty()) Text("这块地暂时没有要做的农务。", style = MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            actions.forEach { action -> FilledTonalButton(enabled = !ui.busy, onClick = { vm.action(plot, action) }) { Text(action.label) } }
                        }
                    }
                } else {
                    SowingDetails(farm, plot, sow, ui, vm)
                }
            }

            if (showBarn) GlassBottomSheet(onDismissRequest = { showBarn = false }) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp)) {
                    Text("我的仓库", style = MaterialTheme.typography.titleLarge)
                    val barn = farm.state.barn
                    LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("种子" to barn.seeds, "收成" to barn.harvested, "加工品" to barn.processed, "道具" to barn.consumables)
                            .forEach { (label, values) ->
                                val entries = values.filterValues { it > 0 }.entries.toList()
                                item(key = label) { Text(label, style = MaterialTheme.typography.titleSmall) }
                                if (entries.isEmpty()) item(key = label + "-empty") { Text("暂无", style = MaterialTheme.typography.bodySmall) }
                                else items(entries, key = { label + it.key }) { (key, amount) ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(farmItemName(farm, key), Modifier.weight(1f))
                                        Text("×$amount")
                                    }
                                }
                            }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SowingDetails(farm: FarmSnapshot, plot: FarmPlot, sow: SowingState, ui: FarmUiState, vm: NativeFarmViewModel) {
    val choices = remember(farm.catalog, farm.state.barn.seeds, farm.shop, plot.tea) {
        farm.catalog.entries.asSequence().filter { (id, crop) ->
            !crop.orchard && crop.tea == plot.tea && ((farm.state.barn.seeds[id] ?: 0) > 0 || farm.shop[id]?.kind == "seed")
        }.sortedWith(compareByDescending<Map.Entry<String, FarmCrop>> { (farm.state.barn.seeds[it.key] ?: 0) > 0 }.thenBy { it.value.name }).toList()
    }
    val quote = sow.quote
    val selected = sow.seedId
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 540.dp).navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "sowing-title") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("给 ${plot.zone.label} ${plot.number} 播种", style = MaterialTheme.typography.titleLarge)
                FarmFeedback(ui.error ?: sow.error, ui.message)
                if (sow.loading) GlassProgress(Modifier.fillMaxWidth())
                if (quote != null) {
                    Text(farm.catalog[selected]?.name.orEmpty(), style = MaterialTheme.typography.titleMedium)
                    Text("库存 ${quote.stock} · ${quote.season}季 ${quote.weather}")
                    quote.earliest?.let { Text("预计成熟：${farmClock(it)}（北京时间）") }
                    if (quote.offSeason > 0) Text("反季种植，成熟时间可能受影响。", style = MaterialTheme.typography.bodySmall)
                    if (quote.needsShears) Text("收获时需要茶剪。", style = MaterialTheme.typography.bodySmall)
                    if (quote.blocked.isNotBlank()) Text(quote.blocked, color = MaterialTheme.colorScheme.error)
                    else if (quote.missing == 0) Button(onClick = vm::plant, enabled = !ui.busy && !sow.loading) { Text("播种") }
                    else if (selected != null && quote.buyRequest(plot.id, selected) != null)
                        Button(onClick = vm::buy, enabled = !ui.busy && !sow.loading) { Text("买 1 粒 · ${quote.cost} 金币") }
                } else if (!sow.loading && selected != null) {
                    TextButton(enabled = !ui.busy, onClick = { vm.chooseSeed(selected) }) { Text("刷新种植预览") }
                }
                Text("选择种子", style = MaterialTheme.typography.titleSmall)
            }
        }
        if (choices.isEmpty()) item(key = "no-seeds") { Text("暂无适合这块地的种子。") }
        items(choices, key = { it.key }, contentType = { "seed" }) { (id, crop) ->
            Surface(onClick = { vm.chooseSeed(id) }, enabled = !ui.busy,
                shape = RoundedCornerShape(14.dp), color = if (id == selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(crop.name)
                    Text("库存 ${farm.state.barn.seeds[id] ?: 0}")
                }
            }
        }
    }
}

@Composable
private fun FarmFeedback(error: String?, message: String?) {
    val text = error ?: message ?: return
    Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
}

private fun farmClock(seconds: Long): String = runCatching {
    Instant.ofEpochSecond(seconds).atZone(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
}.getOrDefault("暂不可估")

private fun farmItemName(farm: FarmSnapshot, id: String): String {
    farm.catalog[id]?.let { return it.name }
    farm.recipes[id]?.let { return it.name }
    val suffix = id.substringAfterLast('_')
    val base = id.substringBeforeLast('_')
    return farm.catalog[base]?.let { crop ->
        crop.name + when (suffix) { "diamond" -> " · 钻石"; "gold" -> " · 金色"; else -> "" }
    } ?: mapOf("compost" to "有机堆肥", "chili_trap" to "辣椒陷阱", "purifier" to "净化剂")[id] ?: id
}
