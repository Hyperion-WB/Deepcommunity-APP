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
)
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
)
@Serializable data class GengWallet(val tickets: Int, val coins: Int = 0, val gems: Int = 0)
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
)
@Serializable data class GengRecruitResult(
    val id: String, val rarity: String, val name: String? = null,
    val isNew: Boolean = false, val duplicate: Boolean = false, val shards: Int = 0,
    val pity: String? = null, val hero: GengHero? = null,
)
@Serializable data class GengMail(val items: List<GengMailItem> = emptyList())
@Serializable data class GengMailItem(
    val id: String, val title: String, val body: String = "", val materials: Map<String, Int> = emptyMap(),
    @SerialName("expires_at") val expiresAt: String, val claimed: Boolean = false,
)
@Serializable data class GengRaid(
    val week: Int, @SerialName("max_hp") val maxHp: Int,
    @SerialName("remaining_hp") val remainingHp: Int, val damage: Int,
    @SerialName("resets_at") val resetsAt: String,
)
@Serializable data class GengLeaderboard(val mode: String, val items: List<GengRank> = emptyList())
@Serializable data class GengRank(val rank: Int, @SerialName("user_id") val userId: String, val name: String, val score: Int)
