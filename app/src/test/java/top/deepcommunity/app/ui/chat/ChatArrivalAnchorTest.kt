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
}
