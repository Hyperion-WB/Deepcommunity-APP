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
    @Test fun shelfMapProjectsOneVisualTilePerRealOccupiedCell() {
        val crate = PawnPlacedLot("crate",1,0,2,1,false)
        val rotated = PawnPlacedLot("tall",3,0,2,1,true)
        val cells = pawnShelfCellMap(5,3,listOf(crate,rotated))
        assertEquals(setOf(1 to 0,2 to 0,3 to 0,3 to 1),cells.keys)
        assertEquals(crate,cells[2 to 0])
        assertEquals(rotated,cells[3 to 1])
        assertNull(cells[4 to 0])
        assertEquals(emptyMap<Pair<Int,Int>,PawnPlacedLot>(),pawnShelfCellMap(5,3,emptyList()))
    }
}
