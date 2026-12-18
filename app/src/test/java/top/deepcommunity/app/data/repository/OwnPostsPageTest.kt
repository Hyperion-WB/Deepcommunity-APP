package top.deepcommunity.app.data.repository

import org.junit.Assert.*
import org.junit.Test

class OwnPostsPageTest {
    @Test fun serverPageIsNotSlicedAgain() {
        val secondPage = (8..14).toList()
        val result = resolveOwnPostsPage(secondPage, 2, 7, "17", "2", "7")
        assertEquals(secondPage, result.items)
        assertEquals(3, result.pageCount)
        assertTrue(result.hasNext)
    }

    @Test fun exactLastServerPageHasNoNext() {
        val result = resolveOwnPostsPage((8..14).toList(), 2, 7, "14", "2", "7")
        assertFalse(result.hasNext)
        assertEquals(2, result.pageCount)
    }

    @Test fun legacyWholeListShowsOnlyPageAndFindsAllPosts() {
        val all = (1..17).toList()
        val pages = (1..3).map { resolveOwnPostsPage(all, it, 7, null, null, null) }
        assertEquals(all, pages.flatMap { it.items })
        assertEquals(listOf(true, true, false), pages.map { it.hasNext })
        assertTrue(pages.all { it.items.size <= 7 })
    }

    @Test fun missingHeadersOnPagedServerAllowFullPageToAdvance() {
        val full = resolveOwnPostsPage((8..14).toList(), 2, 7, null, null, null)
        assertNull(full.pageCount)
        assertTrue(full.hasNext)
        assertFalse(resolveOwnPostsPage(listOf(15), 3, 7, null, null, null).hasNext)
    }

    @Test fun untrustedTotalsDoNotHideReachablePosts() {
        val result = resolveOwnPostsPage((1..7).toList(), 1, 7, "2", "1", "20")
        assertNull(result.pageCount)
        assertTrue(result.hasNext)
    }
}
