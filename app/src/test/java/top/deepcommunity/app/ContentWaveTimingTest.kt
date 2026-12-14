package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.ContentWaveTiming

class ContentWaveTimingTest {
    @Test fun visibleRowsFollowTheSameClockAtA35MillisecondInterval() {
        assertEquals(0f, ContentWaveTiming.visibility(34f, 1))
        assertTrue(ContentWaveTiming.visibility(36f, 0) > ContentWaveTiming.visibility(36f, 1))
        assertEquals(ContentWaveTiming.visibility(85f, 0), ContentWaveTiming.visibility(120f, 1))
    }

    @Test fun waveStopsAfterSixRowsAndSettlesWithinTheExistingTransition() {
        assertEquals(1f, ContentWaveTiming.visibility(0f, -1))
        assertEquals(1f, ContentWaveTiming.visibility(0f, 6))
        assertEquals(1f, ContentWaveTiming.visibility(ContentWaveTiming.duration.toFloat(), 5))
        assertTrue(ContentWaveTiming.duration < 420)
    }
}
