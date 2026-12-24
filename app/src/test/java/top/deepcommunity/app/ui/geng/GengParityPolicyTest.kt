package top.deepcommunity.app.ui.geng

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class GengParityPolicyTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun obj(s: String) = json.parseToJsonElement(s).jsonObject
    private val uuid = "415853f7-6798-46f0-b105-d8f06194315d"
    private fun snapshot(rev: Int) = GengSnapshot(rev,
        GengView(rev, GengWallet(6), GengPity(1,true,false), mode=obj("""{"story":{"available":true}}""")))

    @Test fun summaryProjectionRetainsOriginalUuidAndOnlyStoryBattle() {
        val req = GengPendingMutation(10,uuid,"action_summary",obj("""{"type":"battle","mode":"story","meal":null}"""))
        val replay = json.decodeFromString(GengPendingMutation.serializer(), json.encodeToString(GengPendingMutation.serializer(),req))
        assertTrue(replay.isRestorable())
        assertEquals(req.wire(),replay.wire())
        assertEquals("action_summary",replay.route)
        assertFalse(replay.copy(payload=obj("""{"type":"battle","mode":"tower"}""")).isRestorable())
        assertFalse(replay.copy(payload=obj("""{"type":"recruit","count":10}""")).isRestorable())
        assertFalse(replay.copy(count=10,beforeDraws=1).isRestorable())
        assertFalse(replay.copy(uuid="invalid").isRestorable())
    }

    @Test fun compactOrdinaryWinStillStopsOnDefeatOrStaleRevision() {
        val run = GengNextRun("story",10,3)
        val win = obj("""{"won":true,"mode":"story","stage":12,"summaryOnly":true}""")
        assertEquals(2,run.afterBattle(snapshot(11),win)?.remaining)
        assertNull(run.afterBattle(snapshot(10),win))
        assertNull(run.afterBattle(snapshot(11),obj("""{"won":false,"mode":"story","stage":20}""")))
        assertTrue(win.defeatRecap().isEmpty())
    }

    @Test fun defeatUsesActualRoundFactsAndDoesNotGuessOnMissingFrames() {
        val defeat = obj("""{"won":false,"mode":"story","frames":[
          {"round":0,"player":[{"id":"h1","name":"友方辅助","role":"support","hp":200},null],"foe":[{"id":"e1","name":"首领","hp":1000}]},
          {"round":2,"player":[{"id":"h1","name":"友方辅助","role":"support","hp":0},null],"foe":[{"id":"e1","name":"首领","hp":850,"shield":30}]}
        ]}""")
        val recap=defeat.defeatRecap()
        assertEquals(2,recap.size)
        assertTrue(recap[0].text.contains("第 2 回合") && recap[0].text.contains("友方辅助"))
        assertTrue(recap[1].text.contains("生命 850") && recap[1].text.contains("护盾 30"))
        assertTrue(obj("""{"won":false,"frames":[{"round":3}]}""").defeatRecap().isEmpty())
        assertTrue(obj("""{"frames":[{"round":0},{"round":1}]}""").defeatRecap().isEmpty())
        assertTrue(obj("""{"won":true,"frames":[{"round":0},{"round":1}]}""").defeatRecap().isEmpty())
    }

    @Test fun tenLevelUpgradeUsesExactServerPreviewAndOneRequest() {
        val cost = obj("""{"coins":120,"experience":40}""")
        val hero = GengHero("h01","伙伴","SR",level=197,canUpgrade=true,
            upgradeBatch=GengUpgradeBatch(3,cost,200))
        val wallet = GengWallet(1,coins=120,experience=40)
        assertEquals(3, hero.affordableUpgradeBatch(wallet)?.count)
        assertNull(hero.affordableUpgradeBatch(wallet.copy(coins=119)))
        assertNull(hero.copy(upgradeBatch=GengUpgradeBatch(3,cost,201)).affordableUpgradeBatch(wallet))
        assertNull(hero.copy(upgradeBatch=null).affordableUpgradeBatch(wallet))
        assertNull(hero.copy(canUpgrade=false).affordableUpgradeBatch(wallet))
        val req = GengPendingMutation(20, uuid, "action",obj("""{"type":"upgrade","id":"h01","count":10}"""))
        assertTrue(req.isRestorable())
        assertEquals(10,req.wire()["count"]?.jsonPrimitive?.int)
        assertEquals(uuid,req.wire()["request_id"]?.jsonPrimitive?.content)
    }

    @Test fun reconciliationNeverAcceptsUnknownOrOlderSettlement() {
        val attempt = GengPendingMutation(20, uuid, "action", obj("""{"type":"upgrade","id":"h01","count":10}"""))
        val restored = json.decodeFromString(GengPendingMutation.serializer(), json.encodeToString(GengPendingMutation.serializer(),attempt))
        assertEquals(attempt.wire(), restored.wire())
        assertTrue(restored.canReconcile())
        assertTrue(restored.copy(route="action_summary").canReconcile())
        assertFalse(restored.copy(route="mail").canReconcile())
        assertFalse(restored.copy(route="redeem").canReconcile())
        assertFalse(restored.copy(route="visibility").canReconcile())
        assertTrue(snapshot(20).copy(settlement="not_settled").validReconciliation(restored))
        assertTrue(snapshot(21).copy(settlement="settled").validReconciliation(restored))
        assertTrue(snapshot(45).copy(settlement="superseded").validReconciliation(restored))
        assertFalse(snapshot(20).copy(settlement="settled").validReconciliation(restored))
        assertFalse(snapshot(19).copy(settlement="not_settled").validReconciliation(restored))
        assertFalse(snapshot(21).copy(settlement="unknown").validReconciliation(restored))
        assertFalse(snapshot(21).copy(settlement="settled").validReconciliation(restored.copy(route="mail")))
    }
}
