package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FarmMarketQuote(
    val price: Int,
    val series: List<FarmMarketPoint> = emptyList(),
    val side: String? = null,
    val sellers: Int? = null,
    val floor: Int? = null,
    val ceiling: Int? = null,
    @SerialName("season_bonus_percent") val seasonPercent: Int? = null,
    @SerialName("weather_percent") val weatherPercent: Int? = null,
    @SerialName("next_at") val nextAt: Long? = null,
)

@Serializable
data class FarmMarketPoint(val hour: Int, val minute: Int = 0, val price: Int) {
    internal val minuteOfDay: Int get() = hour * 60 + minute
    internal val timeText: String get() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
}

/** Do not fill missing intervals, fabricate prices, or mistake an invalid tick for midnight. */
internal fun List<FarmMarketPoint>.marketTimeline(): List<FarmMarketPoint> = asSequence()
    .filter { it.hour in 0..23 && it.minute in 0..59 && it.price > 0 }
    .associateBy(FarmMarketPoint::minuteOfDay)
    .values.sortedBy(FarmMarketPoint::minuteOfDay)
