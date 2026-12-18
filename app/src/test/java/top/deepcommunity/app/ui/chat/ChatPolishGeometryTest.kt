package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPolishGeometryTest {
    @Test fun centeredMessageKeepsActionsOnBothSides() {
        val (above, below) = liftedTrayPlacement(180f,290f,680f,52f,8f,12f,true)
        assertEquals(120f,above,0f)
        assertEquals(298f,checkNotNull(below),0f)
    }
    @Test fun singleMenuPrefersBelowUnlessItWouldCoverTheEdge() {
        assertEquals(298f, liftedTrayPlacement(180f,290f,680f,52f,8f,12f,false).first, 0f)
        assertEquals(420f, liftedTrayPlacement(480f,620f,640f,52f,8f,12f,false).first, 0f)
    }

    @Test fun tallAndNearEdgeMessagesStackActionsInOrder() {
        for ((top,bottom) in listOf(12f to 85f, 480f to 620f, 20f to 620f)) {
            val (above, below) = liftedTrayPlacement(top,bottom,640f,52f,8f,12f,true)
            assertTrue(above >= 12f)
            assertTrue(checkNotNull(below) >= above + 52f)
            assertTrue(below + 52f <= 628f)
        }
    }
}
