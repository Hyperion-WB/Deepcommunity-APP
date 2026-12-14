package top.deepcommunity.app.ui.farm

import android.os.SystemClock
import androidx.lifecycle.ViewModel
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
    val plotId: Int,
    val seedId: String? = null,
    val quote: FarmSowingQuote? = null,
    val loading: Boolean = false,
    val error: String? = null
)

data class FarmUiState(
    val farm: FarmSnapshot? = null,
    val busy: Boolean = false,
    val selected: Int? = null,
    val sowing: SowingState? = null,
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class NativeFarmViewModel @Inject constructor(private val api: FarmApi) : ViewModel() {
    private val mutable = MutableStateFlow(FarmUiState())
    val ui = mutable.asStateFlow()
    private var quoteJob: Job? = null
    private var lastSync = 0L

    fun refreshIfStale() {
        if (mutable.value.farm == null || SystemClock.elapsedRealtime() - lastSync > 25_000) refresh()
    }

    fun refresh() = request { api.me() }

    fun select(id: Int) {
        if (mutable.value.busy) return
        quoteJob?.cancel()
        mutable.update { it.copy(selected = id, sowing = null, error = null, message = null) }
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
            mutable.update { it.copy(sowing = SowingState(plot.id), error = null) }
        } else {
            request { api.plot(FarmPlotRequest(action.wire, plot.id)) }
        }
    }

    fun harvestAll() = request { api.batch(FarmBatchRequest("harvest")) }

    fun grandpa() = request { api.grandpa() }

    fun chooseSeed(seed: String) {
        val current = mutable.value.sowing ?: return
        if (mutable.value.busy) return
        val plot = current.plotId
        quoteJob?.cancel()
        mutable.update { it.copy(sowing = SowingState(plot, seed, loading = true), error = null) }
        quoteJob = viewModelScope.launch {
            try {
                val quote = checked(api.preview(seed, plot))
                mutable.update { previous ->
                    if (previous.sowing?.plotId == plot && previous.sowing.seedId == seed)
                        previous.copy(sowing = SowingState(plot, seed, quote)) else previous
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                mutable.update { previous ->
                    if (previous.sowing?.plotId == plot && previous.sowing.seedId == seed)
                        previous.copy(sowing = SowingState(plot, seed, error = feedback(e))) else previous
                }
            }
        }
    }

    fun plant() {
        val sow = mutable.value.sowing ?: return
        val seed = sow.seedId ?: return
        val quote = sow.quote ?: return
        if (sow.loading || quote.missing != 0 || quote.blocked.isNotBlank()) return
        request(closeSowing = true) { api.plot(FarmPlotRequest("plant", sow.plotId, seed)) }
    }

    fun buy() {
        val sow = mutable.value.sowing ?: return
        val seed = sow.seedId ?: return
        if (sow.loading) return
        val body = sow.quote?.buyRequest(sow.plotId, seed) ?: return
        request(then = { chooseSeed(seed) }) { api.buy(body) }
    }

    private fun request(closeSowing: Boolean = false, then: (() -> Unit)? = null, run: suspend () -> Response<FarmSnapshot>) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, message = null, error = null) }
        viewModelScope.launch {
            try {
                val fresh = checked(run())
                lastSync = SystemClock.elapsedRealtime()
                mutable.update { current ->
                    val old = current.farm
                    val merged = if (old == null) fresh else fresh.copy(
                        catalog = fresh.catalog.ifEmpty { old.catalog }, recipes = fresh.recipes.ifEmpty { old.recipes }
                    )
                    current.copy(farm = merged, busy = false, message = fresh.message,
                        sowing = if (closeSowing) null else current.sowing)
                }
                then?.invoke()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                mutable.update { current ->
                    val sowing = current.sowing
                    current.copy(busy = false, error = feedback(e), sowing = if (sowing != null) sowing.copy(quote = null) else null)
                }
            }
        }
    }

    private fun <T> checked(reply: Response<T>): T {
        if (reply.isSuccessful) return reply.body() ?: throw FarmRejected("菜园返回了空数据。")
        val detail = runCatching {
            Json.parseToJsonElement(reply.errorBody()?.string().orEmpty()).jsonObject["detail"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()?.takeIf { it.isNotBlank() && it.length <= 180 }
        throw FarmRejected(detail ?: "当前未能操作，请稍后重试。")
    }
    private fun feedback(e: Exception) = if (e is FarmRejected) e.message.orEmpty() else "菜园连接失败，请检查网络后重试。"
    private class FarmRejected(message: String) : Exception(message)
}
