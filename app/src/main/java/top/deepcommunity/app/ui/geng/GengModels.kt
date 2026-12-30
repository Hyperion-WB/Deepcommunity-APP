package top.deepcommunity.app.ui.geng

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable data class GengSnapshot(
    val revision: Int,
    val view: GengView,
    @SerialName("leaderboard_opt_in") val leaderboardOptIn: Boolean = false,
    val message: String? = null,
    val replayed: Boolean = false,
    val battle: JsonObject? = null,
    val settlement: String? = null,
)
@Serializable data class GengReplay(val revision: Int, val battle: JsonObject)

@Serializable data class GengView(
    val revision: Int,
    val wallet: GengWallet,
    val pity: GengPity,
    val owned: List<GengHero> = emptyList(),
    val team: List<String?> = emptyList(),
    val teamMembers: List<GengHero?> = emptyList(),
    val recruitResults: List<GengRecruitResult> = emptyList(),
    val records: JsonObject? = null,
    val mode: JsonObject? = null,
    val lastBattle: JsonObject? = null,
    val idle: JsonObject? = null,
    val daily: JsonObject? = null,
    val presets: List<List<String?>?> = emptyList(),
    val bossPractice: List<JsonObject> = emptyList(),
    val weekly: JsonObject? = null,
    val jars: List<JsonObject> = emptyList(),
    val crispsExchange: JsonObject? = null,
    val farm: JsonObject? = null,
    val chests: List<JsonObject> = emptyList(),
    val collection: JsonObject? = null,
    val achievements: List<JsonObject> = emptyList(),
    val fixed: List<JsonObject> = emptyList(),
    val shop: List<JsonObject> = emptyList(),
    val fish: JsonObject? = null,
    val shopRefreshSeconds: Int = 0,
    val camp: JsonObject? = null,
    val endgame: JsonObject? = null,
    val offlineAuto: JsonObject? = null,
    val tacticalSets: JsonObject? = null,
)
@Serializable data class GengWallet(val tickets: Int, val coins: Int = 0, val gems: Int = 0,
    val experience: Int = 0, val pearls: Int = 0, val fragments: Int = 0, val crisps: Int = 0,
    val sweeps: Int = 0, val medals: Int = 0, val gear: Int = 0, val essence: Int = 0,
)
@Serializable data class GengPity(
    val draws: Int,
    val single: Boolean,
    val ten: Boolean,
    val remainingLegendary: Int = 60,
    val remainingFeatured: Int = 120,
    val featuredId: String? = null,
    val featuredName: String? = null,
    val probabilities: Map<String, Double> = emptyMap(),
)
@Serializable data class GengHero(
    val id: String, val name: String, val rarity: String, val portrait: Int = 0,
    val level: Int = 1, val stars: Int = 1, val faction: String = "", val role: String = "",
    val skillName: String = "", val description: String = "",
    val shards: Int = 0, val hp: Int = 0, val attack: Int = 0, val defense: Int = 0, val power: Int = 0,
    val gear: Map<String, Int>? = null, val upgradeCost: JsonObject? = null,
    val gearCosts: Map<String, JsonObject> = emptyMap(), val starCost: Int = 0,
    val canUpgrade: Boolean = false, val canStar: Boolean = false,
    val fishSpiritId: String? = null, val signature: JsonObject? = null,
    val upgradeBatch: GengUpgradeBatch? = null,
    val gearTactics: Map<String, String> = emptyMap(),
    val reforgeCosts: Map<String, JsonObject> = emptyMap(),
    val tacticSet: JsonObject? = null,
)
@Serializable data class GengUpgradeBatch(
    val count: Int = 0, val cost: JsonObject? = null, val targetLevel: Int = 0,
)
@Serializable data class GengRecruitResult(
    val id: String, val rarity: String, val name: String? = null,
    val isNew: Boolean = false, val duplicate: Boolean = false, val shards: Int = 0,
    val pity: String? = null, val hero: GengHero? = null,
)
@Serializable data class GengMail(val items: List<GengMailItem> = emptyList())
@Serializable data class GengMailItem(
    val id: String, val title: String, val body: String = "", val materials: Map<String, Int> = emptyMap(),
    @SerialName("expires_at") val expiresAt: String, val claimed: Boolean = false, val expired: Boolean = false,
)
@Serializable data class GengRaid(
    val week: Int, @SerialName("max_hp") val maxHp: Int,
    @SerialName("remaining_hp") val remainingHp: Int, val damage: Int,
    @SerialName("resets_at") val resetsAt: String,
    @SerialName("personal_contributed") val personalContributed: Int? = null,
    @SerialName("personal_cap") val personalCap: Int? = null,
    @SerialName("personal_remaining") val personalRemaining: Int? = null,
    @SerialName("day_contributed") val dayContributed: Int? = null,
    @SerialName("active_count") val activeCount: Int? = null,
    val frozen: Boolean? = null,
)
@Serializable data class GengLeaderboard(val mode: String, val items: List<GengRank> = emptyList())
@Serializable data class GengRank(val rank: Int, @SerialName("user_id") val userId: String, val name: String, val score: Int)
