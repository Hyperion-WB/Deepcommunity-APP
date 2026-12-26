package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.*

@Serializable data class FarmEstate(val catalog: Map<String, FarmEstateItem> = emptyMap(),
    val collection: List<FarmEstateOwned> = emptyList(), @SerialName("tax_paid") val taxPaid: Long = 0,
    @SerialName("recent_income") val recentIncome: List<FarmEstateIncome> = emptyList(), val display: FarmEstateDisplay? = null)
@Serializable data class FarmEstateBuff(val effect: String, val group: String, val name: String, val value: Int,
    val unit: String = "percent", val description: String = "")
@Serializable data class FarmEstateActive(@SerialName("item_id") val itemId: String, val effect: String, val group: String,
    @SerialName("item_name") val itemName: String, val name: String, val description: String = "")
@Serializable data class FarmEstateDisplay(@SerialName("max_slots") val maxSlots: Int = 3,
    val active: List<FarmEstateActive> = emptyList(), @SerialName("can_change") val canChange: Boolean = false,
    @SerialName("next_change_at") val nextChangeAt: Long? = null, @SerialName("auto_water_remaining") val autoWaterRemaining: Int = 0)
@Serializable data class FarmEstateChoice(@SerialName("item_id") val itemId: String, val effect: String)
@Serializable data class FarmEstateDisplayRequest(val items: List<FarmEstateChoice>)
@Serializable data class FarmEstateItem(val name: String, val kind: String, val price: Long, val description: String = "",
    val buffs: List<FarmEstateBuff> = emptyList())
@Serializable data class FarmEstateOwned(val id: String, val name: String, @SerialName("unlocked_at") val unlockedAt: Long)
@Serializable data class FarmEstateIncome(val gross: Long, val tax: Long, val reserve: Long, val wallet: Long,
    val source: String, val at: Long? = null)
@Serializable data class FarmEstateBuy(@SerialName("item_id") val id: String, val name: String? = null)

@Serializable data class FarmExchange(val mine: FarmExchangeOffer? = null, val remaining: Int = 0,
    val offers: List<FarmExchangeOffer> = emptyList())
@Serializable data class FarmExchangeOffer(val id: String, val owner: String, val name: String, val kind: String,
    val give: String, val want: String, val amount: Int)
@Serializable data class FarmExchangePost(val kind: String, val give: String, val want: String, val amount: Int)
@Serializable data class FarmExchangeAccept(val owner: String, @SerialName("offer_id") val id: String)

internal fun estateChoiceGroup(catalog: Map<String, FarmEstateItem>, choice: FarmEstateChoice): String? =
    catalog[choice.itemId]?.buffs?.firstOrNull { it.effect == choice.effect }?.group

internal fun chooseEstateDisplay(current: List<FarmEstateChoice>, itemId: String, buff: FarmEstateBuff,
    catalog: Map<String, FarmEstateItem>, maxSlots: Int): List<FarmEstateChoice> {
    if (current.any { it.itemId == itemId && it.effect == buff.effect })
        return current.filterNot { it.itemId == itemId }
    val kept = current.filterNot { it.itemId == itemId || estateChoiceGroup(catalog, it) == buff.group }
    return if (kept.size < maxSlots.coerceIn(0, 3)) kept + FarmEstateChoice(itemId, buff.effect) else current
}

private data class FarmTradePending(val title: String, val detail: String, val use: suspend FarmApi.() -> Response<FarmSnapshot>)

@Composable internal fun FarmEstatePanel(farm: FarmSnapshot, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    val estate = farm.estate
    if (estate == null) { Text("未收到庄园信息，可从网页版查看。"); return }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    var custom by remember { mutableStateOf("") }
    val own = remember(estate.collection) { estate.collection.distinctBy(FarmEstateOwned::id) }
    val ownedIds = remember(own) { own.mapTo(hashSetOf(), FarmEstateOwned::id) }
    val display = estate.display
    val currentChoices = display?.active.orEmpty().map { FarmEstateChoice(it.itemId, it.effect) }
    var draft by remember(currentChoices) { mutableStateOf(currentChoices) }
    val available = remember(estate.catalog, ownedIds) {
        estate.catalog.entries.filter { it.key !in ownedIds }.sortedBy { it.value.price }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 550.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("庄园储备 ${farm.state.estateReserve} · 累计税费 ${estate.taxPaid}")
        FarmGameTabs(listOf("藏品", "兑换", "账本", "陈列"), tab, { tab = it },
            farmGlyphs = listOf(FarmGlyph.Prize, FarmGlyph.Basket, FarmGlyph.Orders, FarmGlyph.Barn))
        key(tab) {
            FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                when (tab) {
                    0 -> {
                        if (own.isEmpty()) item("none") { Text("还没有庄园藏品。") }
                        items(own, key = { it.id }) { item -> FarmGlassCard {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            Text("${farmClock(item.unlockedAt)} 解锁")
                            estate.catalog[item.id]?.buffs?.forEach { Text(it.description, style = MaterialTheme.typography.bodySmall) }
                            if (display?.active?.any { it.itemId == item.id } == true)
                                Text("陈列生效中", color = MaterialTheme.colorScheme.primary)
                        } }
                    }
                    1 -> items(available, key = { it.key }) { (id, item) -> FarmGlassCard {
                        Text("${item.name} · ${item.price} 储备", style = MaterialTheme.typography.titleMedium)
                        if (item.description.isNotBlank()) Text(item.description)
                        item.buffs.firstOrNull()?.let {
                            Text(if (item.buffs.size > 1) "可选择一种高级陈列加成" else it.description,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        GlyphFilledTonalButton({ custom = ""; selected = id }, enabled = !busy && farm.state.estateReserve >= item.price) {
                            Text("兑换")
                        }
                    } }
                    3 -> {
                        if (display == null) item("unavailable") { Text("服务端尚未开放庄园陈列加成。") }
                        else {
                            item("display-controls") { FarmGlassCard {
                                Text("庄园陈列 · ${display.active.size}/${display.maxSlots} 生效", style = MaterialTheme.typography.titleMedium)
                                Text("最多陈列三件，同类只生效一件；每天可调整一次。已收藏的藏品无需再次购买。")
                                display.active.forEach { row ->
                                    Text("${row.itemName} · ${row.name}\n${row.description}", style = MaterialTheme.typography.bodySmall)
                                    if (row.effect == "auto_water") Text("今日自动灌溉剩余 ${display.autoWaterRemaining} 次")
                                }
                                if (!display.canChange) Text("今日已调整" + display.nextChangeAt?.let { " · ${farmClock(it)} 后可再换" }.orEmpty())
                                Text("已选择 ${draft.size}/${display.maxSlots} 件，确认后生效")
                                draft.forEach { choice ->
                                    GlyphTextButton({ draft = draft.filterNot { it.itemId == choice.itemId } },
                                        enabled = !busy && display.canChange) {
                                        Text("移除 " + (own.firstOrNull { it.id == choice.itemId }?.name ?: choice.itemId))
                                    }
                                }
                                GlyphFilledTonalButton({
                                    val selection = draft.toList()
                                    submit { estateDisplay(FarmEstateDisplayRequest(selection)) }
                                }, enabled = !busy && display.canChange && draft.toSet() != currentChoices.toSet()) { Text("确认保存陈列") }
                            } }
                            if (own.isEmpty()) item("no-collection") { Text("还没有可陈列的藏品。") }
                            items(own, key = { "display:" + it.id }) { ownedItem -> FarmGlassCard {
                                Text(ownedItem.name, style = MaterialTheme.typography.titleMedium)
                                estate.catalog[ownedItem.id]?.buffs.orEmpty().forEach { ability ->
                                    val selectedBuff = draft.any { it.itemId == ownedItem.id && it.effect == ability.effect }
                                    val canReplace = draft.any { it.itemId == ownedItem.id ||
                                        estateChoiceGroup(estate.catalog, it) == ability.group }
                                    Text(ability.description, style = MaterialTheme.typography.bodySmall)
                                    GlyphTextButton({
                                        draft = chooseEstateDisplay(draft, ownedItem.id, ability, estate.catalog, display.maxSlots)
                                    }, enabled = !busy && display.canChange &&
                                        (selectedBuff || canReplace || draft.size < display.maxSlots)) {
                                        Text(if (selectedBuff) "已选 · 取消" else "陈列 · ${ability.name}")
                                    }
                                }
                            } }
                        }
                    }
                    else -> {
                        if (estate.recentIncome.isEmpty()) item("empty") { Text("没有近期流水。") }
                        items(estate.recentIncome.take(30)) { line -> FarmGlassCard {
                            val label = when (line.source) {
                                "sale" -> "出售"; "fishing" -> "鱼获"; "reward" -> "奖励"; "recycle" -> "回收"; "trade" -> "交易"; else -> "农务收入"
                            }
                            Text("$label · 到账 ${line.wallet}" + line.at?.let { " · ${farmClock(it)}" }.orEmpty())
                            Text("税前 ${line.gross} · 税费 ${line.tax} · 庄园储备 +${line.reserve}")
                        } }
                    }
                }
            }
        }
    }
    val id = selected ?: return
    val item = estate.catalog[id] ?: return
    val label = custom.trim()
    val validName = item.kind != "statue" || (label.codePointCount(0, label.length) in 1..24 &&
        label.none { Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt() })
    GlassAlertDialog(onDismissRequest = { selected = null },
        title = { Text("兑换${item.name}？") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("使用 ${item.price} 庄园储备永久解锁，不扣随身金币。")
            if (item.kind == "statue") {
                OutlinedTextField(custom, { if (it.codePointCount(0, it.length) <= 24) custom = it },
                    label = { Text("雕像名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        } },
        confirmButton = { GlyphButton({
            selected = null
            if (!busy && validName && farm.state.estateReserve >= item.price && id !in ownedIds) {
                submit { estatePurchase(FarmEstateBuy(id, label.takeIf { item.kind == "statue" })) }
            }
        }, enabled = !busy && validName && farm.state.estateReserve >= item.price && id !in ownedIds) { Text("确认兑换") } },
        dismissButton = { LiquidDialogButton("取消", false, { selected = null }) }, emphasis = ModalGlassEmphasis.Reading)
}

@Composable internal fun FarmExchangePanel(farm: FarmSnapshot, api: FarmApi, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    var board by remember { mutableStateOf<FarmExchange?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var kind by rememberSaveable { mutableIntStateOf(0) }
    var give by rememberSaveable { mutableStateOf<String?>(null) }
    var want by rememberSaveable { mutableStateOf<String?>(null) }
    var amount by rememberSaveable { mutableIntStateOf(1) }
    var pending by remember { mutableStateOf<FarmTradePending?>(null) }
    LaunchedEffect(retry, farm.receivedAtNanos) {
        error = null
        try { board = farmBody(api.exchangeBoard()) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = farmFeedback(e) }
    }
    val group = if (kind == 0) "seeds" else "processed"
    val inventory = if (kind == 0) farm.state.barn.seeds else farm.state.barn.processed
    val catalog = if (kind == 0) farm.shop.filterValues { it.kind == "seed" }.keys else farm.recipes.keys
    val current = board
    val g = give
    val w = want
    fun display(id: String) = farmItemName(farm, id)
    Column(Modifier.fillMaxWidth().heightIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        FarmGameTabs(listOf("邻里交换", "我的交换"), mode, { mode = it })
        error?.let { Text(it, color = MaterialTheme.colorScheme.error); GlyphTextButton({ retry++ }) { Text("重试") } }
        if (current == null && error == null) QuietActivityDots(true)
        if (current != null) key(mode) {
            FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (mode == 0) {
                    if (current.offers.isEmpty()) item("empty") { Text("暂无可交换的物品。") }
                    items(current.offers.distinctBy(FarmExchangeOffer::id), key = { it.id }) { offer -> FarmGlassCard {
                        Text(offer.name, style = MaterialTheme.typography.titleMedium)
                        Text("获得 ${display(offer.give)} ×${offer.amount}，交出 ${display(offer.want)} ×${offer.amount}")
                        val yours = (if (offer.kind == "seeds") farm.state.barn.seeds else farm.state.barn.processed)[offer.want] ?: 0
                        GlyphFilledTonalButton({
                            pending = FarmTradePending("接受这笔交换？",
                                "交出 ${display(offer.want)} ×${offer.amount}，换到 ${display(offer.give)} ×${offer.amount}。") {
                                acceptExchange(FarmExchangeAccept(offer.owner, offer.id))
                            }
                        }, enabled = !busy && yours >= offer.amount) { Text("接受交换") }
                    } }
                } else if (current.mine != null) {
                    item("mine") { FarmGlassCard {
                        Text("正在交换：${display(current.mine.give)} ×${current.mine.amount} 换 ${display(current.mine.want)}")
                        GlyphTextButton({ pending = FarmTradePending("撤回交换？", "未成交物品将退回仓库。") { cancelExchange() } },
                            enabled = !busy) { Text("撤回交换") }
                    } }
                } else {
                    item("compose") { FarmGlassCard {
                        Text("本周剩余 ${current.remaining} 次发布")
                        FarmGameTabs(listOf("种子", "加工品"), kind, { kind = it; give = null; want = null })
                        FarmGameTabs(listOf("1 份", "2 份", "3 份", "4 份", "5 份"), amount - 1, { amount = it + 1 })
                        Text("我拿出：${g?.let(::display) ?: "未选"}")
                        Text("我想要：${w?.let(::display) ?: "未选"}")
                        val ok = !busy && current.remaining > 0 && g != null && w != null && g != w &&
                            (inventory[g] ?: 0) >= amount && w in catalog
                        GlyphButton({
                            if (g != null && w != null && ok) pending = FarmTradePending("发布交换？",
                                "暂存 ${display(g)} ×$amount，目标是 ${display(w)} ×$amount。未成交可撤回。") {
                                postExchange(FarmExchangePost(group, g, w, amount))
                            }
                        }, enabled = ok) { Text("发布交换") }
                    } }
                    val giveList = inventory.filter { (id, n) -> n >= amount && id in catalog }.keys.sortedBy(::display)
                    item("your-items") { Text("选择拿出") }
                    items(giveList, key = { "give:$it" }) { id ->
                        GlyphTextButton({ give = id }, enabled = !busy) { Text(if (g == id) "已选 · ${display(id)}" else display(id)) }
                    }
                    item("wanted-items") { Text("选择想要") }
                    items(catalog.sortedBy(::display), key = { "want:$it" }) { id ->
                        GlyphTextButton({ want = id }, enabled = !busy && id != g) { Text(if (w == id) "已选 · ${display(id)}" else display(id)) }
                    }
                }
            }
        }
    }
    pending?.let { p -> FarmConfirmation(p.title, p.detail, { pending = null }, {
        pending = null
        if (!busy) submit(p.use)
    }) }
}
