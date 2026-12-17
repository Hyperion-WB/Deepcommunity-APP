package top.deepcommunity.app.ui.expedition

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpeditionShakeTest {
    @Test fun reversalTriggersOnceWithoutRequiringAnExactDirection() {
        val detector = ExpeditionShakeDetector(includesGravity = false)
        assertFalse(detector.sample(0L, 15f, 3f, 0f))
        assertFalse(detector.sample(65L, 14f, 4f, 0f))
        assertTrue(detector.sample(130L, -14f, -1f, 2f))
        assertFalse(detector.sample(205L, 18f, 0f, 0f))
        assertFalse(detector.sample(275L, -19f, 0f, 0f))
        assertFalse(detector.sample(2_680L, 0f, 16f, 0f))
        assertTrue(detector.sample(2_770L, 0f, -16f, 1f))
    }

    @Test fun measuredMotionMustBeSharpInTimeAndDirection() {
        val detector = ExpeditionShakeDetector(includesGravity = false)
        assertFalse(detector.sample(0L, 14f, 0f, 0f))
        assertFalse(detector.sample(20L, -18f, 0f, 0f))
        assertFalse(detector.sample(70L, 0f, 18f, 0f))
        // Single shock after expiry is a new initial peak, not a second beat.
        assertFalse(detector.sample(600L, -16f, 0f, 0f))
        assertFalse(detector.sample(700L, 6f, 0f, 0f))
        assertFalse(detector.sample(710L, Float.NaN, 16f, 0f))
        assertFalse(detector.sample(550L, 16f, 0f, 0f))
    }

    @Test fun stationaryGravityAndGentleReorientationDoNotTrigger() {
        val detector = ExpeditionShakeDetector(includesGravity = true)
        for (i in 0..20) assertFalse(detector.sample(i*50L, 0f, 0f, 9.81f))
        for (i in 21..40) {
            val quarter = (i-20) * Math.PI / 40
            assertFalse(detector.sample(i*50L, (9.81*kotlin.math.sin(quarter)).toFloat(), 0f,
                (9.81*kotlin.math.cos(quarter)).toFloat()))
        }
        // A very large pair in the accelerometer data still works with gravity filtering.
        assertFalse(detector.sample(2_050L, 9.81f, 20f, 0f))
        assertTrue(detector.sample(2_140L, 9.81f, -20f, 0f))
    }
}
