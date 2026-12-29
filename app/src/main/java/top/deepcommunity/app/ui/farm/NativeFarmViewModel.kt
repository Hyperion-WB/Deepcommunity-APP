package top.deepcommunity.app.ui.farm

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import java.util.UUID
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import retrofit2.Response
import top.deepcommunity.app.data.api.FarmApi
import top.deepcommunity.app.data.model.*
import javax.inject.Inject

data class SowingState(
    val zone: FarmZone,
    val plotIds: List<Int>,
    val batch: Boolean = false,
    val seedId: String? = null,
    val quote: FarmSowingQuote? = null,
    val loading: Boolean = false,
    val error: String? = null
)

data class BarnSaleState(
    val selection: List<FarmSaleLine> = emptyList(),
    val quote: FarmSaleQuote? = null,
    val loading: Boolean = false
)

data class FarmHarvestReceipt(val plotIds: Set<Int>, val timeMs: Long)

data class FarmUiState(
    val farm: FarmSnapshot? = null,
    val harvestReceipt: FarmHarvestReceipt? = null,
    val busy: Boolean = false,
    val selected: Int? = null,
    val barnSale: BarnSaleState? = null,
    val sowing: SowingState? = null,
    val message: String? = null,
    val error: String? = null,
    val needsRefresh: Boolean = false
)

@HiltViewModel
class NativeFarmViewModel @Inject constructor(
    private val api: FarmApi,
    internal val farmChatApi: top.deepcommunity.app.data.api.ChatApi,
    private val auth: top.deepcommunity.app.data.repository.AuthRepository,
    private val tokens: top.deepcommunity.app.core.network.TokenManager,
    private val saved: SavedStateHandle
) : ViewModel() {
    private val mutable = MutableStateFlow(FarmUiState())
    val ui = mutable.asStateFlow()
    internal val scratch = ScratchController(api, saved,
        { if (tokens.isLoggedIn.value) farmSession() else null }, { ownerId }, viewModelScope, ::refresh)
    private var quoteJob: Job? = null
    private var saleJob: Job? = null
    private var lastSync = 0L

    fun refreshIfStale() {
        if (!mutable.value.needsRefresh && (mutable.value.farm == null ||
                SystemClock.elapsedRealtime() - lastSync > 25_000)) refresh()
    }

    fun refresh() = request(readOnly = true) { api.me() }

    fun select(id: Int) {
        if (mutable.value.busy) return
        quoteJob?.cancel()
        saleJob?.cancel()
        mutable.update { it.copy(selected = id, sowing = null, barnSale = null, error = null, message = null) }
    }

    fun closePlot() {
        if (mutable.value.busy) return
        quoteJob?.cancel()
        mutable.update { it.copy(selected = null, sowing = null) }
    }

    fun action(plot: FarmPlot, action: FarmAction) {
        val data = mutable.value.farm ?: return
        if (action !in plot.actions(data.jail?.case != null, "tea_shears" in data.state.equipment) ||
            !data.state.unlocked(plot) || mutable.value.busy) return
        if (action == FarmAction.Plant) {
            mutable.update { it.copy(sowing = SowingState(plot.zone, listOf(plot.id)), error = null) }
        } else {
            request(harvestIds = if (action == FarmAction.Harvest) setOf(plot.id) else emptySet()) {
                api.plot(FarmPlotRequest(action.wire, plot.id))
            }
        }
    }

    fun harvestAll() {
        val farm = mutable.value.farm ?: return
        val shears = "tea_shears" in farm.state.equipment
        val ids = farm.state.plots.filter {
            farm.state.unlocked(it) && FarmAction.Harvest in it.actions(farm.jail?.case != null, shears)
        }.mapTo(hashSetOf(), FarmPlot::id)
        if (ids.isEmpty()) return
        request(harvestIds = ids) { api.batch(FarmBatchRequest("harvest")) }
    }

    internal fun clearHarvestSelectionFeedback() {
        mutable.update { if (it.busy) it else it.copy(message = null, error = null) }
    }

    fun harvestSelection(zone: FarmZone, selected: List<Int>) {
        val original = ui.value.farm ?: return
        val plots = original.harvestablePlots(zone).filter { it.id in selected }
        if (plots.isEmpty() || plots.size != selected.toSet().size) return
        // The deployed API supports all-or-one only. Never send the global harvest
        // for a subset. On partial success, retain the latest confirmed farm and stop.
        request(harvestIds = plots.mapTo(hashSetOf(), FarmPlot::id)) {
            var latest = original
            var confirmed = 0
            var reason: String? = null
            for (plot in plots) {
                val pending = latest.harvestablePlots(zone).firstOrNull { it.id == plot.id }
                if (pending == null || pending.crop != plot.crop || pending.plantedAt != plot.plantedAt) {
                    reason = "地块状态已变，请重新选择。"
                    break
                }
                try {
                    latest = checked(api.plot(FarmPlotRequest("harvest", plot.id)))
                    confirmed++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (confirmed == 0) throw e
                    if (e !is FarmRejected || e.uncertain) throw FarmRejected(
                        "前 $confirmed 块已确认收获；本次其余结果待核对。", uncertain = true)
                    reason = feedback(e)
                    break
                }
            }
            if (confirmed == 0 && reason != null) throw FarmRejected(reason)
            Response.success(latest.copy(message = when {
                reason != null -> "已确认收获 $confirmed 块，剩余操作已暂停：$reason"
                else -> "已收获 $confirmed 块"
            }))
        }
    }

    internal fun farmSession() = top.deepcommunity.app.core.network.EditorSession(tokens.chatSessionGeneration.value)
    internal val farmApi: FarmApi get() = api
    internal val ownerId: String? get() = auth.getSavedUser()?.id
    internal fun runModuleAction(op: suspend FarmApi.() -> Response<FarmSnapshot>) = request { api.op() }
    internal fun deliverBounty(row: FarmBounty, amount: Int) {
        val user = ownerId ?: return
        val farm = ui.value.farm ?: return
        if (ui.value.busy || amount !in 1..farm.bountyFillLimit(row, user)) return
        val slot = listOf(user, farm.world.day, row.id, amount).joinToString(":")
        val pending = saved.get<ArrayList<String>>("farm.bounty.pending").orEmpty().toMutableList()
        val receipt = pending.firstOrNull { it.startsWith("$slot|") }?.substringAfter("|") ?: UUID.randomUUID().toString()
        if (pending.none { it.startsWith("$slot|") }) {
            pending += "$slot|$receipt"
            saved["farm.bounty.pending"] = ArrayList(pending.takeLast(64))
        }
        request {
            api.bountyFill(FarmBountyAction(row.id, amount, receipt)).also { response ->
                if (response.isSuccessful && response.body() != null) {
                    val savedAttempts = saved.get<ArrayList<String>>("farm.bounty.pending").orEmpty()
                    saved["farm.bounty.pending"] = ArrayList(savedAttempts.filterNot { it.startsWith("$slot|") })
                }
            }
        }
    }

    fun orchardAction(action: FarmOrchardRequest, expectedFarm: FarmSnapshot, expectedOwner: String?) {
        val current = mutable.value.farm
        // A dialog may be confirmed before Compose displays a newer snapshot.
        // Reject stale UI even in that short interval, and never reuse another account's selection.
        if (current?.matchesOrchardConfirmation(expectedFarm, expectedOwner, ownerId, action) != true) {
            mutable.update { it.copy(error = "果树、库存或账户状态已更新，请重新确认后操作。") }
            return
        }
        request { api.orchardAction(action) }
    }
    fun harvestOrchard() = request { api.harvestOrchard() }

    fun batchCare(action: String) {
        val data = ui.value.farm ?: return
        val tool = FarmQuickCare.fromWire(action) ?: return
        if (data.quickCareAvailability(tool).available) request { api.batch(FarmBatchRequest(tool.wire)) }
    }

    internal fun applySupply(plotId: Int, choice: PlotSupply) {
        val farm = ui.value.farm ?: return
        val plot = farm.state.plots.firstOrNull { it.id == plotId } ?: return
        if (choice !in farm.plotSupplies(plot, farm.nowSeconds())) return
        request { api.plot(FarmPlotRequest(choice.verb, plotId, itemId = choice.id)) }
    }

    fun shovel(plot: FarmPlot) {
        val current = ui.value.farm?.state?.plots?.firstOrNull { it.id == plot.id } ?: return
        val plantedAt = plot.plantedAt?.takeIf { it > 0 } ?: return
        if (current != plot || plot.crop == null || plot.ready || plot.evil || plot.rotten || plot.withered) return
        request { api.plot(FarmPlotRequest("shovel", plot.id, plot.crop, plantedAt = plantedAt)) }
    }

    fun grandpa() {
        val data = ui.value.farm ?: return
        if (data.state.grandpaDay != data.world.day) request { api.grandpa() }
    }

    fun beginBatchSowing(zone: FarmZone) {
        val state = mutable.value
        if (state.busy || state.farm?.sowingPlots(zone).isNullOrEmpty()) return
        quoteJob?.cancel()
        saleJob?.cancel()
        mutable.update { it.copy(selected = null, sowing = SowingState(zone, emptyList(), batch = true),
            barnSale = null, error = null, message = null) }
    }

    fun toggleSowingPlot(id: Int) {
        val selected = mutable.value.sowing?.plotIds ?: return
        setSowingPlots(if (id in selected) selected - id else selected + id)
    }

    fun setSowingPlots(ids: List<Int>) {
        val state = mutable.value
        val sow = state.sowing ?: return
        if (state.busy || !sow.batch) return
        val offered = state.farm?.sowingPlots(sow.zone).orEmpty().mapTo(hashSetOf()) { it.id }
        val valid = ids.distinct().filter { it in offered }.sorted()
        if (valid == sow.plotIds) return
        quoteJob?.cancel()
        mutable.update { it.copy(sowing = sow.copy(plotIds = valid, quote = null, loading = false, error = null), error = null) }
        sow.seedId?.let { if (valid.isNotEmpty()) chooseSeed(it) }
    }

    fun chooseSeed(seed: String) {
        val current = mutable.value.sowing ?: return
        if (mutable.value.busy || current.plotIds.isEmpty()) return
        quoteJob?.cancel()
        val pending = current.copy(seedId = seed, quote = null, loading = true, error = null)
        mutable.update { it.copy(sowing = pending, error = null) }
        quoteJob = viewModelScope.launch {
            try {
                if (pending.batch) kotlinx.coroutines.delay(130)
                val quote = checked(api.preview(seed, pending.plotIds))
                mutable.update { if (it.sowing === pending) it.copy(sowing = pending.copy(quote = quote, loading = false)) else it }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                mutable.update { if (it.sowing === pending) it.copy(sowing = pending.copy(error = feedback(e), loading = false)) else it }
            }
        }
    }

    fun plant() {
        val sow = mutable.value.sowing ?: return
        val seed = sow.seedId ?: return
        val quote = sow.quote ?: return
        if (sow.loading || sow.plotIds.isEmpty() || quote.missing != 0 || quote.blocked.isNotBlank() ||
            quote.needed?.let { it != sow.plotIds.size } == true) return
        request(closeSowing = true) {
            if (sow.plotIds.size == 1) api.plot(FarmPlotRequest("plant", sow.plotIds.single(), seed))
            else api.plantSelection(FarmPlotSelection(sow.plotIds, seed))
        }
    }

    fun buy() {
        val sow = mutable.value.sowing ?: return
        val seed = sow.seedId ?: return
        if (sow.loading) return
        val body = sow.quote?.buyRequest(sow.plotIds, seed) ?: return
        request(then = { chooseSeed(seed) }) { api.buy(body) }
    }

    fun openBarn() {
        if (mutable.value.busy) return
        saleJob?.cancel()
        quoteJob?.cancel()
        mutable.update { it.copy(barnSale = BarnSaleState(), selected = null, sowing = null, error = null, message = null) }
    }

    fun closeBarn() {
        if (mutable.value.busy) return
        saleJob?.cancel()
        mutable.update { it.copy(barnSale = null) }
    }

    fun setSaleLots(ids: Set<String>) {
        val state = mutable.value
        if (state.busy || state.barnSale == null || state.barnSale.loading) return
        val farm = state.farm ?: return
        val selection = farm.storage.saleLines(ids, farm.nowSeconds())
        if (selection == state.barnSale.selection) return
        mutable.update { it.copy(barnSale = BarnSaleState(selection), error = null, message = null) }
    }

    fun toggleSaleLot(id: String) {
        val ids = mutable.value.barnSale?.selection?.mapTo(hashSetOf(), FarmSaleLine::lotId) ?: return
        setSaleLots(if (id in ids) ids - id else ids + id)
    }

    fun previewSale() {
        val state = mutable.value
        val sale = state.barnSale ?: return
        if (state.busy || sale.loading || sale.selection.isEmpty()) return
        if (!ensureCurrentSale(state, sale)) return
        saleJob?.cancel()
        val pending = sale.copy(quote = null, loading = true)
        mutable.update { it.copy(barnSale = pending, error = null, message = null) }
        saleJob = viewModelScope.launch {
            try {
                val quote = checked(api.previewSale(FarmSalePreview(sale.selection)))
                mutable.update { if (it.barnSale === pending) it.copy(barnSale = sale.copy(quote = quote)) else it }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                mutable.update { if (it.barnSale === pending) it.copy(barnSale = sale, error = feedback(e)) else it }
            }
        }
    }

    fun sell() {
        val state = mutable.value
        val sale = state.barnSale ?: return
        val amount = sale.quote?.gross?.takeIf { it > 0 } ?: return
        if (state.busy || sale.loading || sale.selection.isEmpty() || !ensureCurrentSale(state, sale)) return
        request(saleCompleted = true) { api.sell(FarmSaleRequest(sale.selection, amount)) }
    }

    internal fun revalidateSaleSelection() {
        val state = mutable.value
        val sale = state.barnSale ?: return
        if (!state.busy && !sale.loading && sale.selection.isNotEmpty()) ensureCurrentSale(state, sale)
    }

    private fun ensureCurrentSale(state: FarmUiState, sale: BarnSaleState): Boolean {
        val farm = state.farm ?: return false
        if (farm.storage.keepsSaleSelection(sale.selection, farm.nowSeconds())) return true
        mutable.update { old ->
            old.copy(
                barnSale = BarnSaleState(farm.storage.unchangedSaleLines(sale.selection, farm.nowSeconds())),
                error = "部分批次已到期或数量变动，已保留其他勾选，请重新估价。"
            )
        }
        return false
    }

    fun cancelSaleQuote() {
        if (mutable.value.busy) return
        mutable.update { state -> state.copy(barnSale = state.barnSale?.copy(quote = null)) }
    }

    private fun request(closeSowing: Boolean = false, saleCompleted: Boolean = false,
        then: (() -> Unit)? = null, harvestIds: Set<Int> = emptySet(), readOnly: Boolean = false,
        run: suspend () -> Response<FarmSnapshot>) {
        val initial = mutable.value
        if (initial.busy || (initial.needsRefresh && !readOnly)) return
        val owner = ownerId ?: run { mutable.update { it.copy(error = "请先登录社区后再打开菜园。") }; return }
        quoteJob?.cancel()
        saleJob?.cancel()
        mutable.update { it.copy(busy = true, message = null, error = null, harvestReceipt = null,
            sowing = it.sowing?.copy(quote = null, loading = false),
            barnSale = it.barnSale?.copy(quote = null, loading = false)) }
        viewModelScope.launch {
            try {
                if (ownerId != owner) {
                    lastSync = 0L
                    mutable.value = FarmUiState()
                    return@launch
                }
                val fresh = checked(run())
                // Never apply an old-account snapshot to a new login.
                if (ownerId != owner) {
                    lastSync = 0L
                    mutable.value = FarmUiState()
                    return@launch
                }
                lastSync = SystemClock.elapsedRealtime()
                mutable.update { current ->
                    val old = current.farm
                    val merged = if (old == null) fresh else fresh.copy(
                        catalog = fresh.catalog.ifEmpty { old.catalog }, recipes = fresh.recipes.ifEmpty { old.recipes }
                    )
                    val existing = current.barnSale
                    val kept = existing?.let { merged.storage.unchangedSaleLines(it.selection, merged.nowSeconds()) }
                    val selectionChanged = existing != null && kept != existing.selection
                    val harvested = if (old != null && harvestIds.isNotEmpty()) {
                        val before = old.state.plots.filter { it.id in harvestIds && it.ready }.associateBy(FarmPlot::id)
                        fresh.state.plots.filter { after ->
                            before[after.id]?.let { prior ->
                                !after.evil && !after.rotten && !after.withered &&
                                    (!after.ready || prior.crop != after.crop || prior.plantedAt != after.plantedAt)
                            } == true
                        }.mapTo(hashSetOf(), FarmPlot::id)
                    } else emptySet()
                    current.copy(farm = merged, busy = false, needsRefresh = false,
                        message = if (initial.needsRefresh && readOnly) "已读取当前菜园账本。请核对地块、余额和库存后再决定是否重新操作。" else
                            fresh.message ?: "已收获 ${harvested.size} 块地".takeIf { harvested.isNotEmpty() },
                        harvestReceipt = if (harvested.isEmpty()) null else FarmHarvestReceipt(harvested, lastSync),
                        error = "部分批次已到期或数量变动，已保留其他勾选。".takeIf { selectionChanged && !saleCompleted },
                        barnSale = if (saleCompleted) BarnSaleState() else if (selectionChanged) BarnSaleState(kept.orEmpty()) else existing,
                        sowing = if (closeSowing) null else current.sowing)
                }
                then?.invoke()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (ownerId != owner) {
                    lastSync = 0L
                    mutable.value = FarmUiState()
                    return@launch
                }
                // Farm has no universal idempotency/fencing endpoint. Do not retry
                // an ambiguous mutation automatically; invalidate all spending quotes.
                val uncertain = !readOnly && (e !is FarmRejected || e.uncertain)
                mutable.update {
                    it.copy(busy = false, needsRefresh = it.needsRefresh || uncertain,
                        sowing = if (uncertain) null else it.sowing,
                        selected = if (uncertain) null else it.selected,
                        barnSale = if (uncertain) null else it.barnSale,
                        error = if (uncertain) "操作结果待核对。请先读取当前菜园账本，确认变化后再操作；不会自动重发。"
                            else feedback(e))
                }
            }
        }
    }

    private fun <T> checked(reply: Response<T>): T {
        if (reply.isSuccessful) return reply.body() ?: throw FarmRejected("菜园返回了空数据。", uncertain = true)
        val detail = runCatching {
            Json.parseToJsonElement(reply.errorBody()?.string().orEmpty()).jsonObject["detail"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()?.takeIf { it.isNotBlank() && it.length <= 180 }
        throw FarmRejected(detail ?: "当前未能操作，请稍后重试。", uncertain = !isFarmDefinitiveRejection(reply.code()))
    }
    private fun feedback(e: Exception) = if (e is FarmRejected) e.message.orEmpty() else "菜园连接失败，请检查网络后重试。"
    private class FarmRejected(message: String, val uncertain: Boolean = false) : Exception(message)
}

internal fun isFarmDefinitiveRejection(status: Int): Boolean =
    status in setOf(400, 401, 403, 404, 409, 413, 422)

internal fun FarmSnapshot.harvestablePlots(zone: FarmZone): List<FarmPlot> {
    val shears = "tea_shears" in state.equipment
    return visibleFields(zone).filter { FarmAction.Harvest in it.actions(jail?.case != null, shears) }
}
