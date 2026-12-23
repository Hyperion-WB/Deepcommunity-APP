package top.deepcommunity.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFeedPolicyTest {
    private val normal = HomeFeedCriteria.of("recommend", 5, "latest", "")
    private val following = HomeFeedCriteria.of("following", 5, "hot", "")
    private fun key(criteria: HomeFeedCriteria = normal, generation: Long = 1L) =
        HomeFeedKey(generation, criteria)

    @Test fun criteriaMatchActualEndpoints() {
        assertEquals(HomeFeedCriteria("following", null, "", ""), following)
        assertEquals(HomeFeedCriteria("recommend", 5, "hot", "kotlin"),
            HomeFeedCriteria.of("following", 5, "hot", " kotlin "))
        assertEquals(normal, HomeFeedCriteria.of("recommend", 5, "latest", " "))
    }

    @Test fun cacheNeverCrossesFiltersQueriesOrSessions() {
        val cache = HomeFeedCache<String>()
        cache.put(key(), HomeFeedSnapshot(listOf("post"), false, 100L))
        assertEquals(listOf("post"), cache.get(key(), 101L)?.rows)
        assertNull(cache.get(key(following), 101L))
        assertNull(cache.get(key(normal.copy(query = "kotlin")), 101L))
        assertNull(cache.get(key(generation = 2L), 101L))
        cache.clear()
        assertNull(cache.get(key(), 101L))
    }

    @Test fun cacheHasFreshAndStaleWindowsAndEvictsOldPages() {
        val cache = HomeFeedCache<String>(limit = 2)
        val snapshot = HomeFeedSnapshot(listOf("post"), true, 100L)
        cache.put(key(), snapshot)
        assertTrue(cache.get(key(), 30_099L)!!.fresh(30_099L))
        assertFalse(cache.get(key(), 30_100L)!!.fresh(30_100L))
        assertTrue(cache.get(key(), 30_100L)!!.endReached)
        cache.put(key(following), snapshot)
        cache.get(key(), 31_000L)
        cache.put(key(normal.copy(query = "query")), snapshot)
        assertNull(cache.get(key(following), 31_001L))
        assertNull(cache.get(key(), 120_100L))
    }

    @Test fun lateResultsCannotOvertakeNewSelectionOrSessionInvalidation() {
        val order = HomeFeedRequestOrder()
        val first = order.next()
        val second = order.next()
        assertFalse(order.isCurrent(first))
        assertTrue(order.isCurrent(second))
        order.next()
        assertFalse(order.isCurrent(second))
    }
}
