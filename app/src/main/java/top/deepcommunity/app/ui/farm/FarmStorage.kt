package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.*
import top.deepcommunity.app.core.designsystem.component.FeatheredLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.component.*
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.*

@Composable
private fun rememberWarehouseNow(farm: FarmSnapshot): Long {
    val now by produceState(farm.nowSeconds(), farm.receivedAtNanos, farm.storage) {
        while (true) {
            value = farm.nowSeconds()
            val untilChange = farm.storage.asSequence().mapNotNull(FarmStorageLot::expiresAt)
                .flatMap { sequenceOf(it, it - NEAR_EXPIRY_SECONDS) }
                .filter { it > value }.minOrNull()?.minus(value)?.coerceAtMost(15L) ?: 15L
            delay((untilChange * 1000L).coerceAtLeast(250L))
        }
    }
    return now
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BarnDetails(farm: FarmSnapshot, sale: BarnSaleState, ui: FarmUiState, vm: NativeFarmViewModel) {
    var selling by rememberSaveable { mutableStateOf(false) }
    var productMode by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(FarmBarnFilter.All) }
    var manyFirst by rememberSaveable { mutableStateOf(false) }
    var recycling by remember { mutableStateOf<SpoiledFarmItem?>(null) }
    val now = rememberWarehouseNow(farm)
    val busy = ui.busy || sale.loading
    val usable = remember(farm.storage, now, filter, selling, manyFirst) {
        farm.storage.filter { it.count > 0 && it.perishable && it.matchesBarn(filter, now) &&
            (!selling || it.saleableAt(now)) }
            .distinctBy(FarmStorageLot::id)
            .sortedWith((if (manyFirst) compareByDescending<FarmStorageLot> { it.count }
                else compareBy<FarmStorageLot> { it.expiresAt ?: Long.MAX_VALUE })
                .thenBy { it.expiresAt ?: Long.MAX_VALUE }.thenBy(FarmStorageLot::id))
    }
    var productSelection by remember(filter, selling, productMode) { mutableStateOf(emptySet<String>()) }
    val productScope = filter in listOf(FarmBarnFilter.Ambient, FarmBarnFilter.Cold, FarmBarnFilter.Near)
    val products = remember(usable) { usable.groupBy(FarmStorageLot::item).toSortedMap() }
    val activeProducts = productSelection.intersect(products.keys)
    LaunchedEffect(activeProducts) {
        if (productSelection != activeProducts) productSelection = activeProducts
    }
    val selectedIds = remember(sale.selection) { sale.selection.mapTo(hashSetOf(), FarmSaleLine::lotId) }
    val unaltered = remember(farm.storage, now, sale.selection) { farm.storage.unchangedSaleLines(sale.selection, now) }
    val invalidSelection = unaltered != sale.selection
    LaunchedEffect(invalidSelection, busy, unaltered) {
        if (invalidSelection && !busy) vm.revalidateSaleSelection()
    }
    val spoiled = remember(farm.state.spoiled) { farm.state.spoiled.farmSpoiledItems() }
    val cold = remember(farm.storage, now) { farm.storage.count { it.cold && it.expiryAt(now) != LotExpiry.Lapsed } }
    Column(Modifier.fillMaxWidth().heightIn(max = 600.dp).navigationBarsPadding()
        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FarmLocationHeading(FarmGlyph.Barn, if (selling) "仓库 · 批量出售" else "我的仓库",
            "冷藏 $cold/$FARM_COLD_SLOTS · ${farm.storage.size} 批库存")
        val status = ui.error ?: ui.message
        status?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = if (ui.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            GlyphTextButton(onClick = {
                selling = !selling
                if (selling && filter == FarmBarnFilter.Spoiled) filter = FarmBarnFilter.All
                if (!selling) {
                    productMode = false
                    vm.setSaleLots(emptySet())
                }
            }, enabled = !busy) { FarmActionLabel(if (selling) FarmGlyph.Barn else FarmGlyph.Market, if (selling) "查看库存" else "批量出售") }
            if (selling) GlyphTextButton(onClick = {
                productMode = !productMode
                vm.setSaleLots(emptySet())
                if (productMode && !productScope) filter = FarmBarnFilter.Ambient
            }, enabled = !busy) { Text(if (productMode) "按批次出售" else "按商品出售") }
            GlyphTextButton(onClick = vm::refresh, enabled = !busy) { FarmActionLabel(FarmGlyph.Refresh, "刷新库存") }
        }
        // List of filters scrolls with stock on a short display or with a large font.
        FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item("filters") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    FarmBarnFilter.entries.filter { if (selling && productMode) it in
                        listOf(FarmBarnFilter.Ambient, FarmBarnFilter.Cold, FarmBarnFilter.Near)
                        else !selling || it != FarmBarnFilter.Spoiled }.forEach { option ->
                        FilterChip(selected = filter == option, onClick = { filter = option },
                            label = { Text(if (option == FarmBarnFilter.Cold) "冷藏 $cold/$FARM_COLD_SLOTS" else option.label) })
                    }
                    GlyphTextButton(onClick = { manyFirst = !manyFirst }) {
                        FarmActionLabel(if (manyFirst) FarmGlyph.Barn else FarmGlyph.Clock, if (manyFirst) "排序：数量优先" else "排序：到期优先")
                    }
                }
            }
            if (selling && !productMode && selectedIds.isEmpty() && usable.isNotEmpty() &&
                filter in listOf(FarmBarnFilter.Ambient, FarmBarnFilter.Cold, FarmBarnFilter.Near)) {
                item("scoped") { ScopedSaleButton(farm, filter, vm, busy) }
            }
            if (selling && productMode) {
                item("product-help") {
                    Text("按商品选择本分区所有可售批次，无单次总数量限制；每千份按市场阶梯计价。", style = MaterialTheme.typography.bodySmall)
                    GlyphTextButton(enabled = !busy && products.isNotEmpty(), onClick = {
                        productSelection = if (activeProducts.size == products.size) emptySet()
                        else products.keys.take(1024).toSet()
                    }) { Text(if (activeProducts.size == products.size) "取消全选商品" else "全选商品") }
                }
                items(products.entries.toList(), key = { "product:${it.key}" }) { (id, lots) ->
                    val checked = id in activeProducts
                    FarmSelectableTile(checked, !busy && (checked || activeProducts.size < 1024), {
                        productSelection = if (checked) activeProducts - id else activeProducts + id
                    }, Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = null, enabled = !busy)
                            Column(Modifier.weight(1f)) {
                                Text(farmItemName(farm, id))
                                Text("${lots.size} 批可售", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("×${lots.sumOf { it.count.toLong() }}")
                        }
                    }
                }
            }
            if (selling && !productMode) item("batch-select") {
                val visibleIds = remember(usable) { usable.mapTo(linkedSetOf(), FarmStorageLot::id) }
                val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }
                val capacity = 1000 - selectedIds.size
                GlyphTextButton(enabled = !busy && (allSelected || capacity > 0 && visibleIds.any { it !in selectedIds }),
                    onClick = {
                        val ids = if (allSelected) selectedIds - visibleIds
                        else selectedIds + visibleIds.asSequence().filter { it !in selectedIds }.take(capacity).toList()
                        vm.setSaleLots(ids)
                    }) {
                    Text(if (allSelected) "取消本筛选选择" else if (visibleIds.size > capacity + visibleIds.count { it in selectedIds }) "选本筛选前 ${capacity.coerceAtLeast(0)} 批"
                    else "全选本筛选可售批次")
                }
            }
            if (usable.isEmpty() && (filter != FarmBarnFilter.Spoiled || spoiled.isEmpty())) item("empty-lots") {
                Text(when {
                    selling -> "本筛选没有可售批次。已留料、已绑定和已变质的库存不可出售。"
                    filter == FarmBarnFilter.Near -> "未来三天没有将到期的批次。"
                    filter == FarmBarnFilter.Spoiled -> "暂无到期记录。"
                    else -> "这个分区还没有库存批次。"
                }, style = MaterialTheme.typography.bodyMedium)
            }
            if (!selling || !productMode) items(usable, key = { "lot:${it.id}" }) { lot ->
                if (selling) {
                    val checked = lot.id in selectedIds
                    FarmSelectableTile(checked, !busy && (checked || selectedIds.size < 1000), { vm.toggleSaleLot(lot.id) },
                        Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = null, enabled = !busy, modifier = Modifier.padding(8.dp))
                            Column(Modifier.weight(1f).padding(vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(farmItemName(farm, lot.item))
                                LotExpiryLabel(lot, now)
                            }
                            Text("×${lot.count}", Modifier.padding(start = 8.dp))
                        }
                    }
                } else FarmGlassCard {
                    FarmInventoryLabel(FarmGlyph.Basket, "${farmItemName(farm, lot.item)} ×${lot.count}")
                    LotExpiryLabel(lot, now)
                    if (lot.expiryAt(now) == LotExpiry.Lapsed) {
                        Text("请刷新库存，确认转入已变质记录。", style = MaterialTheme.typography.bodySmall)
                    } else if (!lot.giant) {
                        FarmMarketTrendButton(api = vm.farmApi, itemId = lot.item, itemName = farmItemName(farm, lot.item))
                    }
                }
            }
            if (!selling && filter == FarmBarnFilter.Spoiled) {
                items(spoiled, key = { "spoiled:${it.key}" }) { row -> FarmGlassCard {
                    FarmInventoryLabel(FarmGlyph.Barn, "${farmItemName(farm, row.item)} ×${row.units}")
                    Text("已变质 · 不可作为新鲜库存出售", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                    GlyphTextButton(onClick = { recycling = row }, enabled = !busy) { FarmActionLabel(FarmGlyph.Refresh, "查看回收价") }
                } }
            }
            if (!selling && filter == FarmBarnFilter.All) {
                val barn = farm.state.barn
                // Older server snapshots may still expose aggregate stock without batch timestamps.
                val kinds = if (farm.storage.isEmpty() && spoiled.isEmpty())
                    listOf("种子" to barn.seeds, "收成" to barn.harvested, "加工品" to barn.processed, "道具" to barn.consumables)
                    else listOf("种子" to barn.seeds, "道具" to barn.consumables)
                kinds.forEach { (label, quantities) ->
                    val stock = quantities.filterValues { it > 0 }.entries.toList()
                    if (stock.isNotEmpty()) item("section:$label") { Text(label, style = MaterialTheme.typography.titleSmall) }
                    items(stock, key = { "$label:${it.key}" }) { (id, amount) ->
                        FarmGlassCard { FarmInventoryLabel(if (label == "种子") FarmGlyph.Seed else FarmGlyph.Basket,
                            "${farmItemName(farm, id)} ×$amount") }
                    }
                }
            }
        }
        if (selling && productMode && activeProducts.isNotEmpty()) {
            Text("已选 ${activeProducts.size} 种 · ${activeProducts.sumOf { id -> products[id].orEmpty().sumOf { it.count.toLong() } }} 份")
            ScopedSaleButton(farm, filter, vm, busy, selectedItems = activeProducts)
        }
        if (selling && !productMode && sale.selection.isNotEmpty()) {
            Text("已选 ${sale.selection.size} 批 · ${sale.selection.sumOf { it.amount.toLong() }} 份")
            val quote = sale.quote
            if (quote == null || invalidSelection) {
                GlyphButton(onClick = vm::previewSale, enabled = !busy && !invalidSelection, modifier = Modifier.fillMaxWidth()) {
                    Text(if (sale.loading) "正在估价…" else if (invalidSelection) "正在移除到期或变化批次…" else "查看批量报价")
                }
            } else {
                Text("总价 ${quote.gross} 金币 · 预计到账 ${quote.wallet} 金币")
                if (quote.tax > 0 || quote.reserve > 0 || quote.discount > 0 || quote.volumeDiscount > 0)
                    Text("税费 ${quote.tax} · 储备 ${quote.reserve} · 保鲜扣减 ${quote.discount} · 阶梯扣减 ${quote.volumeDiscount}", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlyphButton(onClick = vm::sell, enabled = !busy && quote.gross > 0) { FarmActionLabel(FarmGlyph.Market, "确认出售") }
                    GlyphTextButton(onClick = vm::cancelSaleQuote, enabled = !busy) { Text("取消报价") }
                }
            }
        }
    }
    recycling?.let { row -> FarmRecycleDialog(farm, row, vm.farmApi, busy,
        latestUnits = farm.state.spoiled[row.key] ?: 0, onDismiss = { recycling = null }, submit = vm::runModuleAction) }
}

@Composable
private fun LotExpiryLabel(lot: FarmStorageLot, now: Long) {
    val status = lot.expiryAt(now)
    val style = MaterialTheme.typography.bodySmall
    val colors = MaterialTheme.colorScheme
    val state = when (status) {
        LotExpiry.Lapsed -> "已到期"
        LotExpiry.Unknown -> "未提供到期时间"
        else -> lot.expiresAt?.let { farmExpiryText(it, now) }.orEmpty()
    }
    Text(state, style = style, color = when (status) {
        LotExpiry.Near -> colors.tertiary
        LotExpiry.Lapsed -> colors.error
        else -> colors.onSurfaceVariant
    })
    lot.expiresAt?.let { Text("预计 ${farmClock(it)} 到期（北京时间）", style = style, color = colors.onSurfaceVariant) }
    val conditions = buildList {
        add(if (lot.cold) "冷藏" else "常温")
        if (lot.preserved) add("已保鲜 · 售价九二折")
        if (!lot.reserved.isNullOrEmpty()) add("留料")
        if (lot.bound) add("绑定")
        if (lot.giant) add("巨大")
    }
    Text(conditions.joinToString(" · "), style = style, color = colors.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FarmStorageCarePanel(farm: FarmSnapshot, busy: Boolean, submit: (suspend FarmApi.() -> Response<FarmSnapshot>) -> Unit) {
    val coldOwned = "cold_storage" in farm.state.equipment
    val preservative = farm.state.barn.consumables["preservative"] ?: 0
    val now = rememberWarehouseNow(farm)
    val available = remember(farm.storage, now) { farm.storage.filter { it.perishable && it.count > 0 && it.expiryAt(now) != LotExpiry.Lapsed }
        .distinctBy(FarmStorageLot::id).sortedWith(compareBy<FarmStorageLot> { it.expiresAt ?: Long.MAX_VALUE }.thenBy(FarmStorageLot::id)) }
    val coldBatches = available.count(FarmStorageLot::cold)
    var scope by rememberSaveable { mutableStateOf(FarmBarnFilter.All) }
    val lots = available.filter { it.matchesBarn(scope, now) }
    var confirm by remember { mutableStateOf<Pair<FarmStorageLot, Boolean>?>(null) }
    Column(Modifier.fillMaxWidth().heightIn(max = 525.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("保鲜剂 ×$preservative · ${if (coldOwned) "冷藏柜 $coldBatches/$FARM_COLD_SLOTS 批" else "可在集市购置冷藏柜"}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FarmBarnFilter.entries.filter { it != FarmBarnFilter.Spoiled }.forEach { option ->
                FilterChip(selected = scope == option, onClick = { scope = option }, label = { Text(option.label) })
            }
        }
        if (lots.isEmpty()) Text("本筛选没有可整理的批次。")
        FeatheredLazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(lots, key = FarmStorageLot::id) { lot -> FarmGlassCard {
                Text("${farmItemName(farm, lot.item)} ×${lot.count}")
                LotExpiryLabel(lot, now)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!lot.preserved) GlyphTextButton({ confirm = lot to true }, enabled = !busy && preservative > 0) { FarmActionLabel(FarmGlyph.Shield, "保鲜") }
                    if (coldOwned) GlyphTextButton({ confirm = lot to false }, enabled = !busy && (lot.cold || coldBatches < FARM_COLD_SLOTS)) {
                        FarmActionLabel(FarmGlyph.Barn, if (lot.cold) "取回常温" else "移入冷藏")
                    }
                }
            } }
        }
    }
    confirm?.let { (lot, preserve) ->
        val moved = minOf(20, lot.count)
        FarmConfirmation(if (preserve) "为这批食材保鲜？" else "移动库存？",
            if (preserve) "用 1 份保鲜剂，最多处理 20 份，延长一半剩余保鲜时间。这些食材出售按市场价九二折。"
            else "将 $moved 份移到${if (lot.cold) "常温仓" else "冷藏柜"}。", { confirm = null }, {
            confirm = null
            if (!busy && farm.storage.any { it == lot && it.expiryAt(farm.nowSeconds()) != LotExpiry.Lapsed } &&
                (if (preserve) preservative > 0 else coldOwned && (lot.cold || coldBatches < FARM_COLD_SLOTS))) {
                submit { if (preserve) preserveLot(FarmLotRequest(lot.id)) else moveCold(FarmMoveCold(lot.id, moved, !lot.cold)) }
            }
        })
    }
}

@Composable
private fun ScopedSaleButton(farm: FarmSnapshot, filter: FarmBarnFilter, vm: NativeFarmViewModel, busy: Boolean,
    selectedItems: Set<String>? = null) {
    val scope = rememberCoroutineScope()
    var loading by remember(farm, filter, selectedItems) { mutableStateOf(false) }
    var error by remember(farm, filter, selectedItems) { mutableStateOf<String?>(null) }
    var offer by remember(farm, filter, selectedItems) { mutableStateOf<Pair<ScopedPreview, FarmSaleQuote>?>(null) }
    val session = remember(farm) { vm.farmSession() }
    GlyphTextButton(enabled = !busy && !loading, onClick = {
        if (loading) return@GlyphTextButton
        loading = true
        error = null
        scope.launch {
            try {
                val plan = withContext(Dispatchers.Default) { scopedPreview(farm.storage, filter, farm.nowSeconds(), selectedItems) }
                if (plan == null) { error = "所选库存已变化或没有可售商品，请重新选择"; return@launch }
                val result = vm.farmApi.previewScope(session, plan)
                val quote = result.body()
                if (result.isSuccessful && quote != null) offer = plan to quote
                else {
                    result.errorBody()?.close()
                    error = if (result.code() in listOf(404, 405)) "服务器暂不支持整区批售，仍可按批次选择。"
                        else "库存或报价已变化，请刷新仓库。"
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { error = "未取得报价，请检查网络后重试。" }
            finally { loading = false }
        }
    }) { Text(if (loading) "正在估价…" else if (selectedItems != null) "查看所选商品报价" else "整区估价 · ${filter.label}") }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    offer?.let { (plan, quote) ->
        GlassAlertDialog(onDismissRequest = { offer = null },
            title = { Text(if (selectedItems != null) "出售所选商品的全部可售库存？" else "出售「${filter.label}」全部可售库存？") },
            text = { Text("共 ${plan.items.size} 种、${plan.items.sumOf { it.amount }} 份。总价 ${quote.gross}，预计到账 ${quote.wallet} 金币。阶梯扣减 ${quote.volumeDiscount}。若库存改变或总价下跌，服务器将拒绝本次出售。") },
            confirmButton = { GlyphTextButton(enabled = !busy && quote.gross > 0, onClick = {
                offer = null
                if (selectedItems == null || plan.items.map { it.item_id }.toSet() == selectedItems)
                    vm.runModuleAction { sellScope(session, ScopedSale(plan.scope, plan.items, quote.gross)) }
            }) { Text(if (selectedItems != null) "确认出售所选商品" else "确认整区出售") } },
            dismissButton = { GlyphTextButton(onClick = { offer = null }) { Text("取消") } })
    }
}
