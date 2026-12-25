package top.deepcommunity.app

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.composerStretch
import top.deepcommunity.app.core.designsystem.component.followsComposerTouch
import top.deepcommunity.app.core.designsystem.component.followsComposerDismissDirection
import top.deepcommunity.app.core.designsystem.component.composerDismissReached

class ComposerStretchTest {
    @Test fun fingerPullIsSymmetricAndSoftensBeforeTheEdge() {
        fun shift(dx: Float): Float {
            composerStretch(dx, 0f, 1f) { x, _, _, _ -> return x }
            error("No frame")
        }
        assertEquals(-shift(-15f), shift(15f), .0001f)
        assertTrue(shift(18f) > 0f)
        assertTrue(shift(36f) > shift(18f))
        assertTrue(shift(36f) - shift(18f) < shift(18f))
        composerStretch(0f, 0f, 1f) { x, y, growX, growY ->
            assertEquals(0f, x, 0f)
            assertTrue(y < 0f && growX > 0f && growY > 0f)
        }
    }

    @Test fun springOvershootAndLongPullsStayInsideComposerGutters() {
        val deltas = listOf(-10000f, -32f, -2f, 0f, 2f, 32f, 10000f)
        for (dx in deltas) for (dy in deltas) for (pressure in listOf(-.4f, 0f, .25f, 1f, 2f)) {
            composerStretch(dx, dy, pressure) { x, y, growX, growY ->
                assertTrue(abs(x) + abs(growX) < 12f)
                assertTrue(abs(y) + abs(growY) < 8f)
                if (pressure == 0f) assertEquals(0f, abs(x) + abs(y) + abs(growX) + abs(growY), 0f)
            }
        }
    }

    @Test fun aChildScrollOrTextSelectionEndsTracking() {
        assertTrue(followsComposerTouch(1f, 0f, 8f, consumed = true, longPress = false))
        assertTrue(followsComposerTouch(48f, 2f, 8f, consumed = false, longPress = false))
        assertFalse(followsComposerTouch(5f, -24f, 8f, consumed = false, longPress = false))
        assertFalse(followsComposerTouch(-12f, 0f, 8f, consumed = true, longPress = false))
        assertFalse(followsComposerTouch(1f, 0f, 8f, consumed = false, longPress = true))
        assertFalse(followsComposerTouch(Float.NaN, 0f, 8f, consumed = false, longPress = false))
    }
    @Test fun dismissRequiresRealDownwardTravelNotATapOrHorizontalEdit() {
        assertTrue(followsComposerDismissDirection(2f, 6f, 8f))
        assertTrue(followsComposerDismissDirection(10f, 40f, 8f))
        assertFalse(followsComposerDismissDirection(18f, 6f, 8f))
        assertFalse(followsComposerDismissDirection(0f, -14f, 8f))
        assertFalse(composerDismissReached(0f, 20f, 42f))
        assertFalse(composerDismissReached(45f, 42f, 42f))
        assertFalse(composerDismissReached(0f, -50f, 42f))
        assertTrue(composerDismissReached(12f, 48f, 42f))
    }
}
