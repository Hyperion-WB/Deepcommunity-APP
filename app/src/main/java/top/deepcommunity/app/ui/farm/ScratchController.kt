package top.deepcommunity.app.ui.farm

import androidx.lifecycle.SavedStateHandle
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import retrofit2.Response
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.api.ScratchApi
import top.deepcommunity.app.data.model.GroupRoomDto

@Serializable data class ScratchPurchase(val request_id: String, val price: Int, val rules_version: Int,
    val quantity: Int = 1)
@Serializable data class ScratchCell(val number: Int? = null, val prize: Long? = null)
@Serializable data class ScratchOdds(val multiplier: Double, val bps: Int)
@Serializable data class ScratchTier(val price: Int, val cells: Int, val maximum: Long, val return_bps: Int,
    val daily_limit: Int? = null, val odds: List<ScratchOdds> = emptyList())
@Serializable data class ScratchTicket(
    val id: String, val price: Int, val winning_numbers: List<Int>, val cells: List<ScratchCell>,
    val net: Long? = null, val matches: Int? = null, val revealed: Boolean,
    val scratched: List<Int> = emptyList(), val batch_id: String? = null, val batch_index: Int? = null,
    val multiplier: Double? = null, val gross: Long? = null
) {
    // The old API used zero placeholders, and future versions may use null.
    // Never infer a reveal from the local gesture, nonzero payload or lucky number.
    fun isCellOpen(index: Int): Boolean = cells.getOrNull(index)?.let {
        (revealed || index in scratched) && it.number != null && it.number > 0 && it.prize != null
    } == true
    val shareable: Boolean get() = revealed && (net ?: 0) > price
}
@Serializable data class ScratchBatch(val id: String, val price: Int, val quantity: Int,
    val tickets: List<ScratchTicket>, val remaining: Int)
@Serializable data class ScratchBadge(val code: String, val name: String, val description: String = "",
    val unlocked: Boolean = false)
@Serializable data class ScratchStatus(
    val rules_version: Int, val tiers: List<ScratchTier>, val balance: Long, val counts: Map<String, Int>,
    val spent: Long, val daily_cap: Long, val per_tier: Int, val minimum_balance: Long,
    val pending: ScratchTicket? = null, val ticket: ScratchTicket? = null,
    val history: List<ScratchTicket> = emptyList(), val day: Long? = null,
    val batch: ScratchBatch? = null, val badges: List<ScratchBadge> = emptyList()
) {
    fun remaining(price: Int): Int {
        val tier = tiers.find { it.price == price && price > 0 } ?: return 0
        val limit = (tier.daily_limit ?: per_tier).coerceAtLeast(0)
        return (limit - (counts[price.toString()] ?: 0).coerceAtLeast(0)).coerceAtLeast(0)
    }
    fun maxQuantity(price: Int): Int {
        if (price <= 0 || rules_version < 1 || pending != null || (batch?.remaining ?: 0) > 0) return 0
        val byQuota = ((daily_cap - spent).coerceAtLeast(0) / price).coerceAtMost(50).toInt()
        val byBalance = ((balance - minimum_balance).coerceAtLeast(0) / price).coerceAtMost(50).toInt()
        return minOf(remaining(price), byQuota, byBalance, 50)
    }
    fun canBuy(price: Int, quantity: Int = 1) = quantity in 1..maxQuantity(price)
    fun containsReceipt(order: ScratchPurchase): Boolean {
        if (order.quantity > 1) {
            return batch?.let { it.id == order.request_id && it.price == order.price &&
                it.quantity == order.quantity } == true ||
                // The server's first ticket UUID equals the requested batch UUID.
                (listOfNotNull(ticket, pending) + history).any {
                    it.id == order.request_id && it.price == order.price && it.batch_id == order.request_id
                }
        }
        return (listOfNotNull(ticket, pending) + history).any {
            it.id == order.request_id && it.price == order.price && it.batch_id == null
        }
    }
    fun findReceipt(id: String): ScratchTicket? =
        (listOfNotNull(pending, ticket) + batch?.tickets.orEmpty() + history).firstOrNull { it.id == id }
    fun patchCellReply(fresh: ScratchTicket): ScratchStatus = copy(
        pending = if (pending?.id == fresh.id) fresh else pending,
        ticket = if (ticket?.id == fresh.id) fresh else ticket,
        history = history.map { if (it.id == fresh.id) fresh else it },
        batch = batch?.copy(tickets = batch.tickets.map { if (it.id == fresh.id) fresh else it })
    )
}
@Serializable data class ScratchCells(val indices: List<Int>)
@Serializable data class ScratchCellReply(val ticket: ScratchTicket, val dashboard: ScratchStatus? = null)
@Serializable data class ScratchShare(val room_id: String)
@Serializable data class ScratchShareResult(val message: String, val id: String? = null)

private const val BeijingDayMs = 86_400_000L
private const val BeijingOffsetMs = 8 * 3_600_000L
internal fun scratchDay(now: Long): Long = Math.floorDiv(now + BeijingOffsetMs, BeijingDayMs)
internal fun scratchMidnightDelay(now: Long): Long =
    (BeijingDayMs - Math.floorMod(now + BeijingOffsetMs, BeijingDayMs)).coerceAtLeast(1L)
internal fun scratchMasks(count: Int, stored: LongArray?): LongArray =
    LongArray(count.coerceIn(0, 64)) { index -> stored?.getOrNull(index)?.and(0xffffffffL) ?: 0L }
internal data class ScratchState(val status: ScratchStatus? = null, val busy: Boolean = false,
    val error: String? = null, val uncertain: ScratchPurchase? = null, val quotaFresh: Boolean = false)

// Only the server generates, uncovers and settles tickets. Buying debits once;
// a settled reveal response (or authoritative read) is the only payout display.
internal class ScratchController(
    private val api: ScratchApi, private val saved: SavedStateHandle, private val login: () -> EditorSession?,
    private val account: () -> String?, private val scope: CoroutineScope, private val sync: () -> Unit,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val owner = account()
    private val session = login() ?: EditorSession(-1L)
    private val key = "scratch-order-$owner"
    private val maskKey = "scratch-mask-$owner"
    private val batchKey = "scratch-batch-$owner"
    private var confirmedDay: Long? = null
    private var autoAttemptDay: Long? = null
    private var dayCheckPending = false
    private fun current() = owner != null && owner == account() && login() == session
    private fun outstanding(): ScratchPurchase? {
        val raw = saved.get<String>(key)?.split('|') ?: return null
        // Migrate the saved order from 2.3.31 without changing its UUID.
        if (raw.size !in 3..4) return null
        val q = if (raw.size == 4) raw[3].toIntOrNull() ?: return null else 1
        if (q !in 1..50) return null
        return ScratchPurchase(raw[0], raw[1].toIntOrNull() ?: return null,
            raw[2].toIntOrNull() ?: return null, q)
    }
    val state = MutableStateFlow(ScratchState(uncertain = outstanding()))

    fun refresh() = request()
    fun refreshIfDayChanged() {
        if (!current() || confirmedDay == null) return
        val today = scratchDay(now())
        if (confirmedDay == today || autoAttemptDay == today) return
        state.value = state.value.copy(quotaFresh = false)
        if (state.value.busy) {
            dayCheckPending = true
            return
        }
        autoAttemptDay = today
        request()
    }

    fun masksFor(ticket: ScratchTicket): LongArray {
        val stored = if (current() && !ticket.revealed &&
            saved.get<String>("$maskKey-id") == ticket.id) saved.get<LongArray>(maskKey) else null
        return scratchMasks(ticket.cells.size, stored)
    }

    fun keepMasks(ticket: ScratchTicket, masks: LongArray) {
        if (!current() || ticket.revealed || state.value.status?.pending?.id != ticket.id) return
        saved["$maskKey-id"] = ticket.id
        saved[maskKey] = scratchMasks(ticket.cells.size, masks)
    }
    private fun reconcileMasks(pending: ScratchTicket?) {
        if (pending == null || saved.get<String>("$maskKey-id") != pending.id) {
            saved.remove<String>("$maskKey-id")
            saved.remove<LongArray>(maskKey)
        }
    }
    fun buy(price: Int, quantity: Int = 1) {
        val status = state.value.status ?: return
        if (state.value.busy || !current() || !state.value.quotaFresh ||
            confirmedDay != scratchDay(now()) || !status.canBuy(price, quantity) || outstanding() != null) {
            refreshIfDayChanged()
            return
        }
        val order = ScratchPurchase(UUID.randomUUID().toString(), price, status.rules_version, quantity)
        saved[key] = "${order.request_id}|${order.price}|${order.rules_version}|${order.quantity}"
        request(order)
    }
    fun retryOrder() { outstanding()?.let { request(it) } }
    fun reveal(id: String) {
        if (id == state.value.status?.pending?.id) request(reveal = id)
    }
    fun revealBatch(id: String) {
        val batch = state.value.status?.batch ?: return
        if (id == batch.id && batch.remaining > 0) request(revealBatch = id)
    }
    fun scratch(id: String, indices: List<Int>) {
        val ticket = state.value.status?.pending ?: return
        if (ticket.id != id || ticket.revealed || state.value.busy) return
        val clean = indices.distinct().filter { it in ticket.cells.indices && !ticket.isCellOpen(it) }.sorted()
        if (clean.isNotEmpty()) request(scratch = id to clean)
    }
    private fun errorDetail(response: Response<*>): String? = response.errorBody()?.use {
        runCatching { org.json.JSONObject(it.string()).optString("detail").take(120) }.getOrNull()
    }?.takeIf { it.isNotBlank() }
    private fun errorText(code: Int, detail: String?) = when (code) {
        404, 405 -> "当前服务器暂未开放此功能，请刷新后再试"
        401, 403 -> "登录状态或菜园权限已变化"
        else -> detail ?: "服务器未确认操作，请重新核对"
    }
    private fun failure(response: Response<*>, order: ScratchPurchase?, wasReveal: Boolean) {
        val code = response.code()
        val detail = errorDetail(response)
        // A definitive request rejection did not charge this request. A 409 can
        // be a transient account/receipt lock, so preserve its UUID until verified.
        if (order != null && (code in listOf(400, 422) || (code == 409 &&
                    detail in setOf("福签规则已更新，请刷新", "请先刮开上一张福签")))) saved.remove<String>(key)
        val error = errorText(code, detail)
        state.value = if (code in listOf(401, 403)) ScratchState(error = error, uncertain = outstanding())
        else state.value.copy(busy = false, error = error, uncertain = outstanding(),
            quotaFresh = wasReveal && state.value.quotaFresh)
    }

    private fun receiptForRead(): String? = outstanding()?.takeIf { it.quantity > 1 }?.request_id
        ?: saved.get<String>(batchKey)

    private fun applyDashboard(data: ScratchStatus, requestedDay: Long, didMutate: Boolean) {
        val previousBalance = state.value.status?.balance
        val recoveredPurchase = outstanding()?.let(data::containsReceipt) == true
        if (recoveredPurchase) saved.remove<String>(key)
        // Remember the whole batch, even if its first ticket has left history.
        // A different single pending ticket invalidates the former batch.
        if (data.batch != null) saved[batchKey] = data.batch.id
        else if (data.pending != null) saved.remove<String>(batchKey)
        val today = scratchDay(now())
        confirmedDay = data.day ?: requestedDay
        reconcileMasks(data.pending)
        state.value = ScratchState(status = data, uncertain = outstanding(), quotaFresh = confirmedDay == today)
        if (didMutate || recoveredPurchase || (previousBalance != null && previousBalance != data.balance)) sync()
    }
    private fun request(order: ScratchPurchase? = null, reveal: String? = null,
        revealBatch: String? = null, scratch: Pair<String, List<Int>>? = null) {
        if (state.value.busy) return
        if (!current()) { state.value = ScratchState(error = "登录状态已变化，请重新进入菜园"); return }
        val requestedDay = scratchDay(now())
        val wasReveal = reveal != null || revealBatch != null || scratch != null
        state.value = state.value.copy(busy = true, error = null, uncertain = outstanding())
        scope.launch {
            try {
                if (scratch != null) {
                    val response = api.scratchCells(session, scratch.first, ScratchCells(scratch.second))
                    if (!current()) { response.errorBody()?.close(); return@launch }
                    val reply = response.body()
                    if (!response.isSuccessful || reply == null) failure(response, null, true)
                    else {
                        check(reply.ticket.id == scratch.first)
                        if (reply.dashboard != null) applyDashboard(reply.dashboard, requestedDay, true)
                        else {
                            // No dashboard means no settlement. The only fields changed
                            // are the server-confirmed cells of this exact ticket.
                            check(!reply.ticket.revealed)
                            val old = checkNotNull(state.value.status)
                            state.value = state.value.copy(status = old.patchCellReply(reply.ticket),
                                busy = false, error = null)
                        }
                    }
                } else {
                    val response = when {
                        order != null -> api.scratchBuy(session, order)
                        reveal != null -> api.scratchReveal(session, reveal)
                        revealBatch != null -> api.scratchRevealBatch(session, revealBatch)
                        else -> api.scratchStatus(session, receiptForRead())
                    }
                    if (!current()) { response.errorBody()?.close(); return@launch }
                    val data = response.body()
                    if (!response.isSuccessful || data == null) failure(response, order, wasReveal)
                    else applyDashboard(data, requestedDay, order != null || wasReveal)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                state.value = state.value.copy(busy = false,
                    error = if (wasReveal) "连接中断，刮开结果尚未确认，可重试" else "连接中断，请刷新核对福签记录",
                    uncertain = outstanding(), quotaFresh = wasReveal && state.value.quotaFresh)
            } finally {
                if (!current()) state.value = ScratchState(error = "登录状态已变化，请重新进入菜园")
                else {
                    if (state.value.busy) state.value = state.value.copy(busy = false)
                    val recheck = dayCheckPending || (requestedDay != scratchDay(now()) &&
                        confirmedDay != scratchDay(now()))
                    dayCheckPending = false
                    if (recheck) refreshIfDayChanged()
                }
            }
        }
    }

    suspend fun shareRooms(ticketId: String): List<GroupRoomDto> {
        require(current() && state.value.status?.findReceipt(ticketId)?.shareable == true) { "福签未结算或登录已改变" }
        val response = api.scratchGroups(session)
        if (!current()) { response.errorBody()?.close(); error("登录状态已变化") }
        return if (response.isSuccessful && response.body() != null)
            fishShareRooms(checkNotNull(response.body())) else error(errorText(response.code(), errorDetail(response)))
    }
    suspend fun share(ticketId: String, roomId: String): String {
        require(current() && validFarmUuid(roomId) &&
            state.value.status?.findReceipt(ticketId)?.shareable == true) { "福签未结算或登录已改变" }
        val response = api.scratchShare(session, ticketId, ScratchShare(roomId))
        if (!current()) { response.errorBody()?.close(); error("登录状态已变化") }
        return if (response.isSuccessful && response.body() != null) checkNotNull(response.body()).message
        else error(errorText(response.code(), errorDetail(response)))
    }
}
