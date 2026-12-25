package top.deepcommunity.app.ui.farm

import top.deepcommunity.app.data.model.FarmAction
import top.deepcommunity.app.data.model.FarmSnapshot

/** The server still settles the operation. This uses the same locally confirmed
 * ownership, tool level and plot eligibility for UI and dispatch. */
internal enum class FarmQuickCare(
    val wire: String, val key: String, val tool: String, val action: FarmAction,
    val emptyReason: String
) {
    Water("water", "watering_can_level", "水壶", FarmAction.Water, "暂无缺水地块"),
    Debug("debug", "sprayer_level", "喷壶", FarmAction.Debug, "暂无虫害地块");

    companion object {
        fun fromWire(wire: String): FarmQuickCare? = entries.firstOrNull { it.wire == wire }
    }
}

internal data class FarmQuickCareAvailability(val tool: FarmQuickCare, val level: Int, val count: Int) {
    val available: Boolean get() = level >= 3 && count > 0
    val detail: String get() = when {
        level < 3 -> "${tool.tool} Lv.3 解锁（当前 Lv.$level）"
        count == 0 -> tool.emptyReason
        else -> "可操作 $count 块 · ${tool.tool} Lv.$level"
    }
}

internal fun FarmSnapshot.quickCareAvailability(tool: FarmQuickCare): FarmQuickCareAvailability {
    val level = (state.tools[tool.key] ?: 0).coerceAtLeast(0)
    val count = state.plots.asSequence()
        .filter { state.unlocked(it) && tool.action in it.actions(jail?.case != null, "tea_shears" in state.equipment) }
        .map { it.id }.distinct().count()
    return FarmQuickCareAvailability(tool, level, count)
}

internal fun farmMapBodyHeight(viewportHeightDp: Int): Float =
    (viewportHeightDp.coerceAtLeast(0) * .70f).coerceIn(120f, 580f)
