package top.deepcommunity.app.ui.farm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import top.deepcommunity.app.data.model.FarmSnapshot

@Serializable data class FarmTraderItem(@SerialName("item_id") val itemId: String, val name: String, val quantity: Int)
@Serializable data class FarmTraderOffer(val id: String, val name: String, val note: String = "",
    val items: List<FarmTraderItem> = emptyList(), val price: Int, val original: Int = price, val purchased: Boolean = false)
@Serializable data class FarmTraderStamp(val name: String, val owned: Boolean = false)
@Serializable data class FarmTraderView(val day: Int, val available: Boolean, @SerialName("next_day") val nextDay: Int,
    val greeted: Boolean = false, val encounters: Int = 0, val remaining: Int = 0,
    val offers: List<FarmTraderOffer> = emptyList(), val story: String? = null, val souvenir: String? = null,
    val stamps: List<FarmTraderStamp> = emptyList())
@Serializable data class FarmTraderRequest(val day: Int, val action: String, @SerialName("offer_id") val offerId: String? = null)

// Local wall clock is never the authority; farm.nowSeconds uses the server
// snapshot plus elapsed monotonic time. Deadline crossing invalidates only the
// button; the next refresh reveals the server's actual itinerary.
internal fun FarmSnapshot.traderCurrent(now: Long = nowSeconds()): Boolean =
    wanderingTrader?.let { it.available && it.day >= 0 && now in
        (it.day.toLong() * 86400L - 28800L) until ((it.day.toLong() + 1L) * 86400L - 28800L) } == true

internal fun FarmSnapshot.traderRequest(action: String, offer: String? = null,
    now: Long = nowSeconds()): FarmTraderRequest? {
    val trader = wanderingTrader ?: return null
    if (!traderCurrent(now)) return null
    if (action == "greet" && offer == null && !trader.greeted) return FarmTraderRequest(trader.day, action)
    val item = trader.offers.firstOrNull { it.id == offer } ?: return null
    if (action != "buy" || trader.remaining !in 1..2 || item.purchased || item.price <= 0 ||
        state.coins < item.price || item.items.isEmpty()) return null
    return FarmTraderRequest(trader.day, action, item.id)
}
internal fun farmVisitorDay(day: Int): String = runCatching {
    val d = LocalDate.ofEpochDay(day.toLong())
    "${d.monthValue}月${d.dayOfMonth}日"
}.getOrDefault("下次到访")

@Serializable data class FarmJournal(val day: Int, val guest: Int, val outcome: String? = null,
    val stamps: List<String> = emptyList(), val paused: Boolean = false, val revision: Int = 0)
@Serializable data class FarmVisitorRequest(val day: Int, val action: String)
@Serializable data class FarmVisitorPreference(val paused: Boolean, val revision: Int)
@Serializable data class FarmAdventureOffer(val guest: String, val stamp: String, val title: String, val intro: String,
    val task: String, val metric: String = "", val options: List<String> = emptyList(), val state: String,
    val choice: Int? = null, val ending: String? = null)
@Serializable data class FarmVisitorKeepsake(val guest: String, val stamp: String, val note: String = "",
    val rare: Boolean = false, val owned: Boolean = false, val visits: Int = 0,
    val relation: String? = null, val affinity: Int? = null)
@Serializable data class FarmVisitorHistory(val day: Int, val title: String, val ending: String)
@Serializable data class FarmVisitorAdventures(val day: Int, val paused: Boolean = false, val dismissed: Boolean = false,
    val offers: Map<String, FarmAdventureOffer> = emptyMap(), @SerialName("prior_days") val priorDays: Int = 0,
    @SerialName("rare_day") val rareDay: Int? = null, @SerialName("rare_guest") val rareGuest: String = "",
    val gallery: List<FarmVisitorKeepsake> = emptyList(), val recent: List<FarmVisitorHistory> = emptyList())
@Serializable data class FarmAdventureRequest(val day: Int, val lane: String, val action: String, val choice: Int? = null)

@Serializable data class FarmPlacement(val item: String, val x: Int, val y: Int)
@Serializable data class FarmArrangement(val items: List<FarmPlacement>)
internal fun List<FarmPlacement>.validArrangement(owned: Set<String>) =
    size <= 12 && map { it.item }.distinct().size == size &&
        all { it.item in owned && it.x in 5..95 && it.y in 8..92 }

@Serializable data class FarmAnalytics(val since: Long? = null,
    val periods: Map<String,FarmAnalyticsPeriod> = emptyMap(), val stock: Map<String,Long> = emptyMap(),
    val ranking: List<FarmCropRanking> = emptyList(), val months: List<FarmAnalyticsTotals> = emptyList(),
    val crops: List<FarmCropActual> = emptyList(), @SerialName("crop_since") val cropSince: Long? = null,
    @SerialName("baseline_units") val baselineUnits: Int = 3)
@Serializable data class FarmAnalyticsPeriod(val coverage: String = "missing", val totals: FarmAnalyticsTotals? = null,
    val series: List<FarmTrend> = emptyList())
@Serializable data class FarmTrend(val date: String, val net: Long? = null)
@Serializable data class FarmAnalyticsTotals(val month: String? = null, val gross: Long = 0, val tax: Long = 0,
    val reserve: Long = 0, val expense: Long = 0, val net: Long = 0, val cash: Long = 0,
    @SerialName("other_gross") val otherGross: Long = 0, val costs: Map<String,Long> = emptyMap())
@Serializable data class FarmCropRanking(val id: String, val name: String, val seconds: Int,
    val seed: Int, val margin: Long, val hourly: Double)
@Serializable data class FarmCropActual(val id: String, val name: String, val gross: Long = 0,
    val expense: Long = 0, val tax: Long = 0, val net: Long = 0, val units: Long = 0)
