package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FarmGlyphFrameTest {
    @Test fun disabledIsRestEvenInTheMiddleOfTouchOrSelection() {
        assertEquals(FarmGlyphFrame(0f, 1f, 0f), FarmGlyphFrame.at(.65f, .5f, false))
    }

    @Test fun pressChangesContourInkAndStaggersDetail() {
        val firstInk = FarmGlyphFrame.at(.30f, 0f, true)
        val laterDetail = FarmGlyphFrame.at(.67f, 0f, true)
        assertTrue(firstInk.shape > 0f)
        assertTrue(firstInk.ink < 1f)
        assertTrue(laterDetail.detail > firstInk.detail)
        assertTrue(laterDetail.ink > firstInk.ink)
    }

    @Test fun selectionUsesSameDrawingWithoutATouchAndDoesNotLoopAtRest() {
        val start = FarmGlyphFrame.at(0f, 0f, true)
        val settled = FarmGlyphFrame.at(0f, 1f, true)
        assertEquals(start, settled)
        assertTrue(FarmGlyphFrame.at(0f, .58f, true).shape > .8f)
        assertTrue(FarmGlyphFrame.at(0f, .58f, true).detail > 0f)
    }

    @Test fun releaseCompletesInkBeforeSettlingShape() {
        val release = FarmGlyphFrame.at(1.06f, 0f, true)
        assertEquals(1f, release.ink, 0f)
        assertTrue(release.shape > 0f)
        assertTrue(FarmGlyphFrame.at(1.6f, 0f, true).shape < .001f)
    }
}
