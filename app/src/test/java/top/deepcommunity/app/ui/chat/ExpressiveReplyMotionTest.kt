package top.deepcommunity.app.ui.chat

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class ExpressiveReplyMotionTest {
    @Test fun existingRowsAndBusyCatchupDontReveal() {
        var now = 10L
        val arrivals = ReplyArrivalMemory(setOf("old")) { now }
        arrivals.observe(setOf("old","new"), true)
        assertFalse(arrivals.shouldPlay("old"))
        assertTrue(arrivals.shouldPlay("new"))
        arrivals.claim("new")
        assertTrue(arrivals.alreadyPlayed("new"))
        now += 1000
        assertFalse(arrivals.shouldPlay("new"))
        arrivals.observe((1..10).map(Int::toString).toSet(), true)
        assertFalse(arrivals.shouldPlay("1"))
        arrivals.observe(setOf("off"), false)
        arrivals.observe(setOf("off"), true)
        assertFalse(arrivals.shouldPlay("off"))
    }

    @Test fun quoteMovesBetweenRealBoundsWithoutOvershoot() {
        val source = Rect(5f, 30f, 170f, 93f)
        val destination = Rect(12f, 210f, 190f, 253f)
        assertEquals(source, replyTransferRect(source,destination,-1f))
        assertEquals(destination, replyTransferRect(source,destination,2f))
        assertEquals(Rect(8.5f,120f,180f,173f),replyTransferRect(source,destination,.5f))
    }
}
