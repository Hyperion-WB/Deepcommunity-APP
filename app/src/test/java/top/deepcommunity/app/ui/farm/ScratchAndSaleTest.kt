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

    @Test fun beijingMidnightRefreshIsReadOnlyAndDeduplicated() = runBlocking {
        var now = java.time.Instant.parse("2026-12-29T15:59:59Z").toEpochMilli()
        assertEquals(1000L, scratchMidnightDelay(now))
        val previous = scratchDay(now)
        var reads = 0
        val api = object : ScratchApi {
            override suspend fun scratchStatus(session: EditorSession): Response<ScratchStatus> {
                reads++
                return Response.success(if (reads == 1) status.copy(day = previous,
                    counts = mapOf("200" to 3), spent = 20000) else status.copy(day = scratchDay(now)))
            }
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> =
                error("day refresh must never purchase")
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> =
                error("day refresh must never reveal")
        }
        val c = ScratchController(api, SavedStateHandle(), { EditorSession(1) }, { "account" }, this, {}, { now })
        c.refresh()
        yield()
        c.refreshIfDayChanged()
        assertEquals(1, reads)
        assertFalse(c.state.value.status!!.canBuy(200))
        now += 1000
        assertEquals(previous + 1, scratchDay(now))
        c.refreshIfDayChanged()
        c.refreshIfDayChanged()
        yield()
        c.refreshIfDayChanged()
        assertEquals(2, reads)
        assertTrue(c.state.value.quotaFresh)
        assertTrue(c.state.value.status!!.canBuy(200))
    }

    @Test fun masksAndPendingReceiptSurviveFailedReadAndRecreation() = runBlocking {
        val ticket = ScratchTicket("ticket", 200, listOf(1), List(4) { ScratchCell(it, 0) }, 0, 0, false)
        var now = java.time.Instant.parse("2026-12-29T15:59:59Z").toEpochMilli()
        var reads = 0
        var owner = "account"
        val saved = SavedStateHandle()
        val api = object : ScratchApi {
            override suspend fun scratchStatus(session: EditorSession): Response<ScratchStatus> {
                if (++reads == 2) throw java.io.IOException("offline")
                return Response.success(status.copy(pending = ticket, day = scratchDay(now)))
            }
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> =
                error("unexpected purchase")
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> =
                error("unexpected reveal")
        }
        fun open() = ScratchController(api, saved, { EditorSession(1) }, { owner }, this, {}, { now })
        val c = open()
        c.refresh()
        yield()
        c.keepMasks(ticket, longArrayOf(0xffffL, 1, 0, -1))
        now += 1000
        c.refreshIfDayChanged()
        yield()
        assertEquals(ticket, c.state.value.status?.pending)
        assertFalse(c.state.value.quotaFresh)
        c.refreshIfDayChanged()
        assertEquals(2, reads)
        val restored = open()
        restored.refresh()
        yield()
        assertArrayEquals(longArrayOf(0xffffL, 1, 0, 0xffffffffL), restored.masksFor(ticket))
        assertArrayEquals(LongArray(4), restored.masksFor(ticket.copy(id = "other")))
        owner = "another"
        assertArrayEquals(LongArray(4), restored.masksFor(ticket))
        assertArrayEquals(LongArray(4), open().masksFor(ticket))
    }

    @Test fun readCrossingMidnightIsRecheckedOnce() = runBlocking {
        var now = java.time.Instant.parse("2026-12-29T15:59:59Z").toEpochMilli()
        val previous = scratchDay(now)
        var reads = 0
        val api = object : ScratchApi {
            override suspend fun scratchStatus(session: EditorSession): Response<ScratchStatus> {
                reads++
                if (reads == 1) {
                    now += 1000
                    return Response.success(status.copy(day = previous, spent = 20000))
                }
                return Response.success(status.copy(day = scratchDay(now)))
            }
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> =
                error("unexpected purchase")
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> =
                error("unexpected reveal")
        }
        val c = ScratchController(api, SavedStateHandle(), { EditorSession(1) }, { "account" }, this, {}, { now })
        c.refresh()
        yield()
        yield()
        assertEquals(2, reads)
        assertTrue(c.state.value.quotaFresh)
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
