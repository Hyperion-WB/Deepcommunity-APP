package top.deepcommunity.app.ui.farm

import top.deepcommunity.app.data.model.FarmName
import top.deepcommunity.app.data.model.FarmStorageLot

/** One pass over inventory, including only the ordinary, unreserved stock used by craft.
 * This is a display estimate; the authenticated server remains authoritative. */
internal fun List<FarmStorageLot>.normalCraftStock(now: Long): Map<String, Long> = buildMap {
    for (lot in this@normalCraftStock) {
        if (lot.giant || lot.count <= 0 || !lot.reserved.isNullOrEmpty() ||
            lot.freshness?.let { it <= 0.0 } == true || lot.expiresAt?.let { it <= now } == true) continue
        val item = when {
            lot.kind == "harvested" && lot.item.endsWith("_normal") -> lot.item.removeSuffix("_normal")
            lot.kind == "processed" -> lot.item
            else -> continue
        }
        put(item, (get(item) ?: 0L) + lot.count.toLong())
    }
}

internal fun FarmName.canCraftNow(experience: Int, freeSlot: Boolean, stock: Map<String, Long>): Boolean =
    freeSlot && experience >= this.experience && ingredients.all { (item, units) ->
        (stock[item] ?: 0L) >= units
    }

internal fun FarmName.matchesCraftSearch(query: String, recipes: Map<String, FarmName>, orchardIds: Set<String>): Boolean {
    val term = query.trim()
    if (term == "水果加工") return ingredients.keys.any { item ->
        item in orchardIds || recipes[item]?.ingredients?.keys?.any { it in orchardIds } == true
    }
    return term.isEmpty() || name.contains(term, ignoreCase = true)
}

internal fun List<Long>.expiryGeneration(now: Long): Int =
    binarySearch(now).let { if (it >= 0) it + 1 else -it - 1 }
