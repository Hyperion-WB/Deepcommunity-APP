package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.model.*

private data class OrchardPending(val request: FarmOrchardRequest, val description: String,
    val snapshot: FarmSnapshot, val owner: String?)

@Composable
internal fun FarmOrchard(farm: FarmSnapshot, busy: Boolean, ownerId: String?,
    onAction: (FarmOrchardRequest, FarmSnapshot, String?) -> Unit,
    onHarvestAll: () -> Unit, error: String? = null) {
    val orchard = farm.orchard
    if (orchard == null) {
        Text("服务器暂未返回果园数据，可以从网页版入口查看。", Modifier.padding(16.dp))
        return
    }
    val plots = orchard.plots.take(8)
    val wave = rememberContentWave(active = true, contentReady = plots.isNotEmpty(), key = "orchard")
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    var pending by remember { mutableStateOf<OrchardPending?>(null) }
    var confirmationNotice by remember { mutableStateOf<String?>(null) }
    val latestFarm by rememberUpdatedState(farm)
    val latestOwner by rememberUpdatedState(ownerId)
    val latestBusy by rememberUpdatedState(busy)
    val colors = MaterialTheme.colorScheme
    val fruit = plots.sumOf { it?.ready?.coerceAtLeast(0) ?: 0 }
    val restricted = farm.jail?.case != null
    fun confirm(request: FarmOrchardRequest, description: String) {
        if (busy || pending != null || ownerId == null || !farm.validOrchardRequest(request)) return
        confirmationNotice = null
        pending = OrchardPending(request, description, farm, ownerId)
    }
    val index = selected?.takeIf { it in plots.indices }
    val tree = index?.let(plots::get)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("果园", style = MaterialTheme.typography.titleLarge)
        if (!error.isNullOrBlank()) Text(error, color = colors.error)
        confirmationNotice?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall) }
        if (index == null) {
            Text("${plots.count { it != null }} / ${plots.size} 株 · $fruit 份待摘")
            DeepButton("全园采摘", onHarvestAll, enabled = fruit > 0 && !busy,
                leadingIcon = { FarmActionIcon(FarmGlyph.Harvest) })
            plots.forEachIndexed { i, entry ->
                key(i) {
                    GlassBox(Modifier.fillMaxWidth().contentWave(wave, i)
                        .glyphClickable(enabled = !busy) { selected = i }) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${i + 1}", color = colors.primary, style = MaterialTheme.typography.titleMedium)
                            Column(Modifier.weight(1f)) {
                                Text(entry?.let { orchard.catalog[it.species]?.name ?: "果树" } ?: "空树位")
                                Text(entry?.orchardSummary() ?: "可种树苗", style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant)
                            }
                            Text(if (entry == null) "种植 ›" else "照料 ›", color = colors.primary)
                        }
                    }
                }
            }
        } else {
            GlassPillAction({ selected = null }, !busy, false, true) { Text("返回树位") }
            Text("${index + 1} 号树位 · " + (tree?.let { orchard.catalog[it.species]?.name ?: "果树" } ?: "种植树苗"),
                style = MaterialTheme.typography.titleMedium)
            if (tree == null) {
                if (restricted) Text("当前不可种植。")
                orchard.catalog.entries.sortedBy { it.value.price }.forEach { (species, spec) ->
                    GlassBox(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(spec.name)
                                Text(spec.harvest + "季结果" + spec.firstHarvestIn?.let { " · 首摘约 $it 天后" }.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            GlassPillAction({ confirm(FarmOrchardRequest(index, "plant", species = species),
                                "种下${spec.name}，花费 ${spec.price} 金币。") },
                                !busy && !restricted && spec.price <= farm.state.coins, false, true) {
                                FarmActionLabel(FarmGlyph.Seed, "${spec.price} 金币")
                            }
                        }
                    }
                }
            } else {
                Text(tree.orchardSummary())
                tree.harvestDaysLeft?.let { Text("采摘季还剩 $it 天") }
                if (tree.prunedNextYear) Text("已为来年修枝")
                if (tree.ready > 0) DeepButton("采摘 ${tree.ready} 份", { onAction(FarmOrchardRequest(index, "harvest"), farm, ownerId) }, enabled = !busy,
                    leadingIcon = { FarmActionIcon(FarmGlyph.Harvest) })
                if (tree.canPrune) DeepButton("修枝 · 来年每批多 1 份", { onAction(FarmOrchardRequest(index, "prune"), farm, ownerId) },
                    enabled = !busy, isPrimary = false, leadingIcon = { FarmActionIcon(FarmGlyph.Tools) })
                tree.feeding?.active?.let { Text("本年已用 ${farmSupplyName(it)}") }
                tree.feeding?.choices.orEmpty().distinct().forEach { id ->
                    val stock = farm.state.barn.consumables
                    val order = tree.feedingOrder(index, id, stock, restricted)
                    DeepButton("${farmSupplyName(id)} · 库存 ${stock[id] ?: 0}", { order?.let {
                        confirm(it, "对这棵树使用 1 份${farmSupplyName(id)}。") } },
                        enabled = !busy && order != null, isPrimary = false, leadingIcon = { FarmActionIcon(FarmGlyph.Care) })
                }
                GlassPillAction({ confirm(FarmOrchardRequest(index, "remove"),
                    "移除后不会退还树苗费用，树上的果实也会消失。") }, !busy, false, true) {
                    Text("移除果树", color = colors.error)
                }
            }
        }
    }
    pending?.let { operation ->
        FarmConfirmation("确认果园操作", operation.description, { pending = null }, {
            pending = null
            if (latestBusy || selected != operation.request.plotId ||
                !latestFarm.matchesOrchardConfirmation(operation.snapshot, operation.owner, latestOwner, operation.request)) {
                confirmationNotice = "果树、库存或账户状态已更新，请重新确认后操作。"
            } else onAction(operation.request, operation.snapshot, operation.owner)
        })
    }
}

private fun FarmTree.orchardSummary(): String {
    if (ready > 0) return "$ready 份已成熟"
    if (stage == "sapling" && growDays != null) return "树苗 · $growDays 天成树"
    val label = when (stage) {
        "flower" -> "开花"; "fruit" -> "挂果"; "harvest" -> "结果季"; "dormant" -> "休眠"
        "evergreen" -> "常青"; "leaf" -> "长叶"; else -> "生长中"
    }
    return nextHarvestIn?.let { "$label · $it 天后可摘" } ?: label
}
