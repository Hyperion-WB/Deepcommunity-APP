package top.deepcommunity.app.ui.toolbox

import org.junit.Assert.*
import org.junit.Test

class BookshelfCatalogRequestTest {
    @Test fun restoredPageRetryRetainsExactQueryPageAndViewport() {
        val failed = BookshelfCatalogRequest("book", 3, "keyword", 17 to 44)
        val retry = failed.copy()
        assertNotSame(failed, retry)
        assertEquals("book", retry.bookId)
        assertEquals(3, retry.page)
        assertEquals("keyword", retry.query)
        assertEquals(17 to 44, retry.scrollAnchor(40))
    }

    @Test fun newPageOrSearchStartsAtTopAndShortenedCatalogClampsSavedIndex() {
        val saved = BookshelfCatalogRequest("book", 3, "keyword", 17 to 44)
        assertEquals(4 to 44, saved.scrollAnchor(5))
        assertEquals(0 to 0, saved.scrollAnchor(0))
        assertEquals(0 to 0, BookshelfCatalogRequest("book", 4, "keyword").scrollAnchor(40))
        assertEquals(0 to 0, BookshelfCatalogRequest("book", 1, "new").scrollAnchor(40))
    }
}
