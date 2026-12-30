package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import top.deepcommunity.app.ui.farm.FarmRiverState
import top.deepcommunity.app.ui.farm.FarmEstate
import top.deepcommunity.app.ui.farm.FarmJob
import top.deepcommunity.app.ui.farm.FarmDailyOrder
import top.deepcommunity.app.ui.farm.FarmTraderView
import top.deepcommunity.app.ui.farm.FarmPlacement

@Serializable
data class FarmSnapshot(
    val state: FarmState,
    val world: FarmWeather,
    val stamina: Int = 0,
    val storage: List<FarmStorageLot> = emptyList(),
    val catalog: Map<String, FarmCrop> = emptyMap(),
    val recipes: Map<String, FarmName> = emptyMap(),
    @SerialName("orders_with_bounty") val ordersWithBounty: List<Int> = emptyList(),
    val shop: Map<String, FarmShopItem> = emptyMap(),
    val message: String? = null,
    val jail: FarmJail? = null,
    val orchard: FarmOrchardState? = null,
    val river: FarmRiverState? = null,
    @SerialName("server_time") val serverTime: Long = 0,
    val preferences: FarmPrefs? = null,
    val defense: FarmDefense? = null,
    val estate: FarmEstate? = null,
    val forecast: List<FarmForecast> = emptyList(),
    val badges: List<FarmBadge> = emptyList(),
    @SerialName("wandering_trader") val wanderingTrader: FarmTraderView? = null,
    @Transient val receivedAtNanos: Long = System.nanoTime()
)

@Serializable
data class FarmState(
    @SerialName("garden_coins") val coins: Int = 0,
    @SerialName("unlocked_plots") val unlocked: Int = 0,
    @SerialName("has_greenhouse") val greenhouse: Boolean = false,
    @SerialName("greenhouse_plots") val greenhousePlots: Int = 0,
    @SerialName("tea_field_plots") val teaPlots: Int = 3,
    val plots: List<FarmPlot> = emptyList(),
    val barn: FarmBarn = FarmBarn(),
    val equipment: List<String> = emptyList(),
    @SerialName("owned_decorations") val ownedDecorations: List<String> = emptyList(),
    val decorations: Map<String, String> = emptyMap(),
    val spoiled: Map<String, Int> = emptyMap(),
    @SerialName("grandpa_day") val grandpaDay: Int? = null,
    @SerialName("friendship_pts") val friendshipPoints: Int = 0,
    val tools: Map<String, Int> = emptyMap(),
    val buffs: Map<String, Long> = emptyMap(),
    @SerialName("estate_reserve") val estateReserve: Long = 0,
    @SerialName("workshop_slots") val workshopSlots: List<FarmJob?> = emptyList(),
    val stations: Map<String, List<FarmJob?>> = emptyMap(),
    val orders: List<FarmDailyOrder> = emptyList(),
    @SerialName("order_round") val orderRound: Int = 0,
    @SerialName("cooking_exp") val cookingExp: Int = 0,
    val arrangement: List<FarmPlacement> = emptyList()
) {
    fun unlocked(plot: FarmPlot): Boolean = when (plot.zone) {
        FarmZone.Outdoor -> plot.id in 0 until unlocked
        FarmZone.Greenhouse -> greenhouse && plot.id - 16 in 0 until greenhousePlots.coerceAtLeast(4)
        FarmZone.Tea -> plot.id - 22 in 0 until teaPlots
    }
}

@Serializable
data class FarmJail(val case: FarmJailCase? = null)

@Serializable
data class FarmJailCase(val id: String? = null)

@Serializable
data class FarmWeather(val day: Int, val season: String = "", val weather: String = "")

@Serializable
data class FarmCrop(val name: String, val tea: Boolean = false, val orchard: Boolean = false,
    @SerialName("bounty_unit_price") val bountyUnitPrice: Int = 0)
@Serializable
data class FarmName(val name: String, val station: String = "cooking", val experience: Int = 0,
    val minutes: Int = 0, val ingredients: Map<String, Int> = emptyMap(), val count: Int = 1)
@Serializable
data class FarmShopItem(val kind: String, val coins: Int? = null, val friendship: Int = 0, val owned: Boolean = false)

@Serializable
data class FarmBarn(
    val seeds: Map<String, Int> = emptyMap(),
    val harvested: Map<String, Int> = emptyMap(),
    val processed: Map<String, Int> = emptyMap(),
    val consumables: Map<String, Int> = emptyMap()
)

enum class FarmZone(val label: String, val start: Int) {
    Outdoor("露天地", 0), Greenhouse("温室", 16), Tea("茶田", 22)
}

@Serializable
data class FarmPlot(
    @SerialName("plot_id") val id: Int,
    @SerialName("is_greenhouse") val greenhouse: Boolean = false,
    @SerialName("is_tea_field") val tea: Boolean = false,
    @SerialName("soil_state") val soil: String = "untilled",
    @SerialName("crop_id") val crop: String? = null,
    val progress: Int = 0,
    val rotten: Boolean = false,
    val withered: Boolean = false,
    val variant: String? = null,
    val mutation: String? = null,
    @SerialName("has_bugs") val bugs: Boolean = false,
    @SerialName("has_weeds") val weeds: Boolean = false,
    @SerialName("planted_at") val plantedAt: Long? = null,
    @SerialName("ready_at") val readyAt: Long? = null,
    @SerialName("expected_yield") val expectedYield: Int? = null,
    @SerialName("off_season") val offSeason: Boolean = false,
    @SerialName("blight_until") val blightUntil: Long = 0,
    @SerialName("compost_used") val compostUsed: Boolean = false,
    val fertilizer: String? = null,
    val quality: String? = null,
    @SerialName("mutation_boost") val mutationBoost: Boolean = false,
    @SerialName("chili_trap") val chiliTrap: Boolean = false,
    val traps: List<String> = emptyList(),
    @SerialName("treatment_windows") val treatmentWindows: Map<String, List<List<Long>>> = emptyMap()
) {
    val zone get() = when { tea -> FarmZone.Tea; greenhouse -> FarmZone.Greenhouse; else -> FarmZone.Outdoor }
    val number get() = id - zone.start + 1
    val evil get() = variant == "evil" || mutation == "evil"
    val ready get() = crop != null && progress >= 100 && !rotten && !withered && !evil

    fun actions(plantBlocked: Boolean, hasShears: Boolean): List<FarmAction> {
        if (evil) return if (plantBlocked) emptyList() else listOf(FarmAction.UpRoot)
        if (rotten || withered) return if (plantBlocked) emptyList() else listOf(FarmAction.Till)
        if (crop == null) return if (plantBlocked) emptyList() else listOf(if (soil == "tilled") FarmAction.Plant else FarmAction.Till)
        return buildList {
            if (ready && (!tea || hasShears)) add(FarmAction.Harvest)
            if (bugs) add(FarmAction.Debug)
            if (weeds) add(FarmAction.Weed)
            if (soil == "dry" && progress < 100) add(FarmAction.Water)
        }
    }
}

enum class FarmAction(val wire: String, val label: String) {
    Till("till", "翻土"), Plant("plant", "播种"), Water("water", "浇水"), Debug("debug", "除虫"),
    Weed("weed", "除草"), Harvest("harvest", "收获"), UpRoot("uproot", "铲除");
}

@Serializable
data class FarmPlotRequest(
    val action: String,
    @SerialName("plot_id") val plotId: Int,
    @SerialName("crop_id") val cropId: String? = null,
    @SerialName("item_id") val itemId: String? = null,
    @SerialName("planted_at") val plantedAt: Long? = null
)

@Serializable
data class FarmBatchRequest(val action: String)

@Serializable
data class FarmSowingQuote(
    val earliest: Long? = null,
    val latest: Long? = null,
    val needed: Int? = null,
    val season: String = "",
    val weather: String = "",
    @SerialName("off_season") val offSeason: Int = 0,
    val stock: Int = 0,
    val missing: Int = 0,
    @SerialName("unit_price") val unitPrice: Int? = null,
    val cost: Int? = null,
    val blocked: String = "",
    @SerialName("needs_shears") val needsShears: Boolean = false
) {
    fun buyRequest(plot: Int, crop: String): FarmBuyRequest? = buyRequest(listOf(plot), crop)

    fun buyRequest(plots: List<Int>, crop: String): FarmBuyRequest? {
        val ids = plots.distinct().sorted()
        val price = unitPrice ?: return null
        if (ids.isEmpty() || ids.any { it < 0 } || needed?.let { it != ids.size } == true || blocked.isNotBlank() ||
            missing !in 1..ids.size || price <= 0 || cost?.toLong() != price.toLong() * missing) return null
        return FarmBuyRequest(crop, ids, missing, price)
    }
}

@Serializable
data class FarmBuyRequest(
    @SerialName("item_id") val itemId: String,
    @SerialName("selected_plots") val selectedPlots: List<Int>,
    @SerialName("expected_missing") val expectedMissing: Int,
    @SerialName("max_unit_price") val maxUnitPrice: Int
)


@Serializable
data class FarmPlotSelection(@SerialName("plot_ids") val plotIds: List<Int>,
    @SerialName("crop_id") val cropId: String, val action: String = "plant")

@Serializable
data class FarmStorageLot(val id: String, val kind: String, val item: String, val count: Int,
    @SerialName("expires_at") val expiresAt: Long? = null, val freshness: Double? = null,
    val reserved: String? = null, val bound: Boolean = false,
    val preserved: Boolean = false, val giant: Boolean = false, val cold: Boolean = false) {
    val perishable get() = kind == "harvested" || kind == "processed"
    val saleable get() = perishable && !bound && reserved.isNullOrEmpty() && count > 0 && (freshness == null || freshness > 0.0)
}

@Serializable
data class FarmSaleLine(@SerialName("lot_id") val lotId: String, val amount: Int)

@Serializable
data class FarmSalePreview(val lots: List<FarmSaleLine>)

@Serializable
data class FarmSaleRequest(val lots: List<FarmSaleLine>, @SerialName("min_total") val minTotal: Int)

@Serializable
data class FarmSaleQuote(val gross: Int, val tax: Int = 0, val reserve: Int = 0, val wallet: Int,
    val discount: Int = 0, @SerialName("volume_discount") val volumeDiscount: Int = 0)

internal fun FarmSnapshot.sowingPlots(zone: FarmZone): List<FarmPlot> =
    if (jail?.case != null) emptyList() else state.plots
        .filter { it.zone == zone && state.unlocked(it) && FarmAction.Plant in it.actions(false, false) }
        .sortedBy(FarmPlot::id)

internal fun FarmStorageLot.saleableAt(now: Long): Boolean =
    saleable && (expiresAt == null || expiresAt > now)

internal fun List<FarmStorageLot>.saleableLots(now: Long = 0): List<FarmStorageLot> = asSequence()
    .filter { it.saleableAt(now) }.distinctBy(FarmStorageLot::id)
    .sortedWith(compareBy<FarmStorageLot> { it.expiresAt ?: Long.MAX_VALUE }.thenBy(FarmStorageLot::id)).toList()

internal fun List<FarmStorageLot>.saleLines(ids: Set<String>, now: Long = 0): List<FarmSaleLine> = saleableLots(now).asSequence()
    .filter { it.id in ids }.take(1000).map { FarmSaleLine(it.id, it.count) }.sortedBy(FarmSaleLine::lotId).toList()

internal fun List<FarmStorageLot>.keepsSaleSelection(selection: List<FarmSaleLine>, now: Long = 0): Boolean =
    saleLines(selection.mapTo(hashSetOf(), FarmSaleLine::lotId), now) == selection
