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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.*

internal fun FarmSnapshot.nowSeconds(elapsedNanos: Long = System.nanoTime()): Long =
    if (serverTime > 0) serverTime + (elapsedNanos - receivedAtNanos).coerceAtLeast(0L) / 1_000_000_000L
    else System.currentTimeMillis() / 1000L

@Composable internal fun rememberFarmClock(farm: FarmSnapshot, ticking: Boolean): Long {
    val now by produceState(farm.nowSeconds(), farm.receivedAtNanos, ticking) {
        value = farm.nowSeconds()
        while (ticking) {
            delay(250)
            value = farm.nowSeconds()
        }
    }
    return now
}

private class FarmModuleError(message: String) : Exception(message)
internal fun <T> farmBody(response: Response<T>): T {
    if (response.isSuccessful) return response.body() ?: throw FarmModuleError("菜园未返回数据，请重试。")
    val detail = runCatching { Json.parseToJsonElement(response.errorBody()?.string().orEmpty())
        .jsonObject["detail"]?.jsonPrimitive?.contentOrNull }.getOrNull()
    throw FarmModuleError(detail?.takeIf { it.length in 1..180 } ?: "操作未完成，请刷新后重试。")
}
internal fun farmFeedback(error: Exception) = if (error is FarmModuleError) error.message.orEmpty()
    else "暂时连不上菜园，请检查网络后重试。"

@Composable internal fun FarmGlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlassBox(modifier.fillMaxWidth(), shape = DeepCorners.Card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable internal fun FarmConfirmation(title: String, details: String, dismiss: () -> Unit, confirm: () -> Unit) {
    GlassAlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(details) },
        confirmButton = { LiquidDialogButton("确认", true, confirm) },
        dismissButton = { LiquidDialogButton("取消", false, dismiss) },
        emphasis = ModalGlassEmphasis.Reading)
}

private val supplyNames = mapOf(
    "compost" to "有机堆肥", "fertilizer_yield" to "增产肥", "fertilizer_quality" to "品质肥",
    "growth_potion" to "生长药剂", "mutation_potion" to "变异药剂", "chili_trap" to "辣椒陷阱",
    "wither_sticker" to "伪装枯草", "purifier" to "净化剂", "insecticide" to "杀虫剂",
    "herbicide" to "除草剂", "acid_spray" to "抗酸喷剂", "anti_wilt" to "防枯剂", "weather_cover" to "防护罩",
    "dog_battery" to "机械狗电池", "preservative" to "保鲜剂", "extra_basket" to "顺手篮", "heart_spray" to "爱心喷雾",
    "scarecrow" to "稻草人", "wind_chime" to "风铃", "shield" to "防护盾", "cyber_dog" to "机械狗", "night_suit" to "夜行衣",
    "hoe_level" to "锄头升级", "watering_can_level" to "水壶升级", "sprayer_level" to "喷壶升级",
    "land" to "扩建露天地", "greenhouse" to "建设温室", "greenhouse_expand" to "扩建温室", "tea_field_expand" to "扩建茶田",
    "workshop_slot" to "加工槽位", "cold_storage" to "冷藏柜", "tea_shears" to "茶剪", "drying_rack" to "烘干架", "mill" to "磨坊",
    "seed_box" to "种子盲盒"
)
internal fun farmSupplyName(id: String): String = supplyNames[id] ?: id

@Composable
internal fun FarmCalendarPanel(api: FarmApi, onClaimed: () -> Unit) {
    var data by remember { mutableStateOf<FarmCalendar?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val refresh by rememberUpdatedState(onClaimed)
    val scope = rememberCoroutineScope()
    LaunchedEffect(retry) {
        working = true
        error = null
        try { data = farmBody(api.calendar()) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = farmFeedback(e) }
        finally { working = false }
    }
    val wave = rememberContentWave(true, data != null, key = "calendar")
    FarmGlassCard(Modifier.contentWave(wave, 0)) {
        val current = data
        if (current == null && working) QuietActivityDots(true)
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            GlyphTextButton({ retry++ }, enabled = !working) { Text("重试") }
        }
        if (current != null) {
            Text("${current.season}季第 ${current.day} 天 · ${current.weather}", style = MaterialTheme.typography.titleMedium)
            Text("当季推荐：" + current.recommended.joinToString("、").ifBlank { "暂无" })
            if (current.gift.isNotBlank()) Text("本周礼包：${current.gift} 种子 ×3")
            GlyphFilledTonalButton({
                if (!working) {
                    working = true
                    error = null
                    scope.launch {
                        try { data = farmBody(api.claimCalendar()); refresh() }
                        catch (e: CancellationException) { throw e }
                        catch (e: Exception) { error = farmFeedback(e) }
                        finally { working = false }
                    }
                }
            }, enabled = !working && !current.claimed) { Text(if (current.claimed) "本周已领" else "领取本周种子") }
        }
    }
}

internal fun FarmShopItem.purchase(id: String, quantity: Int, wallet: Int, points: Int): FarmShopPurchase? {
    val coins = coins ?: return null
    if (owned || kind == "fireworks" || kind !in setOf("seed", "supply", "facility", "land", "tool", "equipment", "decoration", "security", "dog") ||
        quantity !in 1..20 || (quantity != 1 && (kind !in setOf("seed", "supply") || id == "heart_spray")) ||
        coins < 0 || friendship < 0 || (coins == 0 && friendship == 0) ||
        coins.toLong() * quantity > wallet.toLong() || friendship.toLong() * quantity > points.toLong()) return null
    // Positive unit-price bound is accepted by the current shop endpoint.
    return FarmShopPurchase(id, quantity, coins.takeIf { it > 0 })
}

@Composable internal fun FarmMarketPanel(farm: FarmSnapshot, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var count by rememberSaveable { mutableIntStateOf(1) }
    var selected by remember { mutableStateOf<String?>(null) }
    val categories = listOf("种子", "道具", "设施", "装饰防护")
    val itemsByTab = remember(farm.shop, tab) {
        farm.shop.entries.filter { (_, item) -> when (tab) {
            0 -> item.kind == "seed"
            1 -> item.kind == "supply"
            2 -> item.kind in setOf("equipment", "tool", "facility", "land")
            else -> item.kind in setOf("decoration", "security", "dog")
        } }.sortedWith(compareBy({ it.value.owned }, { it.value.coins ?: Int.MAX_VALUE }, { it.key }))
    }
    val wave = rememberContentWave(true, itemsByTab.isNotEmpty(), key = tab)
    Column(Modifier.fillMaxWidth().heightIn(max = 546.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("随身 ${farm.state.coins} 金币 · 友谊点 ${farm.state.friendshipPoints}")
        GlassTabs(categories, tab, { tab = it })
        if (tab < 2) GlassTabs(listOf("1 件", "5 件", "10 件", "20 件"),
            listOf(1, 5, 10, 20).indexOf(count).coerceAtLeast(0), { count = listOf(1, 5, 10, 20)[it] })
        key(tab) {
            LazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (itemsByTab.isEmpty()) item("empty") { Text("此分类暂无商品。") }
                items(itemsByTab, key = { it.key }) { (id, item) ->
                    val quantity = if (tab < 2 && id != "heart_spray") count else 1
                    val order = item.purchase(id, quantity, farm.state.coins, farm.state.friendshipPoints)
                    FarmGlassCard(Modifier.contentWave(wave, 0)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(farm.catalog[id]?.name ?: farmSupplyName(id))
                                Text(when {
                                    item.owned -> "已拥有或已达上限"
                                    item.coins == null -> "暂未报价"
                                    else -> "${item.coins} 金币" + if (item.friendship > 0) " + ${item.friendship} 友谊点" else ""
                                }, style = MaterialTheme.typography.bodySmall)
                            }
                            GlyphTextButton({ selected = id }, enabled = !busy && order != null) { Text("购买 ×$quantity") }
                        }
                    }
                }
            }
        }
    }
    val id = selected
    val item = selected?.let(farm.shop::get)
    if (id != null && item != null) {
        val quantity = if (item.kind in setOf("seed", "supply") && id != "heart_spray") count else 1
        val order = item.purchase(id, quantity, farm.state.coins, farm.state.friendshipPoints)
        FarmConfirmation("确认购买", "${farm.catalog[id]?.name ?: farmSupplyName(id)} ×$quantity · ${(item.coins ?: 0).toLong() * quantity} 金币" +
            if (item.friendship > 0) " + ${item.friendship.toLong() * quantity} 友谊点。" else "。", { selected = null }, {
            selected = null
            if (!busy && order != null) submit { buyShop(order) }
        })
    }
}

@Composable internal fun FarmRankPanel(api: FarmApi, badges: List<FarmBadge>) {
    var data by remember { mutableStateOf<List<FarmBoard>?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var key by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(retry) {
        failure = null
        try { data = farmBody(api.leaderboards()).boards.distinctBy(FarmBoard::key) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { failure = farmFeedback(e) }
    }
    val wave = rememberContentWave(true, data != null, key = "farmRank")
    Column(Modifier.fillMaxWidth().heightIn(max = 530.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        failure?.let { Text(it, color = MaterialTheme.colorScheme.error); GlyphTextButton({ retry++ }) { Text("重试") } }
        if (data == null && failure == null) QuietActivityDots(true)
        val board = data?.firstOrNull { it.key == key }
        if (board != null) GlyphTextButton({ key = null }) { Text("返回榜单") }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (board != null) {
                item("heading") { Text(board.title, style = MaterialTheme.typography.titleMedium) }
                if (board.entries.isEmpty()) item("empty") { Text("这期还没有上榜记录。") }
                items(board.entries, key = { it.rank }) { row -> FarmGlassCard(Modifier.contentWave(wave, row.rank)) {
                    Text("${row.rank}. ${row.name} · ${row.score}")
                    row.title?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                } }
            } else {
                items(data.orEmpty(), key = { it.key }) { row -> FarmGlassCard {
                    GlyphTextButton({ key = row.key }) { Text(row.title + if (row.daily) " · 今日" else " · 本周") }
                } }
                val unlocked = badges.filter(FarmBadge::unlocked)
                if (unlocked.isNotEmpty()) item("badges") { Text("已获得 ${unlocked.size} 枚菜园勋章") }
                items(unlocked) { badge -> FarmGlassCard { Text(badge.name); if (badge.description.isNotBlank()) Text(badge.description) } }
            }
        }
    }
}

@Composable internal fun FarmPrefsPanel(prefs: FarmPrefs?, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    if (prefs == null) { Text("当前未收到菜园设置，网页版入口仍可用。"); return }
    val modes = listOf("classic", "help", "open")
    val names = listOf("经典", "仅帮忙", "开放采摘")
    var pending by remember { mutableStateOf<Pair<String, FarmPrefsPatch>?>(null) }
    @Composable fun setting(label: String, on: Boolean, patch: FarmPrefsPatch) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            GlassSwitch(checked = on, onCheckedChange = {
                if (!busy) pending = ("将「$label」设为${if (it) "开启" else "关闭"}。") to patch
            }, enabled = !busy)
        }
    }
    FarmGlassCard {
        setting("公开菜园名片", prefs.publicCard, FarmPrefsPatch(publicCard = !prefs.publicCard))
        setting("收获提醒", prefs.harvest, FarmPrefsPatch(harvest = !prefs.harvest))
        setting("来访通知", prefs.visits, FarmPrefsPatch(visits = !prefs.visits))
        setting("临期摘要", prefs.freshnessDigest, FarmPrefsPatch(freshnessDigest = !prefs.freshnessDigest))
        setting("天气提醒", prefs.weatherNotices, FarmPrefsPatch(weatherNotices = !prefs.weatherNotices))
        Text("访客模式")
        GlassTabs(names, modes.indexOf(prefs.visitorMode).coerceAtLeast(0), {
            if (!busy && prefs.visitorMode != modes[it]) pending = ("访客模式将改为「${names[it]}」。") to FarmPrefsPatch(visitorMode = modes[it])
        })
    }
    pending?.let { (description, patch) ->
        FarmConfirmation("保存菜园设置？", description, { pending = null }, {
            pending = null
            if (!busy) submit { changePreferences(patch) }
        })
    }
}

@Composable internal fun FarmStorageCarePanel(farm: FarmSnapshot, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    val cold = "cold_storage" in farm.state.equipment
    val preservative = farm.state.barn.consumables["preservative"] ?: 0
    val lots = remember(farm.storage) { farm.storage.saleableLots() }
    var confirm by remember { mutableStateOf<Pair<FarmStorageLot, Boolean>?>(null) }
    Column(Modifier.fillMaxWidth().heightIn(max = 525.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("保鲜剂 ×$preservative · ${if (cold) "已购冷藏柜" else "可在集市购置冷藏柜"}")
        if (lots.isEmpty()) Text("当前没有可整理的批次。")
        LazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(lots, key = FarmStorageLot::id) { lot -> FarmGlassCard {
                Text("${farmItemName(farm, lot.item)} ×${lot.count} · ${if (lot.cold) "冷藏" else "常温"}")
                lot.expiresAt?.let { Text("${farmClock(it)} 到期", style = MaterialTheme.typography.bodySmall) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!lot.preserved) GlyphTextButton({ confirm = lot to true }, enabled = !busy && preservative > 0) { Text("保鲜") }
                    if (cold) GlyphTextButton({ confirm = lot to false }, enabled = !busy) { Text(if (lot.cold) "取回常温" else "移入冷藏") }
                }
            } }
        }
    }
    confirm?.let { (lot, preserve) ->
        val moved = minOf(20, lot.count)
        FarmConfirmation(if (preserve) "为这批食材保鲜？" else "移动库存？",
            if (preserve) "用 1 份保鲜剂，最多处理 20 份。这些食材出售时按市场价九二折结算。"
            else "将 $moved 份移到${if (lot.cold) "常温仓" else "冷藏柜"}。", { confirm = null }, {
            confirm = null
            if (!busy && farm.storage.any { it.id == lot.id && it.count == lot.count && it.cold == lot.cold && it.preserved == lot.preserved }) {
                submit { if (preserve) preserveLot(FarmLotRequest(lot.id)) else moveCold(FarmMoveCold(lot.id, moved, !lot.cold)) }
            }
        })
    }
}

@Composable internal fun FarmDefensePanel(farm: FarmSnapshot, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    val defense = farm.defense ?: return
    var confirm by remember { mutableStateOf(false) }
    val dog = defense.dog
    val batteries = farm.state.barn.consumables["dog_battery"] ?: 0
    FarmGlassCard {
        Text("菜园防护", style = MaterialTheme.typography.titleMedium)
        Text("当前综合防护 ${defense.combinedChance}%" + if (defense.hasTraps) " · 部分地块已布置陷阱" else "")
        defense.guards.forEach { guard -> Text("${farmSupplyName(guard.id)} · ${farmClock(guard.expiresAt)} 到期") }
        if (dog?.owned == true) {
            Text(if (dog.expired) "机械狗的合约已结束" else "机械狗电量 ${dog.durability}%")
            dog.expiresAt?.let { Text("${farmClock(it)} 下班", style = MaterialTheme.typography.bodySmall) }
            GlyphTextButton({ confirm = true }, enabled = !busy && !dog.expired && dog.durability < 100 && batteries > 0) {
                Text("换电 · 电池 ×$batteries")
            }
        } else Text("没有值班机械狗，可在集市的防护分类查看。")
    }
    if (confirm) FarmConfirmation("给机械狗换电？", "消耗 1 节电池，合约截止时间不变。", { confirm = false }, {
        confirm = false
        if (!busy && dog?.owned == true && !dog.expired && dog.durability < 100 && batteries > 0) submit { feedFarmDog() }
    })
}
