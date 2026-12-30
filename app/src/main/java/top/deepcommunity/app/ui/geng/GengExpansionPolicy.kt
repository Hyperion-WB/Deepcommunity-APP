package top.deepcommunity.app.ui.geng

import kotlinx.serialization.json.*

internal fun GengView.dispatchedHeroes(): Set<String> = (
    camp.labels("activeHeroIds") + camp.rows("slots").flatMap { it.field("job").labels("lineup") }
).filter(String::isNotBlank).toSet()

internal fun GengView.availableExpeditionHeroes(): List<GengHero> {
    val blocked = team.filterNotNull().toSet() + dispatchedHeroes()
    return owned.filter { it.id !in blocked }
}

internal fun GengView.expeditionPayload(slot: Int, routeId: String, selected: List<String>): JsonObject? {
    val slotView = camp.rows("slots").find { it.value("slot").toIntOrNull() == slot } ?: return null
    val route = camp.rows("routes").find { it.value("id") == routeId && it.flag("unlocked") } ?: return null
    val crew = route.number("crew")
    if (slot !in 0..2 || routeId !in setOf("2h", "4h", "8h") || !slotView.flag("unlocked") || slotView.field("job") != null ||
        crew !in 1..5 || selected.size != crew || selected.distinct().size != crew ||
        selected.any { id -> availableExpeditionHeroes().none { it.id == id } }) return null
    return buildJsonObject {
        put("slot", slot); put("route", routeId)
        putJsonArray("lineup") {
            selected.forEach { add(JsonPrimitive(it)) }
            repeat(5 - selected.size) { add(JsonNull) }
        }
    }
}

private val offlineSafeActions = setOf(
    "auto_start", "auto_collect", "auto_stop", "idle_claim", "daily_claim", "jar_place", "jar_collect",
    "crisps_exchange", "farm_harvest", "farm", "checkin", "fish", "chest", "weekly_claim",
    "achievement_claim", "preset_save_lineup", "preset_save", "preset_clear", "shop_buy",
    "expedition_start", "expedition_claim", "expedition_claim_all", "camp_upgrade", "newbie_claim",
    "cosmetic_equip", "cosmetic_buy",
)

internal fun GengView.allowsExpansionAction(type: String, fields: JsonObject): Boolean {
    if (offlineAuto.flag("active") && type !in offlineSafeActions) return false
    val blocked = dispatchedHeroes()
    val entering = when(type) {
        "team", "gear_reforge" -> listOf(fields.value("id"))
        "lineup_apply" -> fields.labels("lineup")
        "preset_load" -> presets.getOrNull(fields.number("slot")).orEmpty().filterNotNull()
        else -> emptyList()
    }
    return entering.none { it in blocked }
}

internal fun expansionBattleModes(view: GengView): Map<String,String> = linkedMapOf<String,String>().apply {
    putAll(gengModes)
    if (view.offlineAuto != null) put("offline", "离线推图")
    if (view.endgame != null) {
        put("endless", "无尽梗塔")
        put("weeklyTrial", "每周试炼")
        put("ruins", "遗迹探险")
    }
}
internal fun expansionCampModes(view: GengView): Map<String,String> = linkedMapOf(
    "daily" to "任务", "jars" to "资源罐", "farm" to "料理", "fish" to "钓鱼", "shop" to "补给"
).apply {
    if (view.camp != null) {
        put("expedition", "放置远征"); put("newbie", "七日成长"); put("cosmetics", "收藏外观")
    }
}

internal fun GengRaid.mayChallenge() = remainingHp > 0 && (personalRemaining == null || personalRemaining > 0)

internal fun GengWallet.amount(key: String): Int? = when (key) {
    "coins" -> coins; "tickets" -> tickets; "gems" -> gems; "experience" -> experience; "pearls" -> pearls
    "fragments" -> fragments; "sweeps" -> sweeps; "medals" -> medals; "gear" -> gear; "essence" -> essence; "crisps" -> crisps
    else -> null
}
internal fun GengWallet.canPay(cost: JsonObject?): Boolean =
    cost != null && cost.all { (key, value) ->
        val n = (value as? JsonPrimitive)?.intOrNull ?: return@all false
        val available = amount(key) ?: return@all false
        n in 0..available
    }

internal fun gengOfflineCounts(auto: JsonObject?): List<Int> =
    auto.array("counts").mapNotNull { (it as? JsonPrimitive)?.intOrNull }.filter { it in setOf(10, 20, 30) }.distinct()
internal fun gengDuration(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return when {
        s >= 3600 -> "${s / 3600} 小时 ${(s % 3600 + 59) / 60} 分"
        s >= 60 -> "${(s + 59) / 60} 分钟"
        else -> "$s 秒"
    }
}
