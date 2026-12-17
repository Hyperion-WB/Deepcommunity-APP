package top.deepcommunity.app

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.expedition.*

class ExpeditionWireTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true }
    private val fixture = javaClass.getResourceAsStream("/expedition/server-profile.json")!!
        .bufferedReader().use { it.readText() }
    private val profile by lazy { json.decodeFromString<ExpeditionProfile>(fixture) }

    @Test fun parsesExactWebSnapshotAndOrderedTenCardReceipt() {
        assertEquals(44, profile.stages.size)
        assertEquals(40, profile.cards.size)
        assertEquals(7, profile.stages.count { it.boss })
        assertEquals(8, profile.starterDeck.size)
        assertEquals(50, profile.draw.guarantee)
        assertEquals(500, profile.draw.cost)
        assertEquals(10_000, profile.coins)
        assertEquals(9, profile.pity)
        val receipt = requireNotNull(profile.event)
        assertEquals(10, receipt.drawItems().size)
        assertEquals(5_000, receipt.coinsSpent)
        assertTrue(receipt.drawItems().first().guaranteed)
        assertTrue(receipt.drawItems().drop(1).none { it.guaranteed })
        assertEquals(receipt.shardsAdded, receipt.drawItems().sumOf { it.shardsAdded })
        assertEquals(2, listOf(profile.runFor(false), profile.runFor(true)).map { requireNotNull(it).id }.distinct().size)
        assertEquals(profile.stages.first().id, profile.runFor(false)?.stageId)
        assertEquals(profile.weekly.key, profile.runFor(true)?.weekKey)
        assertTrue(profile.isUnlocked(profile.stages.first().id))
        assertFalse(profile.isUnlocked(profile.stages.last().id))
    }

    @Test fun keepsLegacySingleReceiptAndSendsExplicitTotalQuote() {
        val old = json.decodeFromString<ExpeditionReceipt>("""{"type":"draw","card_id":"spade","rarity":"common","duplicate":true,"shards_added":1,"coins_spent":500}""")
        assertEquals("spade", old.drawItems().single().cardId)
        val body=json.parseToJsonElement(json.encodeToString(ExpeditionDrawRequest("id", 10, 5_000))).jsonObject
        assertEquals(setOf("action_id","count","expected_cost"),body.keys)
        assertEquals("5000",body["expected_cost"].toString())
        assertEquals(500, expeditionQuote(500,1))
        assertEquals(5000, expeditionQuote(500,10))
        assertNull(expeditionQuote(500,2))
        assertNull(expeditionQuote(Int.MAX_VALUE,10))
        assertNull(expeditionQuote(0,1))
    }

    @Test fun validatesOrderedEnergyAndExcludesDuplicateOrUnplayableSelections() {
        val deck = profile.cards.associateBy { it.id }
        val turn = requireNotNull(profile.runFor(false)).state
        assertEquals(turn.energy,validateExpeditionTurn(turn,emptyList(),deck)?.energy)
        assertNotNull(validateExpeditionTurn(turn,listOf("watering_can","carrot"),deck))
        assertEquals(1,validateExpeditionTurn(turn,listOf("watering_can","carrot"),deck)?.links)
        assertEquals(0,validateExpeditionTurn(turn,listOf("carrot","watering_can"),deck)?.links)
        assertNull(validateExpeditionTurn(turn,listOf("carrot","carrot"),deck))
        assertNull(validateExpeditionTurn(turn.copy(energy=0),listOf("carrot"),deck))
        assertNull(validateExpeditionTurn(turn,listOf("spade"),deck))
        assertNull(validateExpeditionTurn(turn.copy(status="won"),emptyList(),deck))
    }
}
