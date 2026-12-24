package top.deepcommunity.app.ui.main

import org.junit.Assert.*
import org.junit.Test

class PerformanceNoticePolicyTest {
    private fun snapshot(level: PerformanceLevel, revision: String, time: Long) =
        PerformanceSnapshot(level, revision, time)

    @Test fun firstResultIsBaselineEvenIfAlreadyDegraded() {
        for (level in PerformanceLevel.entries) {
            val tracker = PerformanceNoticeTracker()
            assertEquals(PerformanceNoticeDecision.KEEP, tracker.observe(snapshot(level, "initial", 10L)))
        }
    }

    @Test fun onlyActualDowngradesAreShownOnce() {
        val tracker = PerformanceNoticeTracker()
        assertEquals(PerformanceNoticeDecision.KEEP, tracker.observe(snapshot(PerformanceLevel.FULL, "one", 10L)))
        assertEquals(PerformanceNoticeDecision.SHOW, tracker.observe(snapshot(PerformanceLevel.GUARDED, "two", 20L)))
        assertEquals(PerformanceNoticeDecision.KEEP, tracker.observe(snapshot(PerformanceLevel.GUARDED, "two", 20L)))
        assertEquals(PerformanceNoticeDecision.KEEP, tracker.observe(snapshot(PerformanceLevel.GUARDED, "new-revision", 25L)))
        assertEquals(PerformanceNoticeDecision.SHOW, tracker.observe(snapshot(PerformanceLevel.CORE, "three", 30L)))
        assertEquals(PerformanceNoticeDecision.HIDE, tracker.observe(snapshot(PerformanceLevel.GUARDED, "four", 40L)))
        assertEquals(PerformanceNoticeDecision.HIDE, tracker.observe(snapshot(PerformanceLevel.FULL, "five", 50L)))
        assertEquals(PerformanceNoticeDecision.KEEP, tracker.observe(snapshot(PerformanceLevel.GUARDED, "two", 60L)))
    }

    @Test fun invalidOrOldStatusDoesNotFabricateRecovery() {
        val tracker = PerformanceNoticeTracker()
        tracker.observe(snapshot(PerformanceLevel.CORE, "new", 50L))
        assertEquals(PerformanceNoticeDecision.KEEP, tracker.observe(null))
        assertEquals(PerformanceNoticeDecision.KEEP, tracker.observe(snapshot(PerformanceLevel.FULL, "old", 40L)))
        assertEquals(PerformanceLevel.CORE, tracker.current?.level)
        assertNull(verifiedPerformanceSnapshot("full", "old", 60L, false))
        assertNull(verifiedPerformanceSnapshot("unknown", "x", 60L, true))
        assertNull(verifiedPerformanceSnapshot("full", "", 60L, true))
        assertNotNull(verifiedPerformanceSnapshot("full", "fresh", 60L, true))
        assertEquals(60_000L, tracker.nextPollDelayMillis(false))
        assertEquals(20_000L, tracker.nextPollDelayMillis(true))
    }
}
