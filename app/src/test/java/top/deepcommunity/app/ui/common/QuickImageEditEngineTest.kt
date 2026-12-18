package top.deepcommunity.app.ui.common

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class QuickImageEditEngineTest {
    @Test fun rectangleIncludesAllTouchedPixels() {
        assertArrayEquals(intArrayOf(1, 0, 4, 4), QuickImageRect(.26f, .12f, .99f, .77f).pixels(4, 5))
    }

    @Test fun exactEdgesGiveWholeImage() {
        assertArrayEquals(intArrayOf(0, 0, 2048, 1), QuickImageRect(0f, 0f, 1f, 1f).pixels(2048, 1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonFiniteCoordinatesAreRejected() {
        QuickImageRect(Float.NaN, 0f, 1f, 1f).pixels(10, 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invertedCropIsRejected() {
        QuickImageRect(.9f, .1f, .8f, .7f).pixels(10, 10)
    }
}
