package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FarmSnapshot(
    val state: FarmState,
    val world: FarmWeather,
    val stamina: Int = 0,
    val catalog: Map<String, FarmCrop> = emptyMap(),
    val recipes: Map<String, FarmName> = emptyMap(),
    val shop: Map<String, FarmShopItem> = emptyMap(),
    val message: String? = null,
    val jail: FarmJail? = null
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
    @SerialName("grandpa_day") val grandpaDay: Int? = null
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
data class FarmCrop(val name: String, val tea: Boolean = false, val orchard: Boolean = false)
@Serializable
data class FarmName(val name: String)
@Serializable
data class FarmShopItem(val kind: String)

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
    @SerialName("has_weeds") val weeds: Boolean = false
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
    @SerialName("crop_id") val cropId: String? = null
)

@Serializable
data class FarmBatchRequest(val action: String)

@Serializable
data class FarmSowingQuote(
    val earliest: Long? = null,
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
    fun buyRequest(plot: Int, crop: String): FarmBuyRequest? =
        unitPrice?.takeIf { it > 0 && missing == 1 && cost == it && blocked.isBlank() }?.let {
            FarmBuyRequest(crop, listOf(plot), missing, it)
        }
}

@Serializable
data class FarmBuyRequest(
    @SerialName("item_id") val itemId: String,
    @SerialName("selected_plots") val selectedPlots: List<Int>,
    @SerialName("expected_missing") val expectedMissing: Int,
    @SerialName("max_unit_price") val maxUnitPrice: Int
)
