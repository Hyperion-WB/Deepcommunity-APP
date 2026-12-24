package top.deepcommunity.app.ui.home

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.*

class UnifiedSearchPolicyTest {
    private val id = "850c0000-0000-4000-8000-000000000000"
    private val group = "950c0000-0000-4000-8000-000000000000"
    private val post = UnifiedSearchHit(id, "post", id)
    @Test fun queryLimits() {
        assertTrue(validUnifiedQuery("关键词"))
        assertFalse(validUnifiedQuery("a"))
        assertFalse(validUnifiedQuery("a".repeat(61)))
        assertFalse(validUnifiedQuery("a\nb"))
    }
    @Test fun onlyExpectedDestinations() {
        assertTrue(validUnifiedHit("posts", post))
        assertFalse(validUnifiedHit("group", post))
        assertFalse(validUnifiedHit("posts", post.copy(targetId = group)))
        assertFalse(validUnifiedHit("private", UnifiedSearchHit(id, "private", "../admin")))
    }
    @Test fun pageDeduplicationAndBoundedLimit() {
        val state = UnifiedSearchState(kind = "posts")
        val first = mergeUnifiedResult(state, 1, UnifiedSearchResponse(mapOf("posts" to UnifiedSearchGroup(listOf(post), true)), 1))
        val last = mergeUnifiedResult(first, 10, UnifiedSearchResponse(mapOf("posts" to UnifiedSearchGroup(listOf(post), true)), 10))
        assertEquals(1, last.groups["posts"]?.items?.size)
        assertEquals(false, last.groups["posts"]?.hasMore)
        assertNotNull(mergeUnifiedResult(state, 1, UnifiedSearchResponse(page=2)).error)
    }
    @Test fun exactContextMustContainAnchor() {
        val hit = UnifiedSearchHit(id, "group", group)
        val anchor = UnifiedMessageContextRow(id, "hello")
        assertEquals(listOf(anchor), exactUnifiedContext(hit, listOf(anchor)))
        assertNull(exactUnifiedContext(hit, listOf(anchor.copy(id=group))))
        assertNull(exactUnifiedContext(hit, listOf(anchor.copy(msgType="image"))))
    }
}
