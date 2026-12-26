package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.FarmSnapshot

@Serializable data class FarmCoop(val event: FarmCoopEvent, val participants: Int = 0, val complete: Boolean = false,
    val history: List<FarmCoopHistory> = emptyList(), val decorations: Map<String, FarmFestivalDecoration> = emptyMap())
@Serializable data class FarmCoopEvent(val id: Int, val edition: Int, val name: String, val description: String = "",
    val season: String, @SerialName("ends_at") val end: Long, val roles: Map<String, FarmCoopRole> = emptyMap(), val required: Int = 2,
    @SerialName("progress_policy") val progressPolicy: FarmCoopProgressPolicy? = null,
    @SerialName("settlement_policy") val settlementPolicy: FarmCoopSettlementPolicy? = null,
    @SerialName("gift_cap") val giftCap: Int? = null)
@Serializable data class FarmCoopProgressPolicy(@SerialName("target_people") val targetPeople: Int = 3,
    @SerialName("batch_limit") val batchLimit: Int = 24)
@Serializable data class FarmCoopSettlementPolicy(val version: Int, val cap: Int,
    @SerialName("base_percent") val basePercent: Int, @SerialName("team_bonus_percent") val teamBonusPercent: Int)
@Serializable data class FarmCoopSettlement(val version: Int,
    @SerialName("base_value") val baseValue: Long = 0,
    @SerialName("failure_gift") val failureGift: Long = 0,
    @SerialName("success_gift") val successGift: Long = 0,
    val claimable: Boolean = false, val status: String = "pending",
    @SerialName("ends_at") val endsAt: Long = 0, val paid: Long? = null)
@Serializable data class FarmCoopRole(val id: String, val name: String, val kind: String, val item: String,
    @SerialName("item_name") val itemName: String = "", val goal: Int, val limit: Int, val total: Int = 0, val mine: Int = 0)
@Serializable data class FarmCoopHistory(val id: Int, val edition: Int, val name: String, val season: String,
    val mine: Int, val claimed: Boolean, val complete: Boolean, val gift: Int = 0, val seals: List<String> = emptyList(),
    val settlement: FarmCoopSettlement? = null)
@Serializable data class FarmCoopDelivery(@SerialName("event_id") val eventId: Int, val role: String, val amount: Int,
    @SerialName("fish_ids") val fishIds: List<String> = emptyList())
@Serializable data class FarmCoopClaim(@SerialName("event_id") val eventId: Int)
@Serializable data class FarmFestivalDecoration(val name: String, val slot: String, val price: Int? = null)
@Serializable data class FarmDecorRequest(@SerialName("item_id") val itemId: String, val equipped: Boolean = true)
@Serializable data class FarmCommission(val key: Long, val crop: String, val name: String, val price: Int, val people: Int,
    val units: Int, val mine: Int, val bonus: Int, val estimate: Int, val active: Boolean, val settled: Boolean,
    @SerialName("starts_at") val startsAt: Long, @SerialName("ends_at") val endsAt: Long,
    @SerialName("player_limit") val playerLimit: Int, @SerialName("server_limit") val serverLimit: Int)
@Serializable data class FarmCommissionSend(val key: Long, val amount: Int)

internal fun FarmSnapshot.coopMaxDelivery(role: FarmCoopRole, now: Long): Int {
    if (role.id !in setOf("grower", "maker", "builder")) return 0
    val stock = when (role.kind) {
        "fish" -> river?.creel.orEmpty().count { it.quality == "normal" }.toLong()
        "harvested", "processed" -> storage.filter { it.kind == role.kind && it.item == role.item &&
            it.saleable && !it.giant && (it.expiresAt == null || it.expiresAt > now) }.sumOf { it.count.toLong() }
        else -> 0L
    }
    return minOf(24L, stock, role.goal.toLong() - role.total, role.limit.toLong() - role.mine)
        .coerceAtLeast(0).toInt()
}

internal fun FarmSnapshot.coopDelivery(event: Int, role: FarmCoopRole, count: Int, now: Long): FarmCoopDelivery? {
    if (count !in 1..coopMaxDelivery(role, now)) return null
    return when (role.kind) {
        "fish" -> river?.creel.orEmpty().filter { it.quality == "normal" }
            .sortedWith(compareBy<RiverCatch> { it.price }.thenBy { it.id }).take(count)
            .takeIf { it.size == count }?.let { FarmCoopDelivery(event, role.id, count, it.map(RiverCatch::id)) }
        "harvested", "processed" -> {
            val n = storage.filter { it.kind == role.kind && it.item == role.item && it.saleable && !it.giant &&
                (it.expiresAt == null || it.expiresAt > now) }.sumOf { it.count.toLong() }
            if (n < count) null else FarmCoopDelivery(event, role.id, count)
        }
        else -> null
    }
}

internal data class CoopClaimPrompt(val title: String, val description: String, val label: String)

internal fun FarmCoopHistory.claimPrompt(): CoopClaimPrompt? {
    if (mine <= 0 || claimed) return null
    val s = settlement
    if (s == null) return if (complete) CoopClaimPrompt("领取纪念奖励？",
        if (gift > 0) "领取本届装饰和税前 $gift 金币。" else "领取本届纪念装饰。", "领取奖励") else null
    if (s.version != 1 || !s.claimable) return null
    return when {
        s.status == "success" && complete -> CoopClaimPrompt("确认最终结算？", "领取本届纪念装饰和税前 ${s.successGift} 金币；领取后不能再交付本届物资。", "领取奖励")
        s.status == "fallback" && !complete -> CoopClaimPrompt("领取基础物资补偿？", "本届未达合作目标，按实际物资基础价值补偿税前 ${s.failureGift} 金币，不发放达标纪念装饰。领取后不可再次领取。", "领取补偿")
        else -> null
    }
}

private data class CoopConfirm(val title: String, val text: String,
    val eventClaim: Int? = null, val action: suspend FarmApi.() -> Response<FarmSnapshot>)

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun FarmCooperativePanel(farm: FarmSnapshot, api: FarmApi, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var count by rememberSaveable { mutableIntStateOf(1) }
    var data by remember { mutableStateOf<FarmCoop?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var load by remember { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<CoopConfirm?>(null) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(load, farm.receivedAtNanos) {
        error = null; loading = true
        try { data = farmBody(api.cooperative()) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = farmFeedback(e) }
        finally { loading = false }
    }
    val boardReady = !loading && error == null
    val earned = data?.history.orEmpty().filter { it.mine > 0 && (it.seals.isNotEmpty() || it.settlement != null) }.distinctBy { it.id }
    val actual = page.coerceIn(0, ((earned.size - 1).coerceAtLeast(0)) / 8)
    val displayed = earned.drop(actual * 8).take(8)
    val ids = displayed.map(FarmCoopHistory::id)
    val seals by produceState<Map<String, String>>(emptyMap(), tab, ids) {
        value = emptyMap()
        if (tab == 1 && ids.isNotEmpty()) {
            try {
                value = farmBody(api.coopSeals(ids)).filterValues { it.startsWith("data:image/webp;base64,") && it.length < 1_200_000 }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* History remains usable without its art. */ }
        }
    }
    val wave = rememberContentWave(true, data != null, key = tab)
    Column(Modifier.fillMaxWidth().heightIn(max = 550.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        GlassTabs(listOf("本届活动", "我的收藏", "装饰"), tab, { tab = it },
            farmGlyphs = listOf(FarmGlyph.Orders, FarmGlyph.Prize, FarmGlyph.Orchard))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error); GlyphTextButton({ load++ }) { Text("重试") } }
        if (data == null && error == null) QuietActivityDots(true)
        val current = data
        if (current != null) key(tab) {
            FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (tab == 0) {
                    val event = current.event
                    item("edition") { FarmGlassCard(Modifier.contentWave(wave, 0)) {
                        Text("第 ${event.edition} 届 · ${event.name}", style = MaterialTheme.typography.titleMedium)
                        Text(event.description)
                        Text("${event.season}季 · ${current.participants} 人参与 · ${farmClock(event.end)} 截止")
                        Text(if (current.complete) "已达到合作目标" else "完成 ${event.required} 个项目即可达标")
                        event.settlementPolicy?.takeIf { it.version == 1 }?.let {
                            Text("按实际物资基础价值 ${it.basePercent}% 返还，达标额外 ${it.teamBonusPercent}% · 每人本届税前上限 ${it.cap} 金币。", style = MaterialTheme.typography.bodySmall)
                            Text("未达标可在活动截止后领取基础补偿，领取即完成本届最终结算。", style = MaterialTheme.typography.labelSmall)
                        }
                        current.history.firstOrNull { it.id == event.id }?.settlement?.let { s ->
                            Text("本届已交基础价值 ${s.baseValue} · 预计达标 ${s.successGift} 金币（税前）", style = MaterialTheme.typography.bodySmall)
                        }
                        event.progressPolicy?.let {
                            Text("目标按近期实际参与人数调整，预计需 ${it.targetPeople} 位村民筹备。本届交付后目标固定。",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        GlassTabs(listOf("1 份", "3 份", "6 份"), listOf(1, 3, 6).indexOf(count).coerceAtLeast(0),
                            { count = listOf(1, 3, 6)[it] })
                    } }
                    items(event.roles.values.distinctBy(FarmCoopRole::id), key = { it.id }) { role -> FarmGlassCard {
                        val now = farm.nowSeconds()
                        val request = farm.coopDelivery(event.id, role, count, now)
                        val max = farm.coopMaxDelivery(role, now)
                        val finalized = event.settlementPolicy?.version == 1 && current.history.any { it.id == event.id && it.claimed }
                        val available = !busy && boardReady && now < event.end && !finalized
                        fun confirm(delivery: FarmCoopDelivery?) {
                            if (delivery != null) pending = CoopConfirm("确认捐赠？",
                                "送出 ${delivery.amount} 份${role.itemName.ifBlank { farmItemName(farm, role.item) }}，捐赠后不退回。") {
                                coopContribute(delivery)
                            }
                        }
                        Text(role.name, style = MaterialTheme.typography.titleSmall)
                        Text("${role.itemName.ifBlank { farmItemName(farm, role.item) }} · 全村 ${role.total}/${role.goal} · 我已交 ${role.mine}/${role.limit}")
                        Text(if (finalized) "奖励已最终结算，不能再交付。" else "本届个人剩余 ${(role.limit - role.mine).coerceAtLeast(0)} 份 · 单次可交 $max 份",
                            style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlyphFilledTonalButton({ confirm(request) }, enabled = available && request != null) { Text("捐赠 $count 份") }
                            if (max > 0 && max != count) GlyphTextButton({
                                confirm(farm.coopDelivery(event.id, role, max, farm.nowSeconds()))
                            }, enabled = available) { Text("交付最多 $max 份") }
                        }
                    } }
                } else if (tab == 1) {
                    if (displayed.isEmpty()) item("none") { Text("尚未获得纪念章。参与后才会显示对应届次。") }
                    items(displayed, key = { it.id }) { h -> FarmGlassCard {
                        Text("第 ${h.edition} 届 · ${h.name}", style = MaterialTheme.typography.titleMedium)
                        seals[h.id.toString()]?.let {
                            AsyncImage(it, "${h.name}纪念章", Modifier.size(70.dp), contentScale = ContentScale.Fit)
                        }
                        Text("贡献 ${h.mine} 份 · ${h.seals.map {
                            when (it) { "visit" -> "参与"; "harvest" -> "丰收"; "together" -> "同心"; else -> "纪念" }
                        }.joinToString("、")}")
                        h.settlement?.takeIf { it.version == 1 }?.let { s ->
                            Text("基础价值 ${s.baseValue} · 达标 ${s.successGift} · 未达标补偿 ${s.failureGift} 金币（税前）", style = MaterialTheme.typography.bodySmall)
                            if (s.status == "pending") Text("未达标，活动截止后可领取基础补偿。", style = MaterialTheme.typography.labelSmall)
                        }
                        h.claimPrompt()?.let { p -> GlyphButton({
                            pending = CoopConfirm(p.title, p.description, eventClaim=h.id) { coopClaim(FarmCoopClaim(h.id)) }
                        }, enabled = !busy && boardReady) { Text(p.label) } }
                        if (h.claimed) Text(h.settlement?.paid?.let { "已结算 $it 金币（税前）" } ?: "奖励已领取")
                    } }
                    if (earned.size > 8) item("pages") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlyphTextButton({ page = actual - 1 }, enabled = actual > 0) { Text("上一页") }
                            GlyphTextButton({ page = actual + 1 }, enabled = (actual + 1) * 8 < earned.size) { Text("下一页") }
                        }
                    }
                } else {
                    items(current.decorations.entries.sortedWith(compareBy({ it.value.slot }, { it.key })), key = { it.key }) { (id, decor) ->
                        val owned = id in farm.state.ownedDecorations
                        val placed = farm.state.decorations[decor.slot] == id
                        val old = farm.state.decorations[decor.slot]
                        FarmGlassCard {
                            Text(decor.name, style = MaterialTheme.typography.titleMedium)
                            Text(when { placed -> "当前展示"; owned -> "已收藏"; decor.price == null -> "活动纪念装饰"; else -> "${decor.price} 金币" })
                            if (owned) GlyphTextButton({
                                pending = CoopConfirm(if (placed) "收起装饰？" else "布置装饰？",
                                    if (placed) "保留收藏，只从菜园入口收起。"
                                    else if (old != null) "替换同一位置的原装饰，原装饰仍保留在收藏中。"
                                    else "将此装饰展示在菜园入口。") { equipFarmDecor(FarmDecorRequest(id, !placed)) }
                            }, enabled = !busy) { Text(if (placed) "收起" else "展示") }
                            else if (decor.price != null) GlyphFilledTonalButton({
                                pending = CoopConfirm("兑换装饰？", "花费 ${decor.price} 金币，收入收藏。") {
                                    buyFarmDecor(FarmDecorRequest(id))
                                }
                            }, enabled = !busy && farm.state.coins >= decor.price) { Text("兑换") }
                        }
                    }
                }
            }
        }
    }
    pending?.let { p -> FarmConfirmation(p.title, p.text, { pending = null }, {
        pending = null
        if (!busy && boardReady && (p.eventClaim == null || data?.history?.firstOrNull { it.id == p.eventClaim }?.claimPrompt()!=null)) submit(p.action)
    }) }
}


@Composable internal fun FarmCommissionPanel(farm: FarmSnapshot, api: FarmApi, busy: Boolean,
    submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    var value by remember { mutableStateOf<FarmCommission?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var count by rememberSaveable { mutableIntStateOf(1) }
    var confirm by remember { mutableStateOf<FarmCommissionSend?>(null) }
    LaunchedEffect(retry, farm.receivedAtNanos) {
        error = null
        try { value = farmBody(api.commission()) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = farmFeedback(e) }
    }
    FarmGlassCard {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error); GlyphTextButton({ retry++ }) { Text("重试") } }
        val plan = value
        if (plan == null) { if (error == null) QuietActivityDots(true); return@FarmGlassCard }
        val now = farm.nowSeconds()
        val material = plan.crop + "_normal"
        val stock = farm.storage.filter { it.kind == "harvested" && it.item == material && it.saleable &&
            !it.giant && !it.preserved && (it.expiresAt == null || it.expiresAt > now) }.sumOf { it.count.toLong() }
        val capacity = minOf(stock, (plan.playerLimit - plan.mine).toLong(), (plan.serverLimit - plan.units).toLong()).coerceAtLeast(0)
        Text(plan.name, style = MaterialTheme.typography.titleLarge)
        Text("全村 ${plan.units}/${plan.serverLimit} · ${plan.people} 人参与 · 个人 ${plan.mine}/${plan.playerLimit}")
        Text("基础价 ${plan.price} 金币 · 预估加成 ${plan.bonus}% · 我的预估 ${plan.estimate} 金币")
        Text(if (plan.settled) "本期已结算" else "${farmClock(plan.startsAt)} 开始 · ${farmClock(plan.endsAt)} 结束")
        if (plan.active && now < plan.endsAt) {
            Text("可提交 $capacity 份，只使用未留料、未保鲜的普通非巨大作物。")
            GlassTabs(listOf("1 份", "3 份", "5 份"), listOf(1, 3, 5).indexOf(count).coerceAtLeast(0), { count = listOf(1, 3, 5)[it] })
            GlyphFilledTonalButton({ confirm = FarmCommissionSend(plan.key, count) },
                enabled = !busy && count <= capacity) { Text("提交 $count 份") }
        }
        GlyphTextButton({ retry++ }, enabled = !busy) { Text("刷新委托") }
    }
    confirm?.let { req ->
        FarmConfirmation("确认提交委托？", "本次交出 ${req.amount} 份普通作物，截止后按实际委托结果结算。", { confirm = null }, {
            confirm = null
            if (!busy && value?.key == req.key) submit { submitCommission(req) }
        })
    }
}
