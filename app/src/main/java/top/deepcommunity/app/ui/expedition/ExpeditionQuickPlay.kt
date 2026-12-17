package top.deepcommunity.app.ui.expedition

internal fun expeditionFreeDeck(profile: ExpeditionProfile, deck: List<String>): Boolean {
    val budget = profile.deckBudget ?: return false
    if (deck.size != 8 || deck.distinct().size != 8 || !profile.collection.containsAll(deck)) return false
    val cards = profile.cards.associateBy { it.id }
    var cost = 0L
    for (id in deck) {
        val points = cards[id]?.deckPoints(budget) ?: return false
        if (points <= 0) return false
        cost += points
    }
    return cost <= budget.base
}

internal fun expeditionSuggestedDeck(profile: ExpeditionProfile): List<String>? {
    val budget = profile.deckBudget ?: return null
    val owned = profile.collection.toSet()
    val options = profile.cards.distinctBy { it.id }.filter {
        it.id in owned && it.deckPoints(budget) in 1..budget.base && it.cost in 0..3
    }
    if (options.size < 8) return null
    fun strength(card: ExpeditionCard): Int {
        fun value(effects: Map<String, Int>) = (effects["growth"] ?: 0) * 13 +
            (effects["tide"] ?: 0) * 14 + (effects["guard"] ?: 0) * 11 + (effects["pantry"] ?: 0) * 9
        val grade = profile.cardGrades[card.id]?.let { profile.gradeBonusPct[it] } ?: 0
        return (value(card.effects) * 4 + value(card.combo?.effects.orEmpty())) * (100 + grade) / 100 +
            (card.effects["energy"] ?: 0) * 38 - card.cost * 28
    }
    val ordered = options.sortedWith(compareBy<ExpeditionCard> { it.deckPoints(budget) }
        .thenBy { it.cost }.thenByDescending(::strength).thenBy { it.id })
    val selected = ordered.take(8).toMutableList()
    var points = selected.sumOf { it.deckPoints(budget).toLong() }
    if (points > budget.base) return null
    val softCheapFloor = minOf(4, selected.count { it.cost <= 1 })
    val strong = options.sortedWith(compareByDescending<ExpeditionCard>(::strength).thenBy { it.id })
    for (candidate in strong) {
        if (candidate in selected) continue
        val weakest = selected.indices.filter { i ->
            val old = selected[i]
            points - old.deckPoints(budget) + candidate.deckPoints(budget) <= budget.base &&
                (old.cost > 1 || candidate.cost <= 1 || selected.count { it.cost <= 1 } > softCheapFloor)
        }.minByOrNull { strength(selected[it]) } ?: continue
        val old = selected[weakest]
        if (strength(candidate) > strength(old)) {
            selected[weakest] = candidate
            points += candidate.deckPoints(budget) - old.deckPoints(budget)
        }
    }
    val queue = selected.sortedWith(compareBy<ExpeditionCard> { it.cost }.thenByDescending(::strength).thenBy { it.id })
    val a = mutableListOf<ExpeditionCard>()
    val b = mutableListOf<ExpeditionCard>()
    for (i in queue.indices step 2) {
        if (a.sumOf(::strength) <= b.sumOf(::strength)) { a.add(queue[i]); b.add(queue[i+1]) }
        else { b.add(queue[i]); a.add(queue[i+1]) }
    }
    return (a + b).map { it.id }.takeIf { expeditionFreeDeck(profile,it) }
}

internal fun expeditionNextQuickStage(profile: ExpeditionProfile, stageId: String): ExpeditionStage? {
    val index = profile.stages.indexOfFirst { it.id == stageId }
    if (index < 0) return null
    val flags = profile.campaign?.stages?.associateBy { it.id } ?: return null
    return profile.stages.drop(index + 1).firstOrNull { flags[it.id]?.let { f -> f.unlocked && !f.cleared } == true }
}

internal data class ExpeditionRecommendation(
    val plays: List<String>, val damage: Int, val blocked: Int, val healed: Int,
    val hp: Int, val lethal: Boolean, val links: Int, val pierce: Int
)

internal fun expeditionRecommend(run: ExpeditionRun, catalog: Map<String, ExpeditionCard>): ExpeditionRecommendation? {
    val board = run.state
    val duel = board.duel ?: return null
    if (run.weekly || board.status != "playing" || duel.enemyHp <= 0 || duel.hp <= 0) return null
    val hand = board.hand.distinct().take(4)
    val paths = buildList {
        add(emptyList<String>())
        hand.forEach { a -> add(listOf(a)); hand.forEach { b -> if (a != b) add(listOf(a,b)) } }
    }
    val candidates = paths.mapNotNull { ids ->
        val selection = validateExpeditionTurn(board, ids, catalog) ?: return@mapNotNull null
        val effect = duelEffects(board, ids, catalog)
        val pierce = effect["tide"] ?: 0
        val damage = minOf(duel.enemyHp, maxOf(0, (effect["growth"] ?: 0) - duel.intent.shield) + pierce)
        val lethal = damage >= duel.enemyHp
        val healed = minOf(duel.maxHp - duel.hp, effect["pantry"] ?: 0)
        val blocked = if (lethal) 0 else minOf(duel.intent.attack, effect["guard"] ?: 0)
        val hp = (duel.hp + healed - if (lethal) 0 else duel.intent.attack - blocked).coerceAtLeast(0)
        ExpeditionRecommendation(ids, damage, blocked, healed, hp, lethal, selection.links, pierce)
    }
    return candidates.maxWithOrNull(compareBy<ExpeditionRecommendation> { it.lethal }
        .thenBy { it.hp > 0 }
        .thenBy { if (board.turn >= board.maxTurns) it.damage * 12 + it.hp else it.damage * 4 + it.hp * (if (duel.hp <= duel.intent.attack + 1) 4 else 2) }
        .thenBy { it.damage }.thenBy { it.links }.thenBy { it.plays.size })?.takeIf { it.plays.isNotEmpty() }
}
