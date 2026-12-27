package top.deepcommunity.app.ui.chat

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.ChatHistoryHit

class HistorySearchRecoveryTest {
    @Test fun failedGroupPaginationDiscardsOldCursorAndCanRetryFirstPage() {
        val query = HistoryQuery(text = "keyword")
        val first = ChatHistoryHit("message-25", "match", createdAt = "2026-12-23T00:00:00Z")
        val pending = HistorySearchState(query = query, rows = listOf(first),
            busy = true, hasMore = true, contextId = first.id, contextRows = listOf(first))
        val failed = pending.groupSearchFailure("retry")

        assertEquals(query, failed.query)
        assertFalse(failed.busy)
        assertEquals("retry", failed.error)
        assertTrue(failed.rows.isEmpty())
        // The UI retry sends failedOnMore directly to search. A discarded
        // cursor must never request the load-more path's early return.
        assertFalse(failed.failedOnMore)
        assertFalse(failed.hasMore)
        assertNull(failed.contextId)
        assertTrue(failed.contextRows.isEmpty())
    }
}
