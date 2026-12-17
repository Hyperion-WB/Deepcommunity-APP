package top.deepcommunity.app.ui.farm

import top.deepcommunity.app.data.model.FarmAction
import top.deepcommunity.app.data.model.FarmPlot
import top.deepcommunity.app.data.model.FarmSnapshot
import top.deepcommunity.app.data.model.FarmZone

internal enum class FarmFieldFilter(val label: String, val empty: String) {
    All("全部", "这一区还未解锁"),
    Ready("可收获", "这一区没有可收获的地块"),
    Care("待照料", "这一区没有要照料的地块"),
    Sowing("可播种", "这一区没有翻好的空地");

    fun accepts(plot: FarmPlot, hasShears: Boolean): Boolean = when (this) {
        All -> true
        Ready -> plot.ready && (!plot.tea || hasShears)
        Care -> plot.evil || plot.rotten || plot.withered || (plot.crop != null &&
            (plot.bugs || plot.weeds || (!plot.ready && plot.soil == "dry")))
        Sowing -> plot.crop == null && !plot.rotten && !plot.withered && !plot.evil && plot.soil == "tilled"
    }
}

internal fun FarmSnapshot.visibleFields(zone: FarmZone): List<FarmPlot> =
    state.plots.filter { it.zone == zone && state.unlocked(it) }.sortedBy { it.id }

internal fun FarmPlot.growingEstimate(): Long? =
    readyAt?.takeIf { it > 0 && crop != null && progress in 0..99 && !evil && !rotten && !withered }

internal data class FarmMaturity(val time: Long, val count: Int) {
    companion object {
        fun from(plots: List<FarmPlot>, now: Long): FarmMaturity? {
            val estimates = plots.mapNotNull(FarmPlot::growingEstimate)
            val first = estimates.minOrNull() ?: return null
            if (first <= now) return FarmMaturity(first, estimates.count { it <= now })
            // Group the visible minute, not a wider arbitrary forecast window.
            return FarmMaturity(first, estimates.count { it / 60L == first / 60L })
        }
    }
}

internal fun FarmPlot.fieldStatus(hasShears: Boolean): String = when {
    evil -> "邪恶植物"
    rotten || withered -> "需要清理"
    ready && tea && !hasShears -> "已成熟 · 需要茶剪"
    ready -> "可收获"
    crop == null && soil == "tilled" -> "可播种"
    crop == null -> "待翻土"
    else -> "生长 ${progress.coerceIn(0,100)}%"
}

internal fun FarmPlot.fieldWarnings(): List<String> {
    if (crop == null || rotten || withered || evil) return emptyList()
    val actions = actions(plantBlocked = false, hasShears = false)
    return listOfNotNull(
        "缺水".takeIf { FarmAction.Water in actions },
        "有虫".takeIf { bugs },
        "有杂草".takeIf { weeds },
        "反季".takeIf { offSeason }
    )
}
