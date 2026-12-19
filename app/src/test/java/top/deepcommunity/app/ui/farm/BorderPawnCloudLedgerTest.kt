package top.deepcommunity.app.ui.farm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BorderPawnCloudLedgerTest {
    @Test fun validWorldSaveUsesExistingWholeSlotShape() {
        val ledger=parsePawnLedger("""{"schema":1,"entries":{"shop":"{\"actions\":[[\"next_day\"]]}","weekly:2026-12-21":"{}"}}""")
        assertTrue(ledger.hasProgress)
        assertEquals("营运第 2 班 · 2 项游戏进度",ledger.report)
        assertFalse(parsePawnLedger("""{"schema":1,"entries":{"night-seed":"seed_1"}}""").hasProgress)
    }

    @Test fun doesNotAcceptIdentityPrivateFieldsWrongDatesOrDeepPayload() {
        val invalid=listOf(
            """{"schema":"1","entries":{}}""",
            """{"schema":1,"entries":{"weekly:2026-12-20":"{}"}}""",
            """{"schema":1,"entries":{"weekly:0000-01-03":"{}"}}""",
            """{"schema":1,"entries":{"accounts":"{}"}}""",
            """{"schema":1,"entries":{"shop":"{}"},"owner":"other"}""",
            """{"schema":1,"entries":{"shop":"null"}}""",
            """{"schema":1,"entries":{"shop":[]}}""",
            """{"schema":1,"entries":{"night-seed":"<>?"}}""",
            """{"schema":1,"entries":{"shop":"{\"arr\":"""+ "[".repeat(80)+"0"+"]".repeat(80)+"""}"}}""",
            " ".repeat(PawnSaveCap + 1),
        )
        invalid.forEach { raw ->
            assertTrue(raw.take(40),runCatching { parsePawnLedger(raw) }.exceptionOrNull() is PawnSyncError)
        }
    }
}
