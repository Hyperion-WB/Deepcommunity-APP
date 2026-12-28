package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupComposerReferenceLayoutTest {
    @Test fun phoneInsetsAndLargeFontsReserveRoomForEveryAction() {
        for (screen in listOf(320f, 390f, 420f)) {
            val strip = screen - 28f
            assertTrue(groupComposerIconOnly(strip, 1.5f, false, true))
            assertTrue(groupComposerIconOnly(strip, 1f, true, true))
            assertTrue(5 * 46 + 5 * 7 <= strip)
        }
        assertTrue(groupComposerIconOnly(362f, 1f, false, true))
        assertFalse(groupComposerIconOnly(392f, 1f, false, true))
    }

    @Test fun artActionForcesCompactLabelsOnConstrainedWidths() {
        assertTrue(groupComposerIconOnly(292f, 1.3f, false, true))
        assertTrue(groupComposerIconOnly(292f, 1.3f, true, true))
        assertTrue(groupComposerIconOnly(332f, 1f, false, true))
        assertTrue(groupComposerIconOnly(400f, 1f, true, true))
        assertTrue(groupComposerIconOnly(502f, 1.4f, true, true))
    }
    @Test fun wideAndNonArtistCommandsRetainExistingLabels() {
        assertFalse(groupComposerIconOnly(332f, 1f, false, false))
        assertFalse(groupComposerIconOnly(400f, 1f, true, false))
        assertFalse(groupComposerIconOnly(380f, 1f, false, true))
        assertFalse(groupComposerIconOnly(500f, 1f, true, true))
    }
}
