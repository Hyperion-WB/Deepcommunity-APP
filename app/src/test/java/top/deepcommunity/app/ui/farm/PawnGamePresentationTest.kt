package top.deepcommunity.app.ui.farm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PawnGamePresentationTest {
    @Test fun quickQuoteStepNeverLeavesEngineProvidedRange() {
        assertEquals(12, pawnQuoteStep(2, 1..100, 10))
        assertEquals(1, pawnQuoteStep(2, 1..100, -10))
        assertEquals(100, pawnQuoteStep(98, 1..100, 10))
        assertEquals(11, pawnQuoteStep(null, 1..100, 10))
        assertEquals(Int.MAX_VALUE, pawnQuoteStep(Int.MAX_VALUE, 1..Int.MAX_VALUE, 10))
        assertNull(pawnQuoteStep(5, 8..1, 10))
    }

    @Test fun shelfShowsEveryEngineProjectedOccupiedCellBeforeAndAfterRotation() {
        assertTrue(pawnShelfOccupies(1, 1, 2, 1, false, 1, 1))
        assertTrue(pawnShelfOccupies(1, 1, 2, 1, false, 2, 1))
        assertFalse(pawnShelfOccupies(1, 1, 2, 1, false, 1, 2))
        assertTrue(pawnShelfOccupies(1, 1, 2, 1, true, 1, 2))
        assertFalse(pawnShelfOccupies(1, 1, 2, 1, true, 2, 1))
        assertFalse(pawnShelfOccupies(1, 1, 0, 1, false, 1, 1))
    }
}
