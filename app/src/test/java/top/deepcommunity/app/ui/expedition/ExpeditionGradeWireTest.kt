package top.deepcommunity.app.ui.expedition

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpeditionGradeWireTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true }

    @Test fun preservesOldRequestFieldsAndQuotesPaidSpend() {
        fun keys(payload: String) = json.parseToJsonElement(payload).jsonObject.keys
        assertEquals(setOf("action_id", "run_id", "revision", "plays"),
            keys(json.encodeToString(ExpeditionMoveRequest("id", "r1", 1, emptyList()))))
        assertFalse("expected_item_cost" in keys(json.encodeToString(
            ExpeditionMoveRequest("id", "r1", 1, listOf("card"), "brace"))))
        val costed = json.parseToJsonElement(json.encodeToString(
            ExpeditionMoveRequest("id", "r1", 1, listOf("card"), "brace_plus", 150))).jsonObject
        assertEquals("150", costed["expected_item_cost"].toString())
        assertEquals(setOf("action_id", "pool", "expected_cost"), keys(json.encodeToString(
            ExpeditionRedeemRequest("id", pool = "collector", expectedCost = 30))))
        assertEquals(setOf("action_id", "card_id"), keys(json.encodeToString(ExpeditionRedeemRequest("id", "spade"))))
    }

    @Test fun parsesRedemptionReceiptWithGradeAndKeepsLegacyOptional() {
        val modern = json.decodeFromString<ExpeditionReceipt>(
            """{"type":"redeem","card_id":"spade","rarity":"collector","grade":"SSS","best_grade":"SSS","upgraded":true,"shards_spent":30}"""
        )
        assertEquals(30, modern.shardsSpent)
        assertEquals("SSS", modern.drawItems().single().grade)
        assertTrue(modern.drawItems().single().upgraded)
        val old = json.decodeFromString<ExpeditionReceipt>("""{"type":"draw","card_id":"spade","rarity":"common"}""")
        assertNull(old.drawItems().single().grade)
        assertNull(old.shardsSpent)
    }

    @Test fun predictsCarryAndOrderedComboWithoutBoostingEnergy() {
        val active = json.decodeFromString<ExpeditionTurn>(
            """{"stage_id":"stage","deck":["a","b"],"turn":1,"max_turns":3,"energy":3,
              "hand":["a","b"],"goals":{},"progress":{},"forecast":{"name":"fine"},"status":"playing","log":[],
              "duel":{"hp":9,"max_hp":9,"enemy_hp":12,"enemy_max_hp":12,"intent":{"name":"hold","attack":2,"shield":1}},
              "card_grades":{"a":"B","b":"SSS"},"grade_bonus_pct":{"SSS":30},"grade_carry":{"growth":70}}"""
        )
        val first = ExpeditionCard("a", "A", "tool", "common", 0, "", mapOf("growth" to 1))
        val second = ExpeditionCard("b", "B", "crop", "rare", 0, "", mapOf("growth" to 1, "energy" to 1),
            ExpeditionCombo("tool", mapOf("growth" to 1), "link"))
        val catalog = listOf(first, second).associateBy { it.id }
        assertEquals(mapOf("growth" to 4), duelEffects(active, listOf("a", "b"), catalog))
        assertEquals(mapOf("growth" to 3), duelEffects(active, listOf("b", "a"), catalog))
    }
    @Test fun directShakeChecksOptInQuoteAndNeverRetriesPayment() {
        val profileJson = checkNotNull(javaClass.getResourceAsStream("/expedition/server-profile.json"))
            .bufferedReader().use { it.readText() }
        val profile = json.decodeFromString<ExpeditionProfile>(profileJson)
        val state = ExpeditionUiState(profile = profile)
        val price = profile.draw.cost
        assertTrue(expeditionCanShakeDraw(state, price))
        assertFalse(expeditionCanShakeDraw(state, 0))
        assertFalse(expeditionCanShakeDraw(state, price - 1))
        assertFalse(expeditionCanShakeDraw(state.copy(profile = profile.copy(coins = price - 1)), price))
        for (blocked in listOf(state.copy(busy = true), state.copy(loading = true),
            state.copy(receipt = profile.event), state.copy(error = "price"), state.copy(pendingDrawCount = 1),
            state.copy(pendingPool = "standard"), state.copy(pendingPaidItem = true), state.copy(profile = null))) {
            assertFalse(expeditionCanShakeDraw(blocked, price))
        }
    }
}
