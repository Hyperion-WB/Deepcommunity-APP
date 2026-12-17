package top.deepcommunity.app.ui.expedition

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class ExpeditionDrawRequest(
    @SerialName("action_id") val actionId: String, val count: Int, @SerialName("expected_cost") val expectedCost: Int
)
@OptIn(ExperimentalSerializationApi::class)
@Serializable data class ExpeditionRedeemRequest(
    @SerialName("action_id") val actionId: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("card_id") val cardId: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val pool: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("expected_cost") val expectedCost: Int? = null
)
@Serializable data class ExpeditionClaimRequest(
    @SerialName("action_id") val actionId: String, @SerialName("milestone_id") val milestoneId: String
)
@OptIn(ExperimentalSerializationApi::class)
@Serializable data class ExpeditionStartRequest(
    @SerialName("action_id") val actionId: String, @SerialName("stage_id") val stageId: String,
    val deck: List<String>, val weekly: Boolean, val replace: Boolean,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("capacity_permit") val capacityPermit: Boolean = false
)
@OptIn(ExperimentalSerializationApi::class)
@Serializable data class ExpeditionMoveRequest(
    @SerialName("action_id") val actionId: String, @SerialName("run_id") val runId: String,
    val revision: Int, val plays: List<String>,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val item: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("expected_item_cost") val expectedItemCost: Int? = null
)

@Serializable data class ExpeditionCombo(val after: String, val effects: Map<String,Int>, val label: String)
@Serializable data class ExpeditionCard(
    val id: String, val name: String, val family: String, val rarity: String, val cost: Int, val description: String,
    val effects: Map<String,Int>, val combo: ExpeditionCombo? = null,
    @SerialName("farm_key") val farmKey: String? = null, @SerialName("redeem_cost") val redeemCost: Int? = null,
    @SerialName("deck_value") val deckValue: Int? = null
)
@Serializable data class ExpeditionWeather(val name: String, val resource: String? = null, val loss: Int = 0)
@Serializable data class ExpeditionDuelMove(val name: String, val attack: Int, val shield: Int)
@Serializable data class ExpeditionDuelStage(
    @SerialName("player_hp") val playerHp: Int, @SerialName("enemy_hp") val enemyHp: Int,
    val moves: List<ExpeditionDuelMove>
)
@Serializable data class ExpeditionDuelItem(
    val id: String, val name: String, val description: String,
    val heal: Int = 0, val guard: Int = 0, val pierce: Int = 0, val cost: Int = 0
)
@Serializable data class ExpeditionDuelExchange(
    val damage: Int, val blocked: Int, val taken: Int, val healed: Int,
    @SerialName("enemy_cancelled") val enemyCancelled: Boolean, val move: String,
    @SerialName("enemy_blocked") val enemyBlocked: Int, val item: String? = null
)
@Serializable data class ExpeditionDuelTurn(
    val hp: Int, @SerialName("max_hp") val maxHp: Int,
    @SerialName("enemy_hp") val enemyHp: Int, @SerialName("enemy_max_hp") val enemyMaxHp: Int,
    val intent: ExpeditionDuelMove, val last: ExpeditionDuelExchange? = null,
    @SerialName("item_used") val itemUsed: String? = null, val items: List<ExpeditionDuelItem> = emptyList()
)
@Serializable data class ExpeditionStage(
    val id: String, val name: String, val chapter: String, val boss: Boolean, val description: String,
    @SerialName("max_turns") val maxTurns: Int, val goals: Map<String,Int>, val forecast: List<ExpeditionWeather>, val duel: ExpeditionDuelStage? = null
)
@Serializable data class ExpeditionTurn(
    @SerialName("stage_id") val stageId: String, val deck: List<String>, val turn: Int, @SerialName("max_turns") val maxTurns: Int,
    val energy: Int, val hand: List<String>, val goals: Map<String,Int>, val progress: Map<String,Int>, val forecast: ExpeditionWeather,
    val status: String, val log: List<String>, val score: Int? = null, @SerialName("cleared_turn") val clearedTurn: Int? = null,
    val duel: ExpeditionDuelTurn? = null,
    @SerialName("card_grades") val cardGrades: Map<String, String> = emptyMap(),
    @SerialName("grade_bonus_pct") val gradeBonusPct: Map<String, Int> = emptyMap(),
    @SerialName("grade_carry") val gradeCarry: Map<String, Int> = emptyMap()
)
@Serializable data class ExpeditionRun(
    val id: String, val revision: Int, val weekly: Boolean, @SerialName("stage_id") val stageId: String, val state: ExpeditionTurn,
    @SerialName("week_key") val weekKey: String? = null, @SerialName("saved_at") val savedAt: Long? = null,
    @SerialName("deck_cap") val deckCap: Int? = null
)
@Serializable data class ExpeditionMilestone(
    val id: String, val label: String, @SerialName("card_id") val cardId: String, val eligible: Boolean, val claimed: Boolean
)
@Serializable data class ExpeditionWeekly(
    val id: String, val key: String, val stage: ExpeditionStage, @SerialName("stage_id") val stageId: String, val deck: List<String>,
    @SerialName("starts_at") val startsAt: Long, @SerialName("ends_at") val endsAt: Long
)
@Serializable data class ExpeditionDrawItem(
    @SerialName("card_id") val cardId: String, val rarity: String, val duplicate: Boolean = false,
    @SerialName("shards_added") val shardsAdded: Int = 0, val guaranteed: Boolean = false, val grade: String? = null,
    @SerialName("best_grade") val bestGrade: String? = null, val upgraded: Boolean = false
)
@Serializable data class ExpeditionReceipt(
    val type: String, @SerialName("card_id") val cardId: String? = null, val rarity: String? = null,
    val duplicate: Boolean = false, @SerialName("shards_added") val shardsAdded: Int = 0, val guaranteed: Boolean = false,
    val count: Int = 1, @SerialName("coins_spent") val coinsSpent: Int = 0, val results: List<ExpeditionDrawItem> = emptyList(),
    @SerialName("new_best") val newBest: Boolean = false,
    @SerialName("shards_spent") val shardsSpent: Int? = null,
    @SerialName("item_spent") val itemSpent: Int? = null,
    val grade: String? = null,
    @SerialName("best_grade") val bestGrade: String? = null, val upgraded: Boolean = false
) {
    fun drawItems(): List<ExpeditionDrawItem> {
        if (type !in setOf("draw", "redeem")) return emptyList()
        if (results.isNotEmpty()) return results
        return if (cardId != null && rarity != null) listOf(ExpeditionDrawItem(cardId, rarity, duplicate, shardsAdded, guaranteed, grade, bestGrade, upgraded))
        else emptyList()
    }
}
@Serializable data class ExpeditionDraw(
    val cost: Int, val odds: Map<String,Int>, val guarantee: Int,
    @SerialName("duplicate_shards") val duplicateShards: Map<String,Int> = emptyMap()
)
@Serializable data class ExpeditionStageFlag(val id: String, val chapter: String, val unlocked: Boolean, val cleared: Boolean)
@Serializable data class ExpeditionCampaign(
    val stages: List<ExpeditionStageFlag>, @SerialName("active_chapter") val activeChapter: String? = null,
    val cleared: Int, val total: Int
)
@Serializable data class ExpeditionDeckBudget(
    val base: Int, val expanded: Int, @SerialName("permit_cost") val permitCost: Int, val points: Map<String, Int>
)
@Serializable internal data class ExpeditionPaidItem(val stageId: String, val runId: String, val revision: Int, val plays: List<String>, val item: String, val cost: Int)
@Serializable internal data class ExpeditionPermitStart(val stageId: String, val deck: List<String>, val replace: Boolean)

internal fun ExpeditionCard.deckPoints(budget: ExpeditionDeckBudget): Int =
    deckValue ?: budget.points[rarity] ?: 0

internal fun ExpeditionDeckBudget.total(deck: List<String>, catalog: Map<String, ExpeditionCard>): Int =
    deck.sumOf { catalog[it]?.deckPoints(this) ?: 0 }

@Serializable data class ExpeditionSupplyShop(
    @SerialName("capacity_permit_cost") val capacityPermitCost: Int, val items: List<ExpeditionDuelItem> = emptyList()
)

@Serializable data class ExpeditionProfile(
    val cards: List<ExpeditionCard>, val stages: List<ExpeditionStage>, @SerialName("starter_deck") val starterDeck: List<String>,
    val collection: List<String>, val shards: Int, val coins: Int, val pity: Int, val draw: ExpeditionDraw,
    @SerialName("redemption_costs") val redemptionCosts: Map<String,Int> = emptyMap(),
    val milestones: List<ExpeditionMilestone>, val cleared: List<String>, val weekly: ExpeditionWeekly,
    val run: ExpeditionRun? = null, @SerialName("campaign_run") val campaignRun: ExpeditionRun? = null,
    @SerialName("weekly_run") val weeklyRun: ExpeditionRun? = null, val campaign: ExpeditionCampaign? = null,
    val event: ExpeditionReceipt? = null, @SerialName("deck_budget") val deckBudget: ExpeditionDeckBudget? = null,
    @SerialName("card_grades") val cardGrades: Map<String, String> = emptyMap(),
    @SerialName("grade_bonus_pct") val gradeBonusPct: Map<String, Int> = emptyMap(),
    @SerialName("grade_odds") val gradeOdds: Map<String, Int> = emptyMap(),
    @SerialName("redeem_pools") val redeemPools: Map<String, Int> = emptyMap(),
    @SerialName("supply_shop") val supplyShop: ExpeditionSupplyShop? = null
) {
    fun runFor(weekly: Boolean): ExpeditionRun? =
        (if (weekly) weeklyRun else campaignRun) ?: run?.takeIf { it.weekly == weekly }

    fun isUnlocked(stageId: String): Boolean = campaign?.stages?.firstOrNull { it.id == stageId }?.unlocked == true
}
@Serializable data class ExpeditionRankEntry(
    val rank: Int, @SerialName("user_id") val userId: String, val name: String, val score: Int, val turns: Int,
    @SerialName("replay_id") val replayId: String? = null
)
@Serializable data class ExpeditionLeaderboard(
    @SerialName("week_key") val weekKey: String, @SerialName("group_id") val groupId: String? = null,
    val entries: List<ExpeditionRankEntry>
)
@Serializable data class ExpeditionReplay(
    @SerialName("stage_id") val stageId: String, val deck: List<String>, val moves: List<List<String>>, val score: Int, val turns: Int,
    @SerialName("week_key") val weekKey: String
)
data class ExpeditionGroup(val id: String, val name: String)
data class ExpeditionTurnSelection(val energy: Int, val links: Int)

fun validateExpeditionTurn(
    board: ExpeditionTurn, ids: List<String>, cards: Map<String,ExpeditionCard>,
): ExpeditionTurnSelection? {
    if (board.status != "playing" || ids.size > 2 || ids.toSet().size != ids.size) return null
    var energy = board.energy
    var links = 0
    var previous: ExpeditionCard? = null
    for (id in ids) {
        val card = cards[id] ?: return null
        if (id !in board.hand || card.cost > energy || card.cost < 0) return null
        val combo = card.combo?.takeIf { previous != null && it.after == previous?.family }
        energy += (card.effects["energy"] ?: 0) + (combo?.effects?.get("energy") ?: 0) - card.cost
        if (combo != null) links++
        previous = card
    }
    return ExpeditionTurnSelection(energy, links)
}

fun expeditionQuote(unit: Int, count: Int): Int? =
    (unit.toLong() * count).takeIf { count in setOf(1, 10) && unit > 0 && it <= Int.MAX_VALUE }?.toInt()
