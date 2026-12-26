package top.deepcommunity.app.ui.home

import org.junit.Assert.*
import org.junit.Test

class FeedViewportHistoryTest {
    @Test fun restoreByPostIdEvenIfRowsMoveNeverByOldIndex() {
        val history = FeedViewportHistory<String>()
        history.record("latest", "one", 53)
        history.record("following", "two", 17)
        val reordered = listOf("two", "zero", "one")
        assertEquals(2 to 53, history.resolve("latest", reordered::indexOf))
        assertEquals(0 to 17, history.resolve("following", reordered::indexOf))
        assertEquals(0 to 0, history.resolve("latest") { -1 })
    }
    @Test fun evictUnusedAndClearOnOwnerChange() {
        val history = FeedViewportHistory<String>(2)
        history.record("a", "1", 1); history.record("b", "2", 2)
        history.resolve("a") { 1 }; history.record("c", "3", 3)
        assertEquals(0 to 0, history.resolve("b") { 1 })
        assertEquals(1 to 1, history.resolve("a") { 1 })
        history.clear()
        assertEquals(0 to 0, history.resolve("a") { 1 })
    }
    @Test fun enterAfterDebounceNeverRestartsButCanRetryARealFailure() {
        assertFalse(needsSearchSubmission(true, false, 1, false))
        assertFalse(needsSearchSubmission(true, true, 0, false))
        assertTrue(needsSearchSubmission(true, false, 0, false))
        assertTrue(needsSearchSubmission(true, false, 1, true))
        assertTrue(needsSearchSubmission(false, true, 1, false))
    }
}
