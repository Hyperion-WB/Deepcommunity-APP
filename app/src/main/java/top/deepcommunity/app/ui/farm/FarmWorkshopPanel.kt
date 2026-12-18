package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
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
    val station = stationKeys.getOrNull(tab)
    val slots = station?.let(farm.state::nativeWorkSlots).orEmpty()
    val now = rememberFarmClock(farm, slots.any { it != null })
    val ready = stationKeys.sumOf { s -> farm.state.nativeWorkSlots(s).count { it != null && it.finishAt <= now } }
    var retry by remember(station) { mutableIntStateOf(0) }
    var values by remember(station) { mutableStateOf<Map<String, FarmRecipeValue>?>(null) }
    var quoteError by remember(station) { mutableStateOf(false) }
    LaunchedEffect(station, retry) {
        if (station != null) {
            quoteError = false
            try { values = farmBody(api.workshopValues(station)) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { quoteError = true }
        }
    }
    val recipes = remember(farm.recipes, station) {
        farm.recipes.entries.filter { it.value.station == station }.sortedBy { it.value.experience }
    }
    val wave = rememberContentWave(true, true, key = tab)
    fun name(id: String) = farm.catalog[id]?.name ?: farm.recipes[id]?.name ?: id
    Column(Modifier.fillMaxWidth().heightIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassTabs(workshopTabs, tab, { tab = it },
            farmGlyphs = listOf(FarmGlyph.Workshop, FarmGlyph.Workshop, FarmGlyph.Workshop, FarmGlyph.Orders))
        if (tab == 3) GlyphTextButton(onClick = onBounty, enabled = !busy) { FarmActionLabel(FarmGlyph.Prize, "查看订单悬赏") }
        key(tab) {
            FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false),
                verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                if (station != null) {
                    item("station") { FarmGlassCard {
                        Text("${workshopTabs[tab]}设备", style = MaterialTheme.typography.titleMedium)
                        Text(if (slots.isEmpty()) "尚未购置，可到集市查看。" else "空槽 ${slots.count { it == null }}/${slots.size} · 厨艺 ${farm.state.cookingExp}")
                        if (ready > 0) GlyphButton({ submit { workshopClaimAll() } }, enabled = !busy) { FarmActionLabel(FarmGlyph.Basket, "领取全部 · $ready 批") }
                    } }
                    itemsIndexed(slots, key = { i, _ -> "slot:$i" }) { i, job ->
                        FarmGlassCard(Modifier.contentWave(wave, i)) {
                            Text(if (job == null) "${i + 1} 号槽 · 空闲" else "${i + 1} 号槽 · ${job.name} ×${job.count}")
                            if (job != null && job.finishAt > now) Text("约 ${(job.finishAt - now + 59) / 60} 分钟后完成")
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
                    items(recipes, key = { it.key }) { (id, recipe) ->
                        val enough = recipe.ingredients.all { (item, n) -> farm.normalIngredientUnits(item, now) >= n }
                        val can = enough && farm.state.cookingExp >= recipe.experience && slots.any { it == null }
                        FarmGlassCard {
                            Text("${recipe.name} ×${recipe.count} · ${recipe.minutes} 分钟", style = MaterialTheme.typography.titleMedium)
                            Text(recipe.ingredients.entries.joinToString("、") { (item, n) -> "${name(item)} ${farm.normalIngredientUnits(item, now)}/$n" })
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
                            Text(order.title, style = MaterialTheme.typography.titleMedium)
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
