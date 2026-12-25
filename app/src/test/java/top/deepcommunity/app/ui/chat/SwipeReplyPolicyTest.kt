package top.deepcommunity.app.ui.chat

import org.junit.Assert.*
import org.junit.Test

class SwipeReplyPolicyTest {
    @Test fun tinyDragNeverCommitsAndProgressTracksFinger() {
        val drag = SwipeReplyDrag().advance(24f, 64f)
        assertFalse(drag.canReply(64f))
        assertEquals(.375f, drag.progress(64f), 0f)
        assertEquals(24f, drag.shift(64f), 0f)
    }

    @Test fun waitsForReleaseAboveThresholdAndResistsExtraTravel() {
        val drag = SwipeReplyDrag().advance(70f, 64f)
        assertTrue(drag.canReply(64f))
        assertTrue(drag.signaled)
        assertEquals(1f, drag.progress(64f), 0f)
        assertTrue(drag.shift(64f) in 64f..69f)
    }

    @Test fun reverseBelowThresholdCancelsEvenAfterHaptic() {
        val drag = SwipeReplyDrag().advance(70f, 64f).advance(-40f, 64f)
        assertTrue(drag.signaled)
        assertFalse(drag.canReply(64f))
        assertEquals(0f, drag.advance(-80f, 64f).shift(64f), 0f)
    }
    @Test fun regrabKeepsPositionButRequiresNewGestureToReply() {
        val returning = SwipeReplyDrag.regrab(31f, .5f)
        assertEquals(31f, returning.visualShift(64f), .001f)
        assertEquals(.5f, returning.visualProgress(64f), .001f)
        assertFalse(returning.canReply(64f))
        assertFalse(returning.advance(40f, 64f).canReply(64f))
        assertTrue(returning.advance(64f, 64f).canReply(64f))
        assertEquals(64f, returning.advance(64f, 64f).visualShift(64f), .001f)
    }
}
