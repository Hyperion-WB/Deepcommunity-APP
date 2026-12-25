package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.model.FarmSnapshot
import java.util.Locale

@Serializable data class FarmRiverSupplies(val action: String, val item: String? = null, val count: Int = 1)
@Serializable data class FarmRiverSpot(val action: String)
@Serializable data class FarmRiverCast(val bait: String, val net: Boolean, val pond: Boolean)
@Serializable data class FarmRiverReel(@SerialName("cast_id") val castId: String)
@Serializable data class FarmRiverSale(val ids: List<String>)
@Serializable data class FarmRiverState(
    val pond: RiverPond? = null, val fish: Map<String, RiverSpecies> = emptyMap(),
    val rods: List<RiverRod> = emptyList(), val baits: Map<String, RiverBait> = emptyMap(),
    val qualities: Map<String, RiverNamed> = emptyMap(), val level: Int = 0, val wear: Int = 0,
    val cast: RiverCastState? = null, val creel: List<RiverCatch> = emptyList(), val capacity: Int = 0,
    val records: Map<String, RiverRecord> = emptyMap(), val remaining: Int = 0,
    @SerialName("daily_limit") val dailyLimit: Int = 0, val tonic: RiverTonic? = null,
    @SerialName("find_catalog") val findCatalog: Map<String, RiverNamed> = emptyMap(),
    val finds: Map<String, Int> = emptyMap(), @SerialName("last_result") val lastResult: RiverResult? = null,
    val net: RiverNet? = null, @SerialName("shocked_until") val shockedUntil: Long = 0
)
@Serializable data class RiverPond(val fee: Int, val fine: Int, val admitted: Boolean, val caught: Boolean, val active: Boolean)
@Serializable data class RiverSpecies(val name: String, val seasons: String, val diet: String, val description: String = "")
@Serializable data class RiverRod(val name: String, val durability: Int, val price: Int, val upgrade: Int)
@Serializable data class RiverBait(val name: String, val price: Int, val diet: String? = null)
@Serializable data class RiverNamed(val name: String, val description: String = "")
@Serializable data class RiverCastState(val id: String, val ready: Long, val expires: Long, val net: Boolean = false)
@Serializable data class RiverCatch(val id: String, val species: String, val quality: String, val weight: Int, val price: Int)
@Serializable data class RiverRecord(val weight: Int, val qualities: List<String> = emptyList())
@Serializable data class RiverTonic(val item: String, val price: Int, val extra: Int, val cap: Int)
@Serializable data class RiverNet(val price: Int, val uses: Int, val remaining: Int,
    @SerialName("max_catch") val maxCatch: Int, val risk: Int, val cooldown: Int)
@Serializable data class RiverResult(val kind: String, val title: String? = null, val description: String? = null,
    val item: String? = null, val species: String? = null, val weight: Int? = null, val price: Int? = null,
    @SerialName("net_catches") val netCatches: List<RiverCatch> = emptyList(), val id: String? = null)

private const val BASIC_BAIT = "bait_ordinary"
private fun weightLabel(weight: Int) = String.format(Locale.ROOT, "%.2f 斤", weight / 100f)
private data class RiverConfirm(val title: String, val detail: String, val action: suspend FarmApi.() -> Response<FarmSnapshot>)
internal fun FarmRiverState.catchable(season: String, bait: String): Set<String> {
    val selected = baits[bait] ?: return emptySet()
    return if (season.isBlank()) emptySet() else fish.filterValues {
        season in it.seasons && (selected.diet == null || selected.diet == it.diet)
    }.keys
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FarmRiver(farm: FarmSnapshot, api: FarmApi, chatApi: ChatApi, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    val river = farm.river
    if (river == null) {
        Text("服务器暂未返回河湾数据，可以从网页版入口查看。")
        return
    }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var baitId by rememberSaveable { mutableStateOf(BASIC_BAIT) }
    val bait = river.baits[baitId]
    val stock = farm.state.barn.consumables
    val baitStock = stock[baitId] ?: 0
    val now = rememberFarmClock(farm, river.cast != null || river.shockedUntil > farm.serverTime)
    val active = river.cast?.takeIf { now < it.expires }
    val spot = river.pond
    val net = river.net
    val fitting = remember(river.fish, river.baits, farm.world.season, baitId) { river.catchable(farm.world.season, baitId) }
    var filtered by rememberSaveable { mutableStateOf(true) }
    var amount by rememberSaveable { mutableIntStateOf(10) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirmation by remember { mutableStateOf<RiverConfirm?>(null) }
    var quoting by remember { mutableStateOf(false) }
    var quoteError by remember { mutableStateOf<String?>(null) }
    val wallet = farm.state.coins
    val rod = river.rods.getOrNull(river.level)
    val next = river.rods.getOrNull(river.level + 1)
    val saleIds = river.creel.filter { it.id in selected }.map { it.id }
    LaunchedEffect(river.creel) { selected = selected.intersect(river.creel.mapTo(hashSetOf(), RiverCatch::id)) }
    val canAct = !busy && !quoting
    val blocked = when {
        river.shockedUntil > now -> "恢复中，还需 ${river.shockedUntil - now} 秒。"
        river.capacity <= 0 || river.creel.size >= river.capacity -> "鱼篓已满，请先整理鱼获。"
        river.remaining <= 0 -> "今天的抛竿次数已经用完。"
        farm.stamina <= 0 -> "体力不足。"
        else -> null
    }
    val rodBlocked = blocked ?: when {
        river.wear <= 0 -> "钓竿耐久不足，请到补给更换。"
        baitStock <= 0 -> "饵料用完了，可去补给批量购买。"
        fitting.isEmpty() -> "这类饵料本季没有对应鱼种。"
        else -> null
    }
    val wave = rememberContentWave(true, true, key = tab)
    fun confirm(title: String, detail: String, action: suspend FarmApi.() -> Response<FarmSnapshot>) {
        if (canAct) confirmation = RiverConfirm(title, detail, action)
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 556.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FarmGameTabs(listOf("钓台", "补给", "鱼篓", "图鉴"), tab, { tab = it },
            farmGlyphs = listOf(FarmGlyph.Fish, FarmGlyph.Tools, FarmGlyph.Basket, FarmGlyph.Orders))
        quoteError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        // Keep the share sender outside the lazy items and tabs so scrolling doesn't cancel it.
        val last = river.lastResult
        last?.id?.takeIf { validFarmUuid(it) && last.kind in setOf("fish", "find") }?.let { castId ->
            val label = river.fish[last.species]?.name ?: river.findCatalog[last.item]?.name ?: "最近一竿的收获"
            key(castId) { RiverShareControl(castId, label, api, chatApi, canAct) }
        }
        key(tab) {
            FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                when (tab) {
                    0 -> {
                        item("rod") { FarmGlassCard(Modifier.contentWave(wave, 0)) {
                            Text(if (spot?.active == true) "私人水塘" else "村边河湾", style = MaterialTheme.typography.titleMedium)
                            Text("剩 ${river.remaining}/${river.dailyLimit} 竿 · 鱼篓 ${river.creel.size}/${river.capacity}")
                            Text("${rod?.name ?: "钓竿"} · 耐久 ${river.wear} · ${bait?.name ?: "饵料"} ×$baitStock")
                            if (active != null) {
                                Text(if (now < active.ready) "等待上钩 · ${active.ready - now} 秒"
                                    else "可以收取 · 还剩 ${active.expires - now} 秒")
                                GlyphButton({ submit { riverReel(FarmRiverReel(active.id)) } },
                                    enabled = canAct && now >= active.ready) { FarmActionLabel(FarmGlyph.Fish, if (active.net) "收网" else "收竿") }
                            } else {
                                rodBlocked?.let { Text(it) }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    GlyphButton({ submit { riverCast(FarmRiverCast(baitId, false, spot?.active == true)) } },
                                        enabled = canAct && rodBlocked == null) { FarmActionLabel(FarmGlyph.Fish, "抛竿") }
                                    if (net != null && net.remaining > 0) GlyphTextButton({
                                        confirm("下雷光电网？", "消耗 1 次耐久，最多捕获 ${minOf(net.maxCatch, river.capacity - river.creel.size)} 条。游戏内触电概率 ${net.risk}%。") {
                                            riverCast(FarmRiverCast(BASIC_BAIT, true, spot?.active == true))
                                        }
                                    }, enabled = canAct && blocked == null && river.catchable(farm.world.season, BASIC_BAIT).isNotEmpty()) { FarmActionLabel(FarmGlyph.Basket, "下网") }
                                    GlyphTextButton({ filtered = true; tab = 3 }) { FarmActionLabel(FarmGlyph.Orders, "本季可钓 ${fitting.size} 种") }
                                    if (baitStock <= 0) GlyphTextButton({ tab = 1 }) { FarmActionLabel(FarmGlyph.Tools, "补饵") }
                                    if (river.capacity > 0 && river.creel.size >= river.capacity) GlyphTextButton({ tab = 2 }) { FarmActionLabel(FarmGlyph.Basket, "整理鱼篓") }
                                }
                            }
                        } }
                        if (spot != null) item("spot") { FarmGlassCard(Modifier.contentWave(wave, 1)) {
                            Text("换钓位", style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                if (spot.active || spot.admitted) GlyphTextButton({
                                    submit { riverSpot(FarmRiverSpot(if (spot.active) "river" else "return")) }
                                }, enabled = canAct && active == null) { Text(if (spot.active) "回河湾" else "回水塘") }
                                else {
                                    GlyphTextButton({ confirm("购买水塘门票？", "本次支付 ${spot.fee} 金币。") { riverSpot(FarmRiverSpot("pay")) } },
                                        enabled = canAct && active == null && wallet >= spot.fee) { Text("购票 · ${spot.fee}") }
                                    if (!spot.caught) GlyphTextButton({
                                        confirm("尝试潜入？", "被发现会扣 ${spot.fine} 金币，且今天只能购票入塘。") { riverSpot(FarmRiverSpot("sneak")) }
                                    }, enabled = canAct && active == null && wallet >= spot.fine) { Text("尝试潜入") }
                                }
                            }
                        } }
                        river.lastResult?.let { result -> item("result") { FarmGlassCard {
                            Text("最近一竿", style = MaterialTheme.typography.titleMedium)
                            Text(when (result.kind) {
                                "fish" -> if (result.netCatches.isNotEmpty()) "收网 ${result.netCatches.size} 条"
                                    else "${river.fish[result.species]?.name ?: "鱼获"} · ${weightLabel(result.weight ?: 0)}"
                                "find" -> river.findCatalog[result.item]?.name ?: "打捞到新物品"
                                else -> result.title ?: "空竿"
                            })
                            result.description?.let { Text(it) }
                        } } }
                    }
                    1 -> {
                        item("quantities") { FarmGlassCard {
                            Text("饵料 · $wallet 金币")
                            FarmGameTabs(listOf("1 份", "5 份", "10 份", "20 份"), listOf(1, 5, 10, 20).indexOf(amount).coerceAtLeast(0),
                                { amount = listOf(1, 5, 10, 20)[it] })
                        } }
                        items(river.baits.entries.toList(), key = { it.key }) { (id, item) -> FarmGlassCard {
                            Text("${item.name} · 库存 ${stock[id] ?: 0}" + if (id == baitId) " · 已选" else "")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlyphTextButton({ baitId = id }, enabled = canAct && baitId != id) { Text("用此饵料") }
                                val price = item.price * amount
                                GlyphFilledTonalButton({ confirm("购买${item.name}？", "$amount 份，共 $price 金币。") {
                                    riverSupplies(FarmRiverSupplies("bait", id, amount))
                                } }, enabled = canAct && price > 0 && wallet >= price) { Text("购买 · $price") }
                            }
                        } }
                        item("gear") { FarmGlassCard {
                            Text("钓具与精力补给", style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (rod != null && river.wear <= 0) GlyphTextButton({
                                    confirm("更换钓竿？", "支付 ${rod.price} 金币。") { riverSupplies(FarmRiverSupplies("replace")) }
                                }, enabled = canAct && active == null && wallet >= rod.price) { Text("换竿 · ${rod.price}") }
                                if (next != null) GlyphTextButton({
                                    confirm("升级钓竿？", "支付 ${next.upgrade} 金币。") { riverSupplies(FarmRiverSupplies("upgrade")) }
                                }, enabled = canAct && active == null && wallet >= next.upgrade) { Text("升级 · ${next.upgrade}") }
                                if (net != null && net.remaining == 0) GlyphTextButton({
                                    confirm("购买游戏内电网？", "支付 ${net.price} 金币。") { riverSupplies(FarmRiverSupplies("buy_net")) }
                                }, enabled = canAct && wallet >= net.price) { Text("买电网 · ${net.price}") }
                                river.tonic?.let { t ->
                                    GlyphTextButton({ confirm("购买精力药剂？", "支付 ${t.price} 金币。") { riverSupplies(FarmRiverSupplies("buy_tonic")) } },
                                        enabled = canAct && wallet >= t.price) { Text("买药剂 · ${t.price}") }
                                    GlyphTextButton({ confirm("使用精力药剂？", "消耗 1 份，今日增加 ${t.extra} 次抛竿机会。") { riverSupplies(FarmRiverSupplies("drink_tonic")) } },
                                        enabled = canAct && (stock[t.item] ?: 0) > 0 && river.dailyLimit < t.cap) { Text("用药剂") }
                                }
                            }
                        } }
                    }
                    2 -> {
                        item("selection") { FarmGlassCard {
                            Text("鱼篓 · 已选 ${saleIds.size}/${river.creel.size} 条")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                GlyphTextButton({ selected = if (saleIds.size == river.creel.size) emptySet() else river.creel.mapTo(hashSetOf(), RiverCatch::id) },
                                    enabled = canAct && river.creel.isNotEmpty()) { Text(if (saleIds.size == river.creel.size && saleIds.isNotEmpty()) "清空选择" else "全选鱼获") }
                                GlyphFilledTonalButton({
                                    val order = FarmRiverSale(saleIds)
                                    quoting = true
                                    quoteError = null
                                    scope.launch {
                                        try {
                                            val quote = farmBody(api.riverSalePreview(order))
                                            confirmation = RiverConfirm("出售 ${order.ids.size} 条鱼？",
                                                "总价 ${quote.gross} 金币，预计到账 ${quote.wallet} 金币。") { riverSell(order) }
                                        } catch (e: CancellationException) { throw e }
                                        catch (e: Exception) { quoteError = farmFeedback(e) }
                                        finally { quoting = false }
                                    }
                                }, enabled = canAct && saleIds.isNotEmpty()) { Text(if (quoting) "正在报价…" else "查看售价") }
                            }
                        } }
                        items(river.creel, key = { it.id }) { item -> FarmGlassCard {
                            Text("${river.qualities[item.quality]?.name.orEmpty()}${river.fish[item.species]?.name ?: "鱼获"} · ${weightLabel(item.weight)}")
                            GlyphTextButton({ selected = if (item.id in selected) selected - item.id else selected + item.id },
                                enabled = canAct) { Text(if (item.id in selected) "已选 · ${item.price} 金币" else "选择 · ${item.price} 金币") }
                        } }
                    }
                    else -> {
                        item("filter") { FarmGameTabs(listOf("当前季节与饵料", "全部鱼种"), if (filtered) 0 else 1, { filtered = it == 0 }) }
                        val entries = river.fish.entries.filter { !filtered || it.key in fitting }
                        if (entries.isEmpty()) item("empty") { Text("当前筛选没有鱼种。") }
                        items(entries, key = { "species:${it.key}" }) { (id, fish) -> FarmGlassCard {
                            Text("${fish.name} · ${fish.seasons}", style = MaterialTheme.typography.titleMedium)
                            val record = river.records[id]
                            Text(if (record == null) "尚未钓到" else "最大 ${weightLabel(record.weight)}")
                            if (fish.description.isNotBlank()) Text(fish.description, style = MaterialTheme.typography.bodySmall)
                        } }
                        items(river.finds.entries.filter { it.value > 0 }, key = { "find:${it.key}" }) { (id, n) -> FarmGlassCard {
                            Text("${river.findCatalog[id]?.name ?: "打捞物"} ×$n")
                        } }
                    }
                }
            }
        }
    }
    confirmation?.let { item ->
        FarmConfirmation(item.title, item.detail, { confirmation = null }, {
            confirmation = null
            if (canAct) submit(item.action)
        })
    }
}
