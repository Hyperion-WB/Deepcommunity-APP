package top.deepcommunity.app.ui.farm

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Response
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.api.ScratchApi
import top.deepcommunity.app.data.model.FarmStorageLot

class ScratchAndSaleTest {
    private val status = ScratchStatus(1, listOf(ScratchTier(200, 12, 6000, 9000)),
        550, emptyMap(), 0, 20000, 3, 350)

    @Test fun serverLimitsAndReserveAreBinding() {
        assertTrue(status.canBuy(200))
        assertFalse(status.canBuy(500))
        assertFalse(status.copy(balance = 549).canBuy(200))
        assertFalse(status.copy(counts = mapOf("200" to 3)).canBuy(200))
        assertFalse(status.copy(spent = 19801).canBuy(200))
        assertFalse(status.copy(rules_version = 2).canBuy(200))
    }

    @Test fun lostBuyReplyReusesOriginalIdAndCannotCrossLogins() = runBlocking {
        val orders = mutableListOf<ScratchPurchase>()
        var generation = 4L
        val saved = SavedStateHandle()
        val api = object : ScratchApi {
            override suspend fun scratchStatus(session: EditorSession) = Response.success(status)
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> {
                orders.add(request)
                throw java.io.IOException("connection lost")
            }
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> = error("unexpected")
        }
        fun open() = ScratchController(api, saved, { EditorSession(generation) }, { "account" }, this, {})
        val c = open()
        c.refresh()
        yield()
        c.buy(200)
        c.buy(200)
        yield()
        assertEquals(1, orders.size)
        val restored = open()
        restored.retryOrder()
        yield()
        assertEquals(2, orders.size)
        assertEquals(orders[0], orders[1])
        generation++
        restored.retryOrder()
        yield()
        assertEquals(2, orders.size)
    }

    @Test fun revealFailureKeepsReceiptAndRetriesSameTicket() = runBlocking {
        val receipt = ScratchTicket("ticket", 200, listOf(1), listOf(ScratchCell(1, 400)),
            400, 1, false)
        var attempt = 0
        val api = object : ScratchApi {
            override suspend fun scratchStatus(session: EditorSession) =
                Response.success(status.copy(pending = receipt))
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> =
                error("unexpected purchase")
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> {
                assertEquals(receipt.id, id)
                if (++attempt == 1) throw java.io.IOException("connection lost")
                return Response.success(status.copy(ticket = receipt.copy(revealed = true)))
            }
        }
        val controller = ScratchController(api, SavedStateHandle(), { EditorSession(1) },
            { "account" }, this, {})
        controller.refresh()
        yield()
        controller.reveal(receipt.id)
        yield()
        assertEquals(receipt, controller.state.value.status?.pending)
        assertNotNull(controller.state.value.error)
        controller.reveal(receipt.id)
        yield()
        assertEquals(2, attempt)
        assertTrue(controller.state.value.status?.ticket?.revealed == true)
    }

    @Test fun warehouseCanonicalDigestMatchesServerAndSkipsLockedLots() {
        val a = FarmStorageLot("a", "harvested", "tea", 2, preserved = true)
        val b = FarmStorageLot("b", "harvested", "tea", 3)
        val lots = listOf(b, a, a.copy(id = "f", bound = true), b.copy(id = "e", expiresAt = 99),
            a.copy(id = "c", cold = true), b.copy(id = "r", reserved = "locked"))
        val plan = scopedPreview(lots, FarmBarnFilter.Ambient, 100)!!
        assertEquals("fresh", plan.scope)
        assertEquals(5L, plan.items.single().amount)
        assertEquals("813c5d56803f2d2acc5961a39168fc5b7efd5ecb958318df444fde508c690520", plan.items.single().digest)
        assertEquals(2L, scopedPreview(lots, FarmBarnFilter.Cold, 100)!!.items.single().amount)
        assertNull(scopedPreview(lots, FarmBarnFilter.Near, 100))
    }
}
