package top.deepcommunity.app.ui.post

import org.junit.Assert.*
import org.junit.Test

class ArticleReaderHistoryTest {
    @Test fun returningToAnArticleRestoresOnlyItsOwnCoordinates() {
        val history = ArticleReaderHistory()
        val visit = Any()
        history.enter(10, "first", visit)
        history.record(10, "first", visit, ReaderPoint(12, 64))
        history.leave(10, "first", visit)
        history.enter(10, "second", Any())
        assertEquals(ReaderPoint(12, 64), history.read(10, "first"))
        assertEquals(ReaderPoint(0, 0), history.read(10, "second"))
    }
    @Test fun anOutgoingTransitionCannotOverwriteTheNewerVisit() {
        val history = ArticleReaderHistory()
        val old = Any(); val new = Any()
        history.enter(3, "a", old)
        history.enter(3, "a", new)
        history.record(3, "a", new, ReaderPoint(4, 3))
        history.record(3, "a", old, ReaderPoint(2, 1))
        history.leave(3, "a", old)
        history.record(3, "a", new, ReaderPoint(7, 4))
        assertEquals(ReaderPoint(7, 4), history.read(3, "a"))
    }
    @Test fun generationsCannotShareEvenAnIdenticallyNamedPost() {
        val history = ArticleReaderHistory()
        val old = Any(); val new = Any()
        history.enter(8, "a", old)
        history.record(8, "a", old, ReaderPoint(4, 1))
        assertNull(history.read(9, "a"))
        history.enter(9, "a", new)
        history.enter(8, "b", old)
        history.record(8, "a", old, ReaderPoint(9, 6))
        assertNull(history.read(8, "a"))
        assertEquals(ReaderPoint(0, 0), history.read(9, "a"))
    }
    @Test fun boundedAndNegativeCoordinatesIgnored() {
        val history = ArticleReaderHistory(2)
        val visit = Any()
        history.enter(1, "a", visit); history.enter(1, "b", visit)
        history.read(1, "a"); history.enter(1, "c", visit)
        assertNull(history.read(1, "b"))
        history.record(1, "a", visit, ReaderPoint(-1, 0))
        assertEquals(ReaderPoint(0, 0), history.read(1, "a"))
    }
}
