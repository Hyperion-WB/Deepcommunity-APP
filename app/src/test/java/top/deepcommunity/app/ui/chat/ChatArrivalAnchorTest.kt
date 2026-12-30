package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatArrivalAnchorTest {
    @Test fun tracksOldTailEvenIfNewLayoutAlreadyAllowsForwardScroll() {
        assertTrue(shouldFollowChatArrival(false, false, "old", 800, 800, false))
        assertFalse(shouldFollowChatArrival(false, false, "old", 804, 800, false))
        assertFalse(shouldFollowChatArrival(false, false, "old", null, 800, false))
    }

    @Test fun dragHasPriorityOverEveryTailState() {
        assertFalse(shouldFollowChatArrival(true, true, "old", 800, 800, false))
        assertFalse(shouldFollowChatArrival(true, false, "old", 800, 800, false))
    }

    @Test fun emptyChatFollowsFirstArrivalButExistingUnrelatedRowsDoNot() {
        assertTrue(shouldFollowChatArrival(false, false, null, null, 800, true))
        assertFalse(shouldFollowChatArrival(false, false, null, null, 800, false))
    }
    @Test fun panelOwnsScrollAndTemporaryEndCannotClearUnread() {
        val edge = ChatTimelineEdge(12, "server:latest")
        assertFalse(isMeasuredChatTail(edge, 11, "server:old", false))
        assertFalse(isMeasuredChatTail(edge, 12, "server:old", false))
        assertFalse(isMeasuredChatTail(edge, 12, null, false))
        assertFalse(isMeasuredChatTail(edge, 12, "server:latest", true))
        assertTrue(isMeasuredChatTail(edge, 12, "server:latest", false))
        assertTrue(isMeasuredChatTail(ChatTimelineEdge(0, null), 0, null, false))
        assertFalse(shouldFollowChatArrival(false, true, "old", 800, 800, false, overlayBlocked = true))
        assertFalse(shouldFollowChatArrival(false, false, "old", 800, 800, false, overlayBlocked = true))
    }
}
