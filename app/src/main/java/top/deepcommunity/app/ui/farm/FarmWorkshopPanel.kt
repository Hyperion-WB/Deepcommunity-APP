package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.*

@Serializable data class FarmJob(@SerialName("recipe_id") val recipeId: String, val name: String,
    @SerialName("finish_at") val finishAt: Long, val count: Int = 1, val stars: Int = 0)
@Serializable data class FarmDailyOrder(val title: String = "农务订单", @SerialName("crop_id") val cropId: String,
    val amount: Int, val reward: Int, val done: Boolean = false)
@Serializable data class FarmRecipeValue(val raw: Int, val sale: Int, val net: Int)
@Serializable data class FarmCraft(@SerialName("recipe_id") val recipeId: String, val earliest: Boolean = true,
    @SerialName("allow_rare") val allowRare: Boolean = false)
@Serializable data class FarmClaim(@SerialName("slot_id") val slotId: Int, val station: String)
@Serializable data class FarmOrderRequest(@SerialName("order_id") val orderId: Int, val day: Int, val round: Int,
    val earliest: Boolean = true, @SerialName("allow_rare") val allowRare: Boolean = false)

private val stationKeys = listOf("cooking", "drying", "mill")
private val workshopTabs = listOf("料理", "烘干", "研磨", "订单")
private data class FarmWorkConfirm(val title: String, val text: String, val action: suspend FarmApi.() -> Response<FarmSnapshot>)

internal fun FarmState.nativeWorkSlots(station: String): List<FarmJob?> = when (station) {
    "cooking" -> workshopSlots
    "drying" -> if ("drying_rack" in equipment) stations[station] ?: List(3) { null } else emptyList()
    "mill" -> if ("mill" in equipment) stations[station] ?: listOf(null) else emptyList()
    else -> emptyList()
}
internal fun FarmSnapshot.normalIngredientUnits(id: String, now: Long, reservedKey: String? = null): Long =
    storage.asSequence().filter { lot ->
        ((lot.kind == "harvested" && lot.item == id + "_normal") || (lot.kind == "processed" && lot.item == id)) &&
            !lot.giant && lot.count > 0 && (lot.reserved.isNullOrEmpty() || lot.reserved == reservedKey) &&
            (lot.freshness == null || lot.freshness > 0.0) && (lot.expiresAt == null || lot.expiresAt > now)
    }.sumOf { it.count.toLong() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FarmWorkshopPanel(farm: FarmSnapshot, api: FarmApi, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit, onBounty: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<FarmWorkConfirm?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var readyOnly by rememberSaveable { mutableStateOf(false) }
    val station = stationKeys.getOrNull(tab)
    val slots = station?.let(farm.state::nativeWorkSlots).orEmpty()
    val expiries = remember(farm.storage) { farm.storage.mapNotNull { it.expiresAt }.distinct().sorted() }
    // Stock still expires while the workshop is open, even with no running job.
    val hasRunningJobs = stationKeys.any { key -> farm.state.nativeWorkSlots(key).any { it != null } }
    val now = rememberFarmClock(farm, hasRunningJobs || (expiries.lastOrNull() ?: 0L) > farm.nowSeconds())
    val expiryGeneration = expiries.expiryGeneration(now)
    val stock = remember(farm.storage, expiryGeneration) { farm.storage.normalCraftStock(now) }
    val ready = stationKeys.sumOf { s -> farm.state.nativeWorkSlots(s).count { it != null && it.finishAt <= now } }
    var retry by remember(station) { mutableIntStateOf(0) }
    val stationValues = remember(farm.world.day) { mutableStateMapOf<String, Map<String, FarmRecipeValue>>() }
    val values = station?.let { stationValues[it] }
    var quoteError by remember(station, farm.world.day) { mutableStateOf(false) }
    LaunchedEffect(station, retry, farm.world.day) {
        if (station != null) {
            quoteError = false
            try { stationValues[station] = farmBody(api.workshopValues(station)) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { quoteError = true }
        }
    }
    val recipes = remember(farm.recipes, station) {
        farm.recipes.entries.filter { it.value.station == station }.sortedBy { it.value.experience }
    }
    val freeSlot = slots.any { it == null }
    val orchardIds = remember(farm.catalog) { farm.catalog.filterValues { it.orchard }.keys }
    val matched = remember(recipes, query, farm.recipes, orchardIds) {
        recipes.filter { it.value.matchesCraftSearch(query, farm.recipes, orchardIds) }
    }
    val available = remember(matched, farm.state.cookingExp, freeSlot, stock) {
        matched.filter { it.value.canCraftNow(farm.state.cookingExp, freeSlot, stock) }.mapTo(hashSetOf()) { it.key }
    }
    val visible = remember(matched, readyOnly, available) {
        if (readyOnly) matched.filter { it.key in available } else matched
    }
    val wave = rememberContentWave(true, true, key = tab)
    fun name(id: String) = farm.catalog[id]?.name ?: farm.recipes[id]?.name ?: id
    Column(Modifier.fillMaxWidth().heightIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FarmGameTabs(workshopTabs, tab, { tab = it },
            farmGlyphs = listOf(FarmGlyph.Workshop, FarmGlyph.Workshop, FarmGlyph.Workshop, FarmGlyph.Orders))
        if (tab == 3) GlyphTextButton(onClick = onBounty, enabled = !busy) { FarmActionLabel(FarmGlyph.Prize, "查看订单悬赏") }
        key(tab) {
            FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false),
                verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                if (station != null) {
                    item("recipe-filter") { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(value = query, onValueChange = { query = it.take(80) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            shape = MaterialTheme.shapes.medium, label = { Text("搜索配方") })
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.Center) {
                            GlassChoicePill(selected = readyOnly, emphasized = readyOnly, onClick = { readyOnly = !readyOnly }, compact = true) {
                                Text("只看可制作 · ${available.size}")
                            }
                            if (query.isNotBlank()) GlyphTextButton({ query = "" }) { Text("清空搜索") }
                            Text("显示 ${visible.size}/${matched.size}", style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(vertical = 10.dp))
                        }
                    } }
                    item("station") { FarmGlassCard {
                        FarmInventoryLabel(FarmGlyph.Workshop, "${workshopTabs[tab]}设备", if (slots.isEmpty()) "尚未购置，可到集市查看。" else "空槽 ${slots.count { it == null }}/${slots.size} · 厨艺 ${farm.state.cookingExp}")
                        if (ready > 0) GlyphButton({ submit { workshopClaimAll() } }, enabled = !busy) { FarmActionLabel(FarmGlyph.Basket, "领取全部 · $ready 批") }
                    } }
                    itemsIndexed(slots, key = { i, _ -> "slot:$i" }) { i, job ->
                        FarmGlassCard(Modifier.contentWave(wave, i)) {
                            FarmInventoryLabel(if (job != null && job.finishAt <= now) FarmGlyph.Basket else FarmGlyph.Workshop,
                                if (job == null) "${i + 1} 号槽 · 空闲" else "${i + 1} 号槽 · ${job.name} ×${job.count}",
                                if (job == null) "准备加工" else if (job.finishAt > now) "约 ${(job.finishAt - now + 59) / 60} 分钟后完成" else "加工完成")
                            if (job != null && job.finishAt <= now) {
                                GlyphTextButton({ submit { workshopClaim(FarmClaim(i, station)) } }, enabled = !busy) { FarmActionLabel(FarmGlyph.Basket, "领取成品") }
                            }
                        }
                    }
                    item("heading") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("配方 · 优先用临期普通材料", Modifier.weight(1f))
                            if (quoteError) GlyphTextButton({ retry++ }) { FarmActionLabel(FarmGlyph.Refresh, "重试估价") }
                            else QuietActivityDots(values == null)
                        }
                    }
                    if (visible.isEmpty()) item("empty-recipes") {
                        FarmGlassCard {
                            Text(when {
                                matched.isEmpty() -> if (query.isNotBlank()) "没有找到匹配的配方。" else "这个设备暂无配方。"
                                slots.isEmpty() -> "尚未购置设备，暂时不能制作。"
                                !freeSlot -> "槽位都在使用；领取成品后可腾出槽位。"
                                else -> "普通材料不足，或熟练度尚未达标。"
                            })
                            if (readyOnly) GlyphTextButton({ readyOnly = false }) { Text("查看全部配方") }
                        }
                    }
                    items(visible, key = { it.key }) { (id, recipe) ->
                        val can = id in available
                        FarmGlassCard {
                            FarmInventoryLabel(FarmGlyph.Workshop, "${recipe.name} ×${recipe.count}", "${recipe.minutes} 分钟")
                            Text(recipe.ingredients.entries.joinToString("、") { (item, n) -> "${name(item)} ${stock[item] ?: 0L}/$n" })
                            values?.get(id)?.let { Text("材料估值 ${it.raw} · 成品估值 ${it.sale}", style = MaterialTheme.typography.bodySmall) }
                            if (!can) Text(when {
                                slots.none { it == null } -> "当前无可用槽位"
                                farm.state.cookingExp < recipe.experience -> "需厨艺 ${recipe.experience}"
                                else -> "普通材料不足"
                            }, style = MaterialTheme.typography.bodySmall)
                            else GlyphFilledTonalButton({
                                val cost = recipe.ingredients.entries.joinToString("、") { (item, n) -> "${name(item)} ×$n" }
                                confirm = FarmWorkConfirm("加工${recipe.name}？", "消耗 $cost，不使用高品质或巨型作物。") { workshopCraft(FarmCraft(id)) }
                            }, enabled = !busy) { FarmActionLabel(FarmGlyph.Workshop, "开始加工") }
                        }
                    }
                } else {
                    if (farm.state.orders.isEmpty()) item("none") { Text("当前没有订单。") }
                    itemsIndexed(farm.state.orders.take(3), key = { i, _ -> "order:${farm.world.day}:${farm.state.orderRound}:$i" }) { i, order ->
                        val reservation = "${farm.world.day}:${farm.state.orderRound}:$i"
                        val reserved = farm.storage.filter { it.reserved == reservation }.sumOf { it.count }
                        val available = farm.normalIngredientUnits(order.cropId, now, reservation)
                        val request = FarmOrderRequest(i, farm.world.day, farm.state.orderRound)
                        FarmGlassCard(Modifier.contentWave(wave, i)) {
                            FarmInventoryLabel(FarmGlyph.Orders, order.title)
                            Text("${name(order.cropId)} ×${order.amount} · 奖励 ${order.reward} 金币")
                            Text(if (order.done) "已交付" else "普通材料 $available/${order.amount} · 已留 $reserved")
                            if (!order.done) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (reserved > 0) GlyphTextButton({ submit { dailyUnreserve(request) } }, enabled = !busy) { Text("解除留料") }
                                else GlyphTextButton({ confirm = FarmWorkConfirm("为订单留料？", "预留的普通材料不会被其他农务使用。") { dailyReserve(request) } },
                                    enabled = !busy && available > 0) { Text("留料") }
                                GlyphFilledTonalButton({ confirm = FarmWorkConfirm("交付订单？",
                                    "交出 ${name(order.cropId)} ×${order.amount}，不使用稀有材料。") { dailySubmit(request) } },
                                    enabled = !busy && available >= order.amount) { Text("交付订单") }
                            }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { request ->
        FarmConfirmation(request.title, request.text, { confirm = null }, { confirm = null; if (!busy) submit(request.action) })
    }
}
