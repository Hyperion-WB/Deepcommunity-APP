package top.deepcommunity.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.farm.farmSweepHits
import top.deepcommunity.app.ui.farm.farmSweepSelection

class FarmPlotSweepTest {
    @Test fun fastSweepSelectsCrossedPlotsAndDoesNotToggleOnReturn() {
        val offered = mapOf(1 to Rect(0f, 0f, 10f, 10f), 2 to Rect(15f, 0f, 25f, 10f),
            3 to Rect(30f, 0f, 40f, 10f), 4 to Rect(15f, 15f, 25f, 25f))
        val old = setOf(8)
        val once = farmSweepSelection(old, offered, Offset(4f, 5f), Offset(42f, 5f))
        assertEquals(setOf(1, 2, 3, 8), once)
        assertEquals(once, farmSweepSelection(once, offered, Offset(42f, 5f), Offset(4f, 5f)))
        assertEquals(setOf(8), old)
    }

    @Test fun testsSegmentsNotTheirBoundingBoxes() {
        val tile = Rect(0f, 0f, 10f, 10f)
        assertFalse(farmSweepHits(Offset(-5f, 5f), Offset(5f, 15f), Rect(1f, 0f, 11f, 10f)))
        assertTrue(farmSweepHits(Offset(5f, -5f), Offset(5f, 15f), tile))
        assertTrue(farmSweepHits(Offset(5f, 5f), Offset(5f, 5f), tile))
        assertFalse(farmSweepHits(Offset(15f, 15f), Offset(15f, 15f), tile))
    }
}
