package top.deepcommunity.app.ui.farm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import top.deepcommunity.app.data.model.FarmSaleLine
import top.deepcommunity.app.data.model.FarmStorageLot
import top.deepcommunity.app.data.model.saleLines

internal const val FARM_COLD_SLOTS = 8
private const val DAY = 86_400L
internal const val NEAR_EXPIRY_SECONDS = 3L * DAY

internal enum class LotExpiry {
    Fresh, Near, Lapsed, Unknown
}

internal fun FarmStorageLot.expiryAt(now: Long): LotExpiry {
    if (freshness != null && freshness <= 0.0) return LotExpiry.Lapsed
    val deadline = expiresAt ?: return LotExpiry.Unknown
    return when {
        deadline <= now -> LotExpiry.Lapsed
        deadline - now <= NEAR_EXPIRY_SECONDS -> LotExpiry.Near
        else -> LotExpiry.Fresh
    }
}

internal fun farmExpiryText(deadline: Long, now: Long): String {
    if (deadline <= now) return "已到期"
    val left = deadline - now
    return if (left < 60) "不足 1 分钟到期" else if (left < 3600) "约 ${left / 60} 分钟到期"
    else if (left < DAY) "约 ${left / 3600} 小时 ${left % 3600 / 60} 分钟到期"
    else "约 ${left / DAY} 天 ${left % DAY / 3600} 小时到期"
}

internal enum class FarmBarnFilter(val label: String) {
    All("全部"), Near("三天内"), Ambient("常温"), Cold("冷藏"), Spoiled("已到期")
}

internal fun FarmStorageLot.matchesBarn(filter: FarmBarnFilter, now: Long): Boolean =
    when (filter) {
        FarmBarnFilter.All -> true
        FarmBarnFilter.Near -> expiryAt(now) == LotExpiry.Near
        FarmBarnFilter.Ambient -> !cold && expiryAt(now) != LotExpiry.Lapsed
        FarmBarnFilter.Cold -> cold && expiryAt(now) != LotExpiry.Lapsed
        FarmBarnFilter.Spoiled -> expiryAt(now) == LotExpiry.Lapsed
    }

internal fun List<FarmStorageLot>.unchangedSaleLines(previous: List<FarmSaleLine>, now: Long): List<FarmSaleLine> {
    val before = previous.associateBy(FarmSaleLine::lotId)
    return saleLines(before.keys, now).filter { before[it.lotId] == it }
}

internal data class SpoiledFarmItem(val key: String, val item: String, val units: Int)

internal fun Map<String, Int>.farmSpoiledItems(): List<SpoiledFarmItem> = mapNotNull { (key, quantity) ->
    val kind = key.substringBefore(':')
    val item = key.substringAfter(':', missingDelimiterValue = "")
    if (quantity <= 0 || kind !in setOf("harvested", "processed") ||
        !item.matches(Regex("[a-zA-Z0-9_-]{1,68}"))) null
    else SpoiledFarmItem(key, item, quantity)
}.sortedBy { it.key }

@Serializable data class FarmRecycleLine(val key: String, val amount: Int)
@Serializable data class FarmRecyclePreview(val items: List<FarmRecycleLine>, val preview: Boolean)
@Serializable data class FarmRecycleRequest(val items: List<FarmRecycleLine>, @SerialName("min_total") val minTotal: Int)
@Serializable data class FarmRecycleQuote(val total: Int, val remaining: Int)

internal fun SpoiledFarmItem.recycleLine(selected: Int, currentUnits: Int): FarmRecycleLine? =
    if (selected in 1..minOf(500, units, currentUnits)) FarmRecycleLine(key, selected) else null

internal fun FarmRecycleQuote.canConfirm(): Boolean = total in 1..remaining && remaining <= 100

@Serializable data class ScopedItem(val item_id: String, val amount: Long, val digest: String)
@Serializable data class ScopedPreview(val scope: String, val items: List<ScopedItem>)
@Serializable data class ScopedSale(val scope: String, val items: List<ScopedItem>, val min_total: Int)

// Match farm_volume_sale.lot_digest byte for byte. The server rechecks both
// the scope and the selected lots inside its transaction.
internal fun scopedPreview(lots: List<FarmStorageLot>, filter: FarmBarnFilter, now: Long,
    selectedItems: Set<String>? = null): ScopedPreview? {
    val scope = when (filter) {
        FarmBarnFilter.Cold -> "cold"
        FarmBarnFilter.Ambient -> "fresh"
        FarmBarnFilter.Near -> "expiring"
        else -> return null
    }
    val groups = lots.filter { it.saleable && it.matchesBarn(filter, now) && it.expiryAt(now) != LotExpiry.Lapsed &&
        (selectedItems == null || it.item in selectedItems) }
        .distinctBy { it.id }.groupBy { it.item }
    if (groups.size !in 1..1024 || (selectedItems != null && groups.keys != selectedItems)) return null
    return ScopedPreview(scope, groups.toSortedMap().map { (id, rows) ->
        val records = rows.map {
            "${it.id}:${it.count}:${if (it.preserved) 1 else 0}:${it.kind}:${if (it.cold) 1 else 0}"
        }.sorted().joinToString("\n")
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(records.toByteArray())
            .joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
        ScopedItem(id, rows.sumOf { it.count.toLong() }, digest)
    })
}
