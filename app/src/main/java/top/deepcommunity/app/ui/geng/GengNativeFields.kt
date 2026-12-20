package top.deepcommunity.app.ui.geng

import kotlinx.serialization.json.*

internal fun JsonObject?.field(key: String) = this?.get(key) as? JsonObject
internal fun JsonObject?.array(key: String) = (this?.get(key) as? JsonArray).orEmpty()
internal fun JsonObject?.rows(key: String) = array(key).mapNotNull { it as? JsonObject }
internal fun JsonObject?.value(key: String): String = (this?.get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()
internal fun JsonObject?.number(key: String): Int = (this?.get(key) as? JsonPrimitive)?.intOrNull ?: 0
internal fun JsonObject?.flag(key: String): Boolean = (this?.get(key) as? JsonPrimitive)?.booleanOrNull == true
internal fun JsonObject?.labels(key: String) = array(key).mapNotNull { (it as? JsonPrimitive)?.contentOrNull }

internal val gengModes = linkedMapOf("story" to "主线", "tower" to "古塔", "trial" to "试炼", "arena" to "竞技演习", "raid" to "全站首领")
internal val gengSlots = linkedMapOf("weapon" to "武器", "helmet" to "头盔", "armor" to "护甲", "charm" to "饰品", "signature" to "本命")
internal val gengRoles = mapOf("tank" to "护卫", "warrior" to "战士", "assassin" to "刺客", "mage" to "术士", "support" to "辅助")
internal val gengFactions = mapOf("cute" to "萌系", "absurd" to "抽象", "valor" to "光之", "odd" to "怪奇", "rift" to "混沌")
internal val gengMaterials = mapOf("coins" to "铜币", "tickets" to "泡泡", "experience" to "经验", "pearls" to "珍珠", "gems" to "白玉", "fragments" to "万能碎碎", "sweeps" to "扫荡券", "medals" to "勋章", "gear" to "装备件", "essence" to "本命结晶", "crisps" to "进阶脆片", "chest" to "宝箱")
internal val gengChests = mapOf("wood" to "木箱", "bronze" to "铜箱", "gold" to "金箱", "rainbow" to "彩宝箱")
internal fun gengMaterial(key: String) = gengMaterials[key] ?: key
internal fun JsonObject?.gengPoints(): String = this.orEmpty().mapNotNull { (k, item) ->
    val v = (item as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
    if (v == "0") null else if (k == "chest") (gengChests[v] ?: "宝箱") else "${gengMaterial(k)} $v"
}.joinToString(" · ")
internal fun JsonObject?.gengIdentity(key: String): String? = value(key).takeIf(String::isNotBlank)

internal data class GengNextRun(val mode: String, val startRevision: Int, val remaining: Int)
internal fun GengNextRun.afterBattle(current: GengSnapshot?, battle: JsonObject?): GengNextRun? =
    if (current == null || current.revision <= startRevision || battle.value("mode") != mode ||
        !battle.flag("won") || remaining <= 1 || !current.view.mode.field(mode).flag("available")) null
    else copy(startRevision = current.revision, remaining = remaining - 1)

/** Optional Web combat cue. Older cloud records omit it; invalid data must not invent an attack. */
internal data class GengCombatCue(val attacker: Int, val target: Int, val flags: Int, val damage: Int) {
    val blocked: Boolean get() = (flags and 1) != 0
    val broken: Boolean get() = (flags and 2) != 0
    val critical: Boolean get() = (flags and 4) != 0
}
internal fun JsonObject?.combatCue(): GengCombatCue? {
    val raw = array("cue")
    if (raw.size != 4) return null
    val values = raw.map { (it as? JsonPrimitive)?.intOrNull ?: return null }
    val (attacker, target, flags, damage) = values
    if (attacker !in -5..5 || target !in -5..5 || attacker == 0 || target == 0 ||
        (attacker > 0) == (target > 0) || flags !in 0..15 || damage < 0) return null
    return GengCombatCue(attacker, target, flags, damage)
}
