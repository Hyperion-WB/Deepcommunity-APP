package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class FarmCalendar(val season: String, val day: Int, val weather: String,
    val recommended: List<String> = emptyList(), val gift: String = "", val claimed: Boolean = false)
@Serializable data class FarmForecast(val day: Int = 0, val season: String = "", val weather: String = "")
@Serializable data class FarmShopPurchase(@SerialName("item_id") val itemId: String, val amount: Int,
    @SerialName("max_unit_price") val maxUnitPrice: Int? = null)
@Serializable data class FarmMoveCold(@SerialName("lot_id") val lotId: String, val amount: Int, val cold: Boolean)
@Serializable data class FarmLotRequest(@SerialName("lot_id") val lotId: String)
@Serializable data class FarmBoards(val boards: List<FarmBoard> = emptyList())
@Serializable data class FarmBoard(val key: String, val title: String, val entries: List<FarmRankEntry> = emptyList(), val daily: Boolean = false)
@Serializable data class FarmRankEntry(val name: String, val rank: Int, val score: Long, val title: String? = null)
@Serializable data class FarmBadge(val name: String, val unlocked: Boolean = false, val description: String = "")
@Serializable data class FarmPrefs(
    @SerialName("public_card") val publicCard: Boolean = false, val harvest: Boolean = true, val visits: Boolean = true,
    @SerialName("freshness_digest") val freshnessDigest: Boolean = false,
    @SerialName("weather_notices") val weatherNotices: Boolean = true,
    @SerialName("visitor_mode") val visitorMode: String = "classic"
)
@Serializable data class FarmPrefsPatch(
    @SerialName("public_card") val publicCard: Boolean? = null, val harvest: Boolean? = null, val visits: Boolean? = null,
    @SerialName("freshness_digest") val freshnessDigest: Boolean? = null,
    @SerialName("weather_notices") val weatherNotices: Boolean? = null,
    @SerialName("visitor_mode") val visitorMode: String? = null
)
internal data class PlotSupply(val id: String, val verb: String)

internal fun FarmSnapshot.plotSupplies(plot: FarmPlot, now: Long): List<PlotSupply> {
    if (!state.unlocked(plot) || plot.evil || plot.withered || plot.rotten || jail?.case != null) return emptyList()
    val stock = state.barn.consumables
    return buildList {
        fun addIf(id: String, verb: String, allowed: Boolean = true) {
            if (allowed && (stock[id] ?: 0) > 0) add(PlotSupply(id, verb))
        }
        addIf("purifier", "purify", plot.blightUntil > now)
        if (plot.crop != null && !plot.ready) {
            addIf("compost", "fertilize", !plot.compostUsed)
            addIf("fertilizer_yield", "fertilize", plot.fertilizer.isNullOrEmpty())
            addIf("fertilizer_quality", "fertilize", plot.fertilizer.isNullOrEmpty())
            addIf("growth_potion", "fertilize")
            addIf("mutation_potion", "fertilize", !plot.mutationBoost)
        }
        if (plot.crop != null) {
            addIf("chili_trap", "set_trap", !plot.chiliTrap && "chili_trap" !in plot.traps)
            addIf("wither_sticker", "set_trap", "wither_sticker" !in plot.traps && (!plot.ready || plot.quality == "diamond"))
        }
        if (!plot.greenhouse && (plot.crop != null || plot.soil == "tilled")) {
            listOf("insecticide", "herbicide", "acid_spray", "anti_wilt", "weather_cover").forEach { id ->
                addIf(id, "treat", plot.treatmentWindows[id].orEmpty().none { (it.getOrNull(1) ?: 0) > now })
            }
        }
    }
}

@Serializable data class FarmDefense(val dog: FarmDog? = null, val guards: List<FarmGuard> = emptyList(),
    @SerialName("combined_chance") val combinedChance: Int = 0, @SerialName("has_traps") val hasTraps: Boolean = false)
@Serializable data class FarmDog(val owned: Boolean, val durability: Int, val expired: Boolean,
    @SerialName("expires_at") val expiresAt: Long? = null)
@Serializable data class FarmGuard(val id: String, val chance: Int, @SerialName("expires_at") val expiresAt: Long)
