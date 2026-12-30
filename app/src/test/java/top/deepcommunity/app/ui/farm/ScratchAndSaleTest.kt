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
import top.deepcommunity.app.data.model.GroupRoomDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import retrofit2.Retrofit

private abstract class ScratchTestApi : ScratchApi {
    override suspend fun scratchCells(session: EditorSession, id: String, request: ScratchCells): Response<ScratchCellReply> =
        error("unexpected cells")
    override suspend fun scratchRevealBatch(session: EditorSession, id: String): Response<ScratchStatus> = error("unexpected batch")
    override suspend fun scratchGroups(session: EditorSession): Response<List<GroupRoomDto>> = error("unexpected groups")
    override suspend fun scratchShare(session: EditorSession, id: String, request: ScratchShare): Response<ScratchShareResult> =
        error("unexpected share")
}

class ScratchAndSaleTest {
    private val status = ScratchStatus(1, listOf(ScratchTier(200, 12, 6000, 9000)),
        550, emptyMap(), 0, 20000, 3, 350)

    @Test fun serverLimitsAndReserveAreBinding() {
        assertTrue(status.canBuy(200))
        assertFalse(status.canBuy(500))
        assertFalse(status.copy(balance = 549).canBuy(200))
        assertFalse(status.copy(counts = mapOf("200" to 3)).canBuy(200))
        assertFalse(status.copy(spent = 19801).canBuy(200))
        assertTrue(status.copy(rules_version = 2).canBuy(200))
        assertFalse(status.copy(rules_version = 0).canBuy(200))
    }

    @Test fun lostBuyReplyReusesOriginalIdAndCannotCrossLogins() = runBlocking {
        val orders = mutableListOf<ScratchPurchase>()
        var generation = 4L
        val saved = SavedStateHandle()
        val api = object : ScratchTestApi() {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?) = Response.success(status)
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
        val api = object : ScratchTestApi() {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?) =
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
        val api = object : ScratchTestApi() {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?): Response<ScratchStatus> {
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
        val api = object : ScratchTestApi() {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?): Response<ScratchStatus> {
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
        val api = object : ScratchTestApi() {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?): Response<ScratchStatus> {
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

    @Test fun allSixTiersAndBatchLimitsComeFromServer() {
        val tiers = listOf(200 to 75, 500 to 45, 2000 to 30, 3000 to 23, 5000 to 15, 20000 to 8)
            .map { (price, limit) -> ScratchTier(price, 12, 6000, 9000, limit) }
        val full = status.copy(tiers = tiers, balance = 170000, daily_cap = 160000, per_tier = 15)
        assertEquals(75, full.remaining(200))
        assertEquals(50, full.maxQuantity(200))
        assertEquals(45, full.maxQuantity(500))
        assertEquals(30, full.maxQuantity(2000))
        assertEquals(23, full.maxQuantity(3000))
        assertEquals(15, full.maxQuantity(5000))
        assertEquals(8, full.maxQuantity(20000))
        assertTrue(full.canBuy(20000, 8))
        assertFalse(full.canBuy(20000, 9))
        assertEquals(1, full.copy(balance = 20350).maxQuantity(20000))
        assertEquals(0, full.copy(spent = 140001).maxQuantity(20000))
        assertEquals(3, full.copy(counts = mapOf("20000" to 5)).maxQuantity(20000))
        assertEquals(0, full.copy(tiers = emptyList()).maxQuantity(200))
        assertEquals(0, full.maxQuantity(-1))
    }

    @Test fun maskedReceiptsDecodeWithoutExposingUnconfirmedNumbers() {
        val json = Json { ignoreUnknownKeys = true }
        val pending = json.decodeFromString<ScratchTicket>("""{
            "id":"ticket","price":20000,"winning_numbers":[1,2,3,4,5],
            "cells":[{"number":0,"prize":0},{"number":null,"prize":null},{"number":22,"prize":40000},{"number":1,"prize":100}],
            "net":null,"matches":null,"revealed":false,"scratched":[2],"concealed":true
        }""")
        assertFalse(pending.isCellOpen(0))
        assertFalse(pending.isCellOpen(1))
        assertTrue(pending.isCellOpen(2))
        assertFalse(pending.isCellOpen(3)) // Legacy accidentally nonzero fields remain hidden.
        assertFalse(pending.shareable)
        assertTrue(pending.copy(revealed = true, net = 40000).isCellOpen(3))
        assertTrue(pending.copy(revealed = true, net = 40000).shareable)
    }

    @Test fun batchPurchaseRetryReusesQuantityAndReadsOriginalBatch() = runBlocking {
        val full = status.copy(tiers = listOf(ScratchTier(20000, 30, 1000000, 9000, 8)),
            balance = 200000, daily_cap = 160000)
        val saved = SavedStateHandle()
        val orders = mutableListOf<ScratchPurchase>()
        val reads = mutableListOf<String?>()
        var committed: ScratchStatus? = null
        val api = object : ScratchTestApi() {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?): Response<ScratchStatus> {
                reads += batchId
                return Response.success(committed ?: full)
            }
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> {
                orders += request
                throw java.io.IOException("ambiguous purchase")
            }
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> = error("unexpected")
        }
        fun open() = ScratchController(api, saved, { EditorSession(1) }, { "a" }, this, {})
        val c = open()
        c.refresh()
        yield()
        c.buy(20000, 8)
        c.buy(20000, 1)
        yield()
        assertEquals(1, orders.size)
        assertEquals(8, orders[0].quantity)
        val restored = open()
        restored.retryOrder()
        yield()
        assertEquals(2, orders.size)
        assertEquals(orders[0], orders[1])
        val req = orders.first()
        val ticket = ScratchTicket(req.request_id, 20000, listOf(1), List(30) { ScratchCell() },
            revealed = false, batch_id = req.request_id, batch_index = 0)
        committed = full.copy(balance = 40000, pending = ticket,
            batch = ScratchBatch(req.request_id, req.price, req.quantity, listOf(ticket), req.quantity))
        val recovered = open()
        recovered.refresh()
        yield()
        assertEquals(req.request_id, reads.last())
        assertNull(recovered.state.value.uncertain)
        assertEquals(2, orders.size)
        assertEquals(40000L, checkNotNull(recovered.state.value.status).balance)
    }

    @Test fun individualCellsUpdateOnlyConfirmedProgressAndSettleFromDashboard() = runBlocking {
        val pending = ScratchTicket("ticket", 200, listOf(1), List(3) { ScratchCell() }, revealed = false)
        val base = status.copy(pending = pending, balance = 1000)
        var calls = 0
        var syncs = 0
        val api = object : ScratchTestApi() {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?) = Response.success(base)
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> = error("unexpected")
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> = error("unexpected")
            override suspend fun scratchCells(session: EditorSession, id: String, request: ScratchCells): Response<ScratchCellReply> {
                assertEquals(pending.id, id)
                calls++
                if (calls == 1) {
                    assertEquals(listOf(0), request.indices)
                    val partial = pending.copy(cells = listOf(ScratchCell(1, 400), ScratchCell(), ScratchCell()),
                        scratched = listOf(0))
                    return Response.success(ScratchCellReply(partial))
                }
                assertEquals(listOf(1, 2), request.indices)
                val receipt = pending.copy(cells = listOf(ScratchCell(1, 400), ScratchCell(2, 0), ScratchCell(3, 0)),
                    scratched = listOf(0,1,2), net = 400, matches = 1, revealed = true)
                return Response.success(ScratchCellReply(receipt, base.copy(balance = 1400, pending = null, ticket = receipt)))
            }
        }
        val c = ScratchController(api, SavedStateHandle(), { EditorSession(1) }, { "a" }, this, { syncs++ })
        c.refresh()
        yield()
        c.scratch("unowned", listOf(0))
        c.scratch("ticket", listOf(0, 0, -1, 5))
        yield()
        assertEquals(1, calls)
        val partial = c.state.value.status!!.pending!!
        assertTrue(partial.isCellOpen(0))
        assertFalse(partial.isCellOpen(1))
        assertEquals(1000L, c.state.value.status!!.balance)
        assertEquals(0, syncs)
        c.scratch("ticket", listOf(0, 2, 1))
        yield()
        assertEquals(2, calls)
        assertNull(c.state.value.status!!.pending)
        assertTrue(c.state.value.status!!.ticket!!.revealed)
        assertEquals(1400L, c.state.value.status!!.balance)
        assertEquals(1, syncs)
        c.scratch("ticket", listOf(0, 1, 2))
        yield()
        assertEquals(2, calls)
    }

    @Test fun failedBatchRevealRemainsIdempotentlyRetryable() = runBlocking {
        val receipt = ScratchTicket("a", 500, listOf(1), listOf(ScratchCell()), revealed = false, batch_id = "batch")
        val batch = ScratchBatch("batch", 500, 2, listOf(receipt, receipt.copy(id = "b")), 2)
        val base = status.copy(balance = 1000, batch = batch, pending = receipt)
        val batches = mutableListOf<String>()
        var syncs = 0
        val api = object : ScratchTestApi() {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?) = Response.success(base)
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> = error("unexpected")
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> = error("unexpected")
            override suspend fun scratchRevealBatch(session: EditorSession, id: String): Response<ScratchStatus> {
                batches += id
                if (batches.size == 1) throw java.io.IOException("lost reveal")
                val settled = batch.copy(tickets = batch.tickets.map { it.copy(revealed = true, net = 500, matches = 1) }, remaining = 0)
                return Response.success(base.copy(balance = 2000, pending = null, batch = settled))
            }
        }
        val c = ScratchController(api, SavedStateHandle(), { EditorSession(1) }, { "a" }, this, { syncs++ })
        c.refresh()
        yield()
        c.revealBatch("wrong")
        c.revealBatch("batch")
        c.revealBatch("batch")
        yield()
        assertEquals(listOf("batch"), batches)
        assertEquals(2, c.state.value.status!!.batch!!.remaining)
        assertEquals(1000L, c.state.value.status!!.balance)
        c.revealBatch("batch")
        yield()
        assertEquals(listOf("batch", "batch"), batches)
        assertEquals(2000L, c.state.value.status!!.balance)
        assertEquals(0, c.state.value.status!!.batch!!.remaining)
        assertEquals(1, syncs)
        c.revealBatch("batch")
        yield()
        assertEquals(2, batches.size)
    }

    @Test fun retrofitUsesModernCatalogAndOnlySendsCellIndices() = runBlocking {
        val seen = mutableListOf<Triple<String, String, String>>()
        val mime = "application/json".toMediaType()
        val json = Json { ignoreUnknownKeys = true }
        val cell = """{"id":"t","price":20000,"winning_numbers":[1],"cells":[{"number":0,"prize":null}],"revealed":false}"""
        val dashboard = """{"rules_version":1,"tiers":[],"balance":0,"counts":{},"spent":0,"daily_cap":160000,"per_tier":15,"minimum_balance":350}"""
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val body = Buffer().also { req.body?.writeTo(it) }.readUtf8()
            seen += Triple(req.method, req.url.encodedPath + (req.url.encodedQuery?.let { "?$it" } ?: ""), body)
            assertEquals(EditorSession(8), req.tag(EditorSession::class.java))
            val payload = when {
                req.url.encodedPath.endsWith("/scratch") -> """{"ticket":$cell,"dashboard":null}"""
                req.url.encodedPath.endsWith("/share") -> """{"message":"已发送","id":"m"}"""
                req.url.encodedPath.endsWith("/groups") -> "[]"
                else -> dashboard
            }
            okhttp3.Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200)
                .message("OK").body(payload.toResponseBody(mime)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(mime)).build().create(ScratchApi::class.java)
        val session = EditorSession(8)
        api.scratchStatus(session, "batch")
        api.scratchBuy(session, ScratchPurchase("id", 20000, 1, 5))
        api.scratchReveal(session, "t")
        api.scratchCells(session, "t", ScratchCells(listOf(1, 2)))
        api.scratchRevealBatch(session, "batch")
        api.scratchGroups(session)
        api.scratchShare(session, "t", ScratchShare("room"))
        assertEquals("/api/farm-scratch/me?catalog_version=4&batch_id=batch", seen[0].second)
        assertEquals("/api/farm-scratch/buy?catalog_version=4", seen[1].second)
        assertEquals(ScratchPurchase("id", 20000, 1, 5), json.decodeFromString<ScratchPurchase>(seen[1].third))
        assertEquals("/api/farm-scratch/tickets/t/reveal?catalog_version=4", seen[2].second)
        assertEquals("/api/farm-scratch/tickets/t/scratch", seen[3].second)
        assertEquals(setOf("indices"), json.parseToJsonElement(seen[3].third).let { (it as kotlinx.serialization.json.JsonObject).keys })
        assertEquals(ScratchCells(listOf(1, 2)), json.decodeFromString<ScratchCells>(seen[3].third))
        assertEquals("/api/farm-scratch/batches/batch/reveal", seen[4].second)
        assertEquals("/api/chat/groups", seen[5].second)
        assertEquals("/api/farm-scratch/tickets/t/share", seen[6].second)
        assertEquals(ScratchShare("room"), json.decodeFromString<ScratchShare>(seen[6].third))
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
