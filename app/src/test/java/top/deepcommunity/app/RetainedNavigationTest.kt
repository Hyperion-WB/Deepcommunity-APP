package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.common.RetainedPageCache
import top.deepcommunity.app.core.common.retainedPageAfterRemoval
import top.deepcommunity.app.core.common.retainedReadFresh

class RetainedNavigationTest {
    @Test fun freshnessIsMeasuredFromSuccessfulReadAndExpires() {
        assertFalse(retainedReadFresh(10L, null))
        assertTrue(retainedReadFresh(10L, 10L))
        assertTrue(retainedReadFresh(30_009L, 10L))
        assertFalse(retainedReadFresh(30_010L, 10L))
        assertFalse(retainedReadFresh(9L, 10L))
    }

    @Test fun resultCacheDoesNotCrossAccountOrFilter() {
        val cache = RetainedPageCache<Pair<Long, String>, List<String>>()
        cache.put(1L to "a", listOf("p"), 1, 1L)
        assertEquals(listOf("p"), cache.get(1L to "a", 5L))
        assertNull(cache.get(2L to "a", 5L))
        assertNull(cache.get(1L to "b", 5L))
        assertNull(cache.get(1L to "a", 30_001L))
        cache.put(1L to "a", listOf("p"), 1, 50_000L)
        cache.clear()
        assertNull(cache.get(1L to "a", 50_001L))
    }

    @Test fun cacheEvictsLeastRecentlyUsedAndRejectsTruncatedCursorSnapshots() {
        val cache = RetainedPageCache<Int, String>(maxEntries = 2, maxRows = 2)
        cache.put(1, "first", 1, 0L)
        cache.put(2, "second", 2, 0L)
        assertEquals("first", cache.get(1, 1L))
        cache.put(3, "third", 2, 1L)
        assertNull(cache.get(2, 1L))
        assertEquals("first", cache.get(1, 1L))
        cache.put(1, "too many rows", 3, 2L)
        assertNull(cache.get(1, 2L))
    }

    @Test fun offsetPaginationOverlapsAfterConfirmedRemovalInsteadOfSkipping() {
        assertEquals(3, retainedPageAfterRemoval(3, false))
        assertEquals(2, retainedPageAfterRemoval(3, true))
        assertEquals(0, retainedPageAfterRemoval(1, true))
        assertEquals(0, retainedPageAfterRemoval(0, true))
    }
}
