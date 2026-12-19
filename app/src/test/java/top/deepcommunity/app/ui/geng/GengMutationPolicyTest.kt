package top.deepcommunity.app.ui.geng

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class GengMutationPolicyTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val requestId = "415853f7-6798-46f0-b105-d8f06194315d"
    private fun snapshot(revision: Int = 9, draws: Int = 4, balance: Int = 11, count: Int = 0): GengSnapshot =
        GengSnapshot(revision, GengView(revision, GengWallet(balance), GengPity(draws, balance >= 1, balance >= 10),
            recruitResults = List(count) { GengRecruitResult(id = "h07", rarity = "SR") }))

    @Test fun currentBackendUsesBooleanAvailabilityAndIntegerRevision() {
        val web = """{"revision":9,"leaderboard_opt_in":true,"updated_at":null,"view":{"revision":9,"wallet":{"tickets":11,"coins":1400,"sweeps":2},"pity":{"draws":4,"single":true,"ten":true,"probabilities":{"SSR":4.5,"N":45}},"recruitResults":[]}}"""
        val decoded = json.decodeFromString(GengSnapshot.serializer(), web)
        assertTrue(decoded.leaderboardOptIn)
        assertTrue(decoded.validResponse())
        assertEquals(11, decoded.view.wallet.tickets)
        assertEquals(true,decoded.view.pity.ten)
    }

    @Test fun retryRetainsExactWirePayloadAcrossProcessRestore() {
        val req = snapshot().recruitMutation(10, requestId)!!
        val restored = json.decodeFromString(GengPendingMutation.serializer(),
            json.encodeToString(GengPendingMutation.serializer(), req))
        assertEquals(req.wire(), restored.wire())
        assertEquals(setOf("type","count","revision","request_id"), restored.wire().keys)
        assertEquals(10,restored.wire().getValue("count").jsonPrimitive.int)
        assertEquals(9,restored.wire().getValue("revision").jsonPrimitive.int)
        assertEquals(requestId, restored.wire().getValue("request_id").jsonPrimitive.content)
    }

    @Test fun tenPullRequiresTenAndAvailabilityAndNoOtherQuantity() {
        assertNull(snapshot(balance=9).recruitMutation(10))
        assertNull(snapshot().recruitMutation(2))
        val s=snapshot()
        assertNull(s.copy(view=s.view.copy(pity=s.view.pity.copy(ten=false))).recruitMutation(10))
        assertNotNull(snapshot(balance=1).recruitMutation(1))
        assertNull(snapshot(balance=0).recruitMutation(1))
    }

    @Test fun receiptDoesNotAnimateOtherDevicesLaterDraw() {
        val req=snapshot().recruitMutation(1,requestId)!!
        assertNull(req.ownReceipt(snapshot(9,5,count=1)))
        assertNull(req.ownReceipt(snapshot(11,6,count=1).copy(replayed=true)))
        assertEquals("h07",req.ownReceipt(snapshot(10,5,count=1))?.single()?.id)
        assertEquals("h07",req.ownReceipt(snapshot(11,5,count=1).copy(replayed=true))?.single()?.id)
    }

    @Test fun staleOrInconsistentRevisionCannotBeCharged() {
        val s=snapshot()
        assertFalse(s.copy(revision = 8).validResponse())
        assertNull(s.copy(revision = 8).recruitMutation(1))
        assertFalse(s.validResponse(after = 9))
        assertTrue(s.validResponse(after = 8))
    }
}
