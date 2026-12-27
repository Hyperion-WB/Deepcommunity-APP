package top.deepcommunity.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.toolbox.NovelReaderChromeTravel
import top.deepcommunity.app.ui.toolbox.novelChromeCenter

class NovelReaderChromeTest {
    @Test fun onlyIntentionalConsumedVerticalTravelHidesToolsInEitherDirection() {
        val travel = NovelReaderChromeTravel()
        assertFalse(travel.shouldHide(0f, -10f, true, false))
        assertFalse(travel.shouldHide(20f, 2f, true, false))
        assertFalse(travel.shouldHide(0f, 900f, false, false))
        assertFalse(travel.shouldHide(0f, 900f, true, true))
        assertFalse(travel.shouldHide(0f, 9f, true, false))
        assertTrue(travel.shouldHide(0f, 9f, true, false))
        travel.reset()
        assertFalse(travel.shouldHide(0f, -17f, true, false))
        assertTrue(travel.shouldHide(0f, -1f, true, false))
        travel.reset()
        assertFalse(travel.shouldHide(0f, 0f, true, false))
    }

    @Test fun tapRegionIsCentralInPortraitAndLandscape() {
        for ((width, height) in listOf(320 to 640, 844 to 390, 1280 to 800)) {
            assertTrue(novelChromeCenter(width * .5f, height * .5f, width, height))
            assertFalse(novelChromeCenter(width * .5f, 4f, width, height))
            assertFalse(novelChromeCenter(2f, height * .5f, width, height))
            assertFalse(novelChromeCenter(width * .5f, height - 4f, width, height))
        }
        assertFalse(novelChromeCenter(0f, 0f, 0, 0))
    }
}
