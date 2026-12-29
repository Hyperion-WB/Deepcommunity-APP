package top.deepcommunity.app.ui.farm

import androidx.lifecycle.SavedStateHandle
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.api.ScratchApi

@Serializable data class ScratchPurchase(val request_id: String, val price: Int, val rules_version: Int)
@Serializable data class ScratchCell(val number: Int, val prize: Long)
@Serializable data class ScratchTier(val price: Int, val cells: Int, val maximum: Long, val return_bps: Int)
@Serializable data class ScratchTicket(
    val id: String, val price: Int, val winning_numbers: List<Int>, val cells: List<ScratchCell>,
    val net: Long, val matches: Int, val revealed: Boolean
)
@Serializable data class ScratchStatus(
    val rules_version: Int, val tiers: List<ScratchTier>, val balance: Long, val counts: Map<String, Int>,
    val spent: Long, val daily_cap: Long, val per_tier: Int, val minimum_balance: Long,
    val pending: ScratchTicket? = null, val ticket: ScratchTicket? = null,
    val history: List<ScratchTicket> = emptyList()
) {
    fun remaining(price: Int) = (minOf(3, per_tier) - (counts[price.toString()] ?: 0)).coerceAtLeast(0)
    fun canBuy(price: Int) = pending == null && rules_version == 1 && tiers.any { it.price == price } &&
        price in scratchPrices && remaining(price) > 0 && spent + price <= daily_cap && balance - price >= minimum_balance
}

internal val scratchPrices = listOf(200, 500, 2000, 3000, 5000)
internal data class ScratchState(val status: ScratchStatus? = null, val busy: Boolean = false,
    val error: String? = null, val uncertain: ScratchPurchase? = null)

// Keep one UUID through transport failures, sheet dismissal and activity recreation.
// Only an explicit confirmation dispatches a purchase. Revealing never credits the wallet.
internal class ScratchController(
    private val api: ScratchApi, private val saved: SavedStateHandle, private val login: () -> EditorSession?,
    private val account: () -> String?, private val scope: CoroutineScope, private val sync: () -> Unit
) {
    private val owner = account()
    private val session = login() ?: EditorSession(-1L)
    private val key = "scratch-order-$owner"
    private fun current() = owner != null && owner == account() && login() == session
    private fun outstanding(): ScratchPurchase? {
        val raw = saved.get<String>(key)?.split('|') ?: return null
        if (raw.size != 3) return null
        return ScratchPurchase(raw[0], raw[1].toIntOrNull() ?: return null, raw[2].toIntOrNull() ?: return null)
    }
    val state = MutableStateFlow(ScratchState(uncertain = outstanding()))

    fun refresh() = request()
    fun buy(price: Int) {
        val status = state.value.status ?: return
        if (state.value.busy || !current() || !status.canBuy(price) || outstanding() != null) return
        val order = ScratchPurchase(UUID.randomUUID().toString(), price, status.rules_version)
        saved[key] = "${order.request_id}|${order.price}|${order.rules_version}"
        request(order)
    }
    fun retryOrder() { outstanding()?.let { request(it) } }
    fun reveal(id: String) {
        if (id == state.value.status?.pending?.id) request(reveal = id)
    }

    private fun request(order: ScratchPurchase? = null, reveal: String? = null) {
        if (state.value.busy) return
        if (!current()) { state.value = ScratchState(error = "登录状态已变化，请重新进入菜园"); return }
        state.value = state.value.copy(busy = true, error = null, uncertain = outstanding())
        scope.launch {
            try {
                val response = when {
                    order != null -> api.scratchBuy(session, order)
                    reveal != null -> api.scratchReveal(session, reveal)
                    else -> api.scratchStatus(session)
                }
                if (!current()) { response.errorBody()?.close(); return@launch }
                val data = response.body()
                if (!response.isSuccessful || data == null) {
                    val detail = response.errorBody()?.use {
                        runCatching { org.json.JSONObject(it.string()).optString("detail").take(120) }.getOrNull()
                    }
                    if (order != null && response.code() in listOf(400, 409, 422)) saved.remove<String>(key)
                    val error = when (response.code()) {
                        404, 405 -> "当前服务器暂未开放此功能，请刷新后再试"
                        401, 403 -> "登录状态或菜园权限已变化"
                        else -> detail?.takeIf { it.isNotBlank() } ?: "服务器未确认操作，请重新核对"
                    }
                    state.value = ScratchState(status = state.value.status.takeIf { reveal != null }, error = error, uncertain = outstanding())
                } else {
                    val id = outstanding()?.request_id
                    if (id != null && (data.ticket?.id == id || data.pending?.id == id || data.history.any { it.id == id }))
                        saved.remove<String>(key)
                    state.value = ScratchState(status = data, uncertain = outstanding())
                    if (order != null || reveal != null) sync()
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                state.value = ScratchState(status = state.value.status.takeIf { reveal != null },
                    error = if (reveal != null) "连接中断，刮开结果尚未确认，可重试" else "连接中断，请刷新核对福签记录",
                    uncertain = outstanding())
            } finally {
                if (!current()) state.value = ScratchState(error = "登录状态已变化，请重新进入菜园")
            }
        }
    }
}
