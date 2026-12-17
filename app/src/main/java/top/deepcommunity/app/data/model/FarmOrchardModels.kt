package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class FarmOrchardState(val catalog: Map<String, FarmTreeSpec> = emptyMap(),
    val plots: List<FarmTree?> = emptyList())
@Serializable data class FarmTreeSpec(val name: String, val harvest: String = "", val price: Int,
    @SerialName("first_harvest_in") val firstHarvestIn: Int? = null)
@Serializable data class FarmTree(val species: String, val stage: String = "", val ready: Int = 0,
    @SerialName("grow_days") val growDays: Int? = null,
    @SerialName("next_harvest_in") val nextHarvestIn: Int? = null,
    @SerialName("harvest_days_left") val harvestDaysLeft: Int? = null,
    @SerialName("pruned_for_next_year") val prunedNextYear: Boolean = false,
    @SerialName("can_prune") val canPrune: Boolean = false, val feeding: FarmTreeFeeding? = null)
@Serializable data class FarmTreeFeeding(val token: String = "", val choices: List<String> = emptyList(),
    val active: String? = null, @SerialName("compost_used") val compostUsed: Boolean = false,
    @SerialName("per_wave") val perWave: Int = 0, val quality: String = "")
@Serializable data class FarmOrchardRequest(@SerialName("plot_id") val plotId: Int, val action: String,
    val species: String? = null, @SerialName("item_id") val itemId: String? = null,
    @SerialName("feed_token") val feedToken: String? = null)

internal fun FarmTree.feedingOrder(plotId: Int, item: String, stock: Map<String, Int>, restricted: Boolean): FarmOrchardRequest? {
    val plan = feeding ?: return null
    if (restricted || plotId !in 0..7 || plan.token.isBlank() || item !in plan.choices ||
        item !in setOf("compost", "fertilizer_yield", "fertilizer_quality") || (stock[item] ?: 0) <= 0) return null
    return FarmOrchardRequest(plotId, "fertilize", itemId = item, feedToken = plan.token)
}
