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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.*

@Serializable data class FarmBounty(val id: String, @SerialName("owner_id") val ownerId: String,
    val item: String, val remaining: Int, @SerialName("unit_reward") val unitReward: Int, val name: String)
@Serializable data class FarmBountyAction(@SerialName("bounty_id") val bountyId: String,
    val amount: Int = 1, @SerialName("request_id") val requestId: String? = null)

internal fun FarmSnapshot.bountyShortage(index: Int): Int {
    val order = state.orders.getOrNull(index) ?: return 0
    if (order.done || order.amount <= 0) return 0
    val hold = "${world.day}:${state.orderRound}:$index"
    val owned = storage.asSequence().filter { lot -> lot.kind == "harvested" &&
        lot.item.substringBeforeLast('_', "") == order.cropId &&
        (lot.reserved == null || lot.reserved == hold) }.sumOf { it.count.toLong() }
    return (order.amount - owned).coerceIn(0, order.amount.toLong()).toInt()
}
internal fun FarmSnapshot.bountyFillLimit(row: FarmBounty, viewer: String?): Int {
    if (viewer == null || !validFarmUuid(viewer) || !validFarmUuid(row.id) || !validFarmUuid(row.ownerId) ||
        viewer.equals(row.ownerId, true) || row.unitReward <= 0 || row.remaining <= 0) return 0
    val now = nowSeconds()
    val count = storage.asSequence().filter { lot -> lot.kind == "harvested" && lot.item == row.item + "_normal" &&
        !lot.giant && lot.saleable && (lot.expiresAt == null || lot.expiresAt > now) }.sumOf { it.count.toLong() }
    return minOf(20L, row.remaining.toLong(), count).toInt()
}
internal fun FarmBounty.belongsTo(viewer: String?): Boolean =
    viewer != null && validFarmUuid(viewer) && validFarmUuid(ownerId) && ownerId.equals(viewer, true)

private data class BountyConfirm(val title: String, val detail: String, val action: suspend FarmApi.() -> Response<FarmSnapshot>)

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun FarmBountyPanel(farm: FarmSnapshot, vm: NativeFarmViewModel, busy: Boolean) {
    val owner = vm.ownerId?.takeIf(::validFarmUuid)
    var tab by rememberSaveable(owner) { mutableIntStateOf(0) }
    var rows by remember(owner) { mutableStateOf<List<FarmBounty>?>(null) }
    var error by remember(owner) { mutableStateOf<String?>(null) }
    var loading by remember(owner) { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var confirm by remember(owner, farm.world.day, farm.state.orderRound) { mutableStateOf<BountyConfirm?>(null) }
    var fill by remember(owner, farm.world.day) { mutableStateOf<FarmBounty?>(null) }
    var count by remember { mutableIntStateOf(1) }
    LaunchedEffect(owner, farm.receivedAtNanos, refresh, busy) {
        if (busy || owner == null) return@LaunchedEffect
        loading = true
        error = null
        try {
            rows = farmBody(vm.farmApi.bountyBoard()).filter { validFarmUuid(it.id) && validFarmUuid(it.ownerId) }
                .distinctBy(FarmBounty::id)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = farmFeedback(e) }
        finally { loading = false }
    }
    val wave = rememberContentWave(true, true, key = tab)
    val enabled = !busy && owner != null
    val canUseBoard = enabled && !loading && error == null
    val displayed = rows.orEmpty().filter { tab != 2 || it.belongsTo(owner) }
    fun name(id: String) = farmItemName(farm, id)
    Column(Modifier.fillMaxWidth().heightIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassTabs(listOf("缺料订单", "悬赏大厅", "我发布的"), tab, { tab = it })
        if (owner == null) Text("未识别当前账号，请重新打开菜园。")
        if (tab != 0) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("交付普通材料，奖励按实际结算。", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            QuietActivityDots(loading)
            GlyphTextButton({ refresh++ }, enabled = !busy && !loading && owner != null) { FarmActionLabel(FarmGlyph.Refresh, "刷新") }
        }
        if (tab != 0) error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        key(tab) {
            FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (tab == 0) {
                    val missing = farm.state.orders.take(3).mapIndexedNotNull { index, order ->
                        farm.bountyShortage(index).takeIf { it > 0 }?.let { Triple(index, order, it) }
                    }
                    if (missing.isEmpty()) item("none") { Text("暂无缺料订单。") }
                    items(missing, key = { "order:${farm.world.day}:${farm.state.orderRound}:${it.first}" }) { (i, order, short) ->
                        val unit = farm.catalog[order.cropId]?.bountyUnitPrice ?: 0
                        val estimate = unit.toLong() * short
                        FarmGlassCard(Modifier.contentWave(wave, i)) {
                            Text("${order.title} · ${name(order.cropId)}", style = MaterialTheme.typography.titleMedium)
                            Text("第 ${farm.state.orderRound + 1} 轮 · 缺 $short/${order.amount} 份")
                            when {
                                i in farm.ordersWithBounty -> GlyphTextButton({ tab = 2 }) { Text("查看已发布") }
                                unit <= 0 -> Text("暂未收到服务端报价，请刷新菜园。")
                                else -> {
                                    Text("每份 $unit 金币 · 预计托管 $estimate 金币")
                                    GlyphFilledTonalButton({
                                        val req = FarmOrderRequest(i, farm.world.day, farm.state.orderRound)
                                        confirm = BountyConfirm("发布订单悬赏？",
                                            "预计托管 $estimate 金币。若库存变化，按提交时实际缺口扣款，本单最多 ${unit.toLong() * order.amount} 金币。交付所得会自动留给本订单。") { bountyPublish(req) }
                                    }, enabled = enabled && farm.state.coins >= estimate) { Text(if (farm.state.coins >= estimate) "发布悬赏" else "金币不足") }
                                }
                            }
                        }
                    }
                } else {
                    if (rows != null && displayed.isEmpty()) item("none") { Text("没有开放中的悬赏。") }
                    items(displayed, key = FarmBounty::id) { row -> FarmGlassCard(Modifier.contentWave(wave, 0)) {
                        Text("${row.name} · ${name(row.item)}", style = MaterialTheme.typography.titleMedium)
                        Text("还缺 ${row.remaining} 份 · 每份奖励 ${row.unitReward} 金币")
                        if (row.belongsTo(owner)) {
                            GlyphTextButton({
                                confirm = BountyConfirm("撤回这笔悬赏？", "已交付材料不受影响，剩余未成交部分的托管金币会退回。") {
                                    bountyCancel(FarmBountyAction(row.id))
                                }
                            }, enabled = canUseBoard) { Text("撤回并退款") }
                        } else {
                            val available = farm.bountyFillLimit(row, owner)
                            GlyphFilledTonalButton({ count = 1; fill = row }, enabled = canUseBoard && available > 0) {
                                Text(if (available > 0) "交付材料" else "普通材料不足")
                            }
                        }
                    } }
                }
            }
        }
    }
    fill?.let { wanted ->
        val row = rows.orEmpty().firstOrNull { it.id == wanted.id && it.ownerId == wanted.ownerId &&
            it.item == wanted.item && it.unitReward == wanted.unitReward }
        val limit = row?.let { farm.bountyFillLimit(it, owner) } ?: 0
        val amount = count.coerceIn(1, maxOf(1, limit))
        GlassAlertDialog(onDismissRequest = { fill = null }, title = { Text("交付${name(wanted.item)}？") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(if (limit > 0) "交出 $amount 份普通材料，奖励 ${wanted.unitReward.toLong() * amount} 金币（结算前）。"
                    else "悬赏或库存已变化，请刷新再试。")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    GlyphTextButton({ count = amount - 1 }, enabled = canUseBoard && amount > 1) { Text("减一") }
                    GlyphTextButton({ count = amount + 1 }, enabled = canUseBoard && amount < limit) { Text("加一") }
                    GlyphTextButton({ count = limit }, enabled = canUseBoard && limit > 0) { Text("最多 $limit 份") }
                }
            } }, confirmButton = { GlyphButton({
                fill = null
                if (canUseBoard && row != null && limit > 0) vm.deliverBounty(row, amount)
            }, enabled = canUseBoard && row != null && limit > 0) { Text("确认交付") } },
            dismissButton = { LiquidDialogButton("取消", false, { fill = null }) }, emphasis = ModalGlassEmphasis.Reading)
    }
    confirm?.let { p -> FarmConfirmation(p.title, p.detail, { confirm = null }, {
        confirm = null
        if (enabled) vm.runModuleAction(p.action)
    }) }
}
