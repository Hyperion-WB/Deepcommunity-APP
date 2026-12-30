package top.deepcommunity.app.ui.geng

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class GengExpansionPolicyTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val fixture = """
        {"revision":4,"wallet":{"tickets":15,"coins":9000},"pity":{"draws":4,"single":true,"ten":true},
         "owned":[{"id":"h01","name":"前排甲","rarity":"SR"},{"id":"h02","name":"闲置乙","rarity":"R"},{"id":"h03","name":"远征丙","rarity":"R"},{"id":"h04","name":"闲置丁","rarity":"SSR"}],
         "team":["h01",null,null,null,null],"presets":[["h03",null,null,null,null]],
         "camp":{"level":2,"activeHeroIds":["h03"],"routes":[{"id":"2h","name":"郊野摸鱼","crew":2,"unlocked":true},{"id":"8h","crew":4,"unlocked":false}],
                 "slots":[{"slot":0,"unlocked":true,"job":{"lineup":["h03",null,null,null,null]}},{"slot":1,"unlocked":true,"job":null},{"slot":2,"unlocked":false,"job":null}]},
         "endgame":{"endless":{"unlocked":true},"weeklyTrial":{"unlocked":false},"ruins":{"unlocked":true}},
         "offlineAuto":{"active":false,"available":true,"counts":[10,20,30,200]},
         "tacticalSets":{"unlocked":true}}
    """.trimIndent()
    private val view get() = json.decodeFromString<GengView>(fixture)

    @Test fun expeditionOnlyIncludesOwnedIdleDistinctHeroesAndFiveSlotWire() {
        val v = view
        assertEquals(listOf("h02", "h04"), v.availableExpeditionHeroes().map { it.id })
        val payload = v.expeditionPayload(1, "2h", listOf("h02", "h04"))
        assertEquals(buildJsonObject {
            put("slot",1); put("route","2h"); putJsonArray("lineup") { add("h02"); add("h04"); repeat(3) { add(JsonNull) } }
        }, payload)
        assertNull(v.expeditionPayload(0,"2h",listOf("h02","h04")))
        assertNull(v.expeditionPayload(2,"2h",listOf("h02","h04")))
        assertNull(v.expeditionPayload(1,"8h",listOf("h02","h04")))
        assertNull(v.expeditionPayload(1,"2h",listOf("h03","h04")))
        assertNull(v.expeditionPayload(1,"2h",listOf("h01","h02")))
        assertNull(v.expeditionPayload(1,"2h",listOf("h02","h02")))
    }
    @Test fun onePersistedActionKeepsRevisionAndRequestUuid() {
        val payload = view.expeditionPayload(1, "2h", listOf("h02", "h04"))!!
        val fields = buildJsonObject { payload.forEach { (k,v) -> put(k,v) }; put("type","expedition_start") }
        val id = "030f7c33-e78c-4c14-84b5-da19b52bab6e"
        val pending = GengPendingMutation(4,id,"action",fields)
        assertTrue(pending.isRestorable()); assertTrue(pending.canReconcile())
        assertEquals(4,pending.wire().number("revision"))
        assertEquals(id,pending.wire().value("request_id"))
        assertEquals("expedition_start",pending.wire().value("type"))
        assertEquals(5,pending.wire().array("lineup").size)
    }
    @Test fun offlineProgressPreventsBattleAndRosterMutationButPermitsServerCollection() {
        val active = view.copy(offlineAuto = buildJsonObject { put("active", true) })
        assertFalse(active.allowsExpansionAction("battle", buildJsonObject { put("mode","story") }))
        assertFalse(active.allowsExpansionAction("ruins_choose", buildJsonObject { put("id","hunter") }))
        assertFalse(active.allowsExpansionAction("recruit", buildJsonObject { put("count",1) }))
        assertFalse(GengSnapshot(4,active).canRecruit(1))
        assertTrue(active.allowsExpansionAction("auto_collect",buildJsonObject {}))
        assertTrue(active.allowsExpansionAction("expedition_claim_all",buildJsonObject {}))
        assertFalse(view.allowsExpansionAction("team",buildJsonObject { put("slot",1); put("id","h03") }))
        assertFalse(view.allowsExpansionAction("gear_reforge",buildJsonObject { put("id","h03") }))
        assertFalse(view.allowsExpansionAction("preset_load",buildJsonObject { put("slot",0) }))
        assertTrue(view.allowsExpansionAction("team",buildJsonObject { put("id","h02") }))
    }
    @Test fun projectionModesAreAbsentOnOlderServerAndAuthoritativeOnNewerServer() {
        val legacy = GengView(4,GengWallet(10),GengPity(0,true,true))
        assertEquals(gengModes,expansionBattleModes(legacy))
        assertFalse(expansionCampModes(legacy).containsKey("expedition"))
        assertTrue(expansionBattleModes(view).keys.containsAll(listOf("offline","endless","weeklyTrial","ruins")))
        assertTrue(expansionCampModes(view).keys.containsAll(listOf("expedition","newbie","cosmetics")))
        assertEquals(listOf(10,20,30),gengOfflineCounts(view.offlineAuto))
        assertFalse(view.wallet.canPay(buildJsonObject { put("coins",9001) }))
        assertTrue(view.wallet.canPay(buildJsonObject { put("coins",9000) }))
        assertFalse(view.wallet.canPay(buildJsonObject { put("unknown",1) }))
    }
    @Test fun raidPersonalLimitNeverAllowsAnotherChallengeAfterItIsExhausted() {
        val base = GengRaid(1,10000,5000,5000,"2027-01-01T00:00:00Z")
        assertTrue(base.mayChallenge())
        assertFalse(base.copy(personalRemaining = 0).mayChallenge())
        assertFalse(base.copy(remainingHp = 0,personalRemaining = 100).mayChallenge())
        assertTrue(base.copy(personalRemaining = 100).mayChallenge())
    }
}
