package top.deepcommunity.app.ui.expedition

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ExpeditionQuickPlayTest {
    private val profile by lazy {
        val fixture = checkNotNull(javaClass.getResourceAsStream("/expedition/server-profile.json"))
            .bufferedReader().use { it.readText() }
        Json { ignoreUnknownKeys = true }.decodeFromString<ExpeditionProfile>(fixture)
    }

    @Test fun deckIsOwnedUniqueWithinBudgetAndStable() {
        val budget = ExpeditionDeckBudget(15,17,300,mapOf("common" to 1,"rare" to 2,"collector" to 4))
        val p = profile.copy(collection = profile.cards.map { it.id }.drop(1), deckBudget = budget)
        val deck = checkNotNull(expeditionSuggestedDeck(p))
        assertEquals(deck, expeditionSuggestedDeck(p))
        assertTrue(expeditionFreeDeck(p,deck))
        assertFalse(expeditionFreeDeck(p,deck.dropLast(1) + deck.first()))
        assertFalse(expeditionFreeDeck(p,deck.dropLast(1) + "not_owned"))
        assertNull(expeditionSuggestedDeck(p.copy(collection=deck.take(7))))
        assertNull(expeditionSuggestedDeck(p.copy(deckBudget=null)))
        val lookup = p.cards.associateBy { it.id }
        assertTrue(deck.take(4).any { lookup.getValue(it).cost <= 1 })
        assertTrue(deck.drop(4).any { lookup.getValue(it).cost <= 1 })
    }

    private val cards = listOf(
        ExpeditionCard("vine","藤","crop","common",2,"",mapOf("growth" to 7)),
        ExpeditionCard("reef","潮","fish","common",2,"",mapOf("tide" to 3)),
        ExpeditionCard("shell","护","tool","common",1,"",mapOf("guard" to 5)),
        ExpeditionCard("soup","汤","meal","common",1,"",mapOf("pantry" to 3))
    ).associateBy { it.id }

    private fun run(hp: Int, foe: Int, shield: Int): ExpeditionRun {
        val turn = ExpeditionTurn("intro",cards.keys.toList(),1,4,3,cards.keys.toList(),emptyMap(),emptyMap(),
            ExpeditionWeather("clear"),"playing",emptyList(),duel=ExpeditionDuelTurn(hp,10,foe,10,ExpeditionDuelMove("hit",5,shield)))
        return ExpeditionRun("id",1,false,"intro",turn)
    }

    @Test fun orderedRecommendationPrefersKillThenSurvival() {
        val lethal = checkNotNull(expeditionRecommend(run(1,3,10),cards))
        assertTrue(lethal.lethal)
        assertEquals(3,lethal.damage)
        assertTrue("reef" in lethal.plays)
        val healthy = checkNotNull(expeditionRecommend(run(1,9,10),cards))
        assertFalse(healthy.lethal)
        assertTrue(healthy.hp > 0)
        assertTrue("shell" in healthy.plays)
        assertNotNull(validateExpeditionTurn(run(1,9,10).state, healthy.plays, cards))
        val r = run(1,9,10)
        assertNull(expeditionRecommend(r.copy(weekly=true),cards))
        assertNull(expeditionRecommend(r.copy(state=r.state.copy(duel=null)),cards))
    }

    @Test fun nextOnlyUsesForwardServerUnlockedUnclearedStage() {
        val stage = profile.stages.first()
        val stages = (1..4).map { stage.copy(id="s$it") }
        val flags = listOf(ExpeditionStageFlag("s1",stage.chapter,true,true),ExpeditionStageFlag("s2",stage.chapter,false,false),
            ExpeditionStageFlag("s3",stage.chapter,true,true),ExpeditionStageFlag("s4",stage.chapter,true,false))
        val p=profile.copy(stages=stages,campaign=ExpeditionCampaign(flags,cleared=2,total=4))
        assertEquals("s4",expeditionNextQuickStage(p,"s1")?.id)
        assertNull(expeditionNextQuickStage(p,"s4"))
        assertNull(expeditionNextQuickStage(p,"unknown"))
    }
}
