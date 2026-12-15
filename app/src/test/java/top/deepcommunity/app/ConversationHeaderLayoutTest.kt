package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Test
import top.deepcommunity.app.ui.chat.ConversationHeaderActions
import top.deepcommunity.app.ui.chat.conversationHeaderActions

class ConversationHeaderLayoutTest {
    @Test fun readableDiscoveryLabelStaysVisibleWhenRoomAllows() {
        val mode = conversationHeaderActions(available = 320f, title = 56f, discovery = 98f, hasBack = true)
        assertEquals(ConversationHeaderActions.Labels, mode)
        assertEquals(150f, mode.width(98f), 0f)
    }

    @Test fun largerFontSwitchesToTwoFullSizeIconTargetsRatherThanWrapping() {
        val mode = conversationHeaderActions(available = 280f, title = 90f, discovery = 134f, hasBack = true)
        assertEquals(ConversationHeaderActions.Icons, mode)
        assertEquals(100f, mode.width(134f), 0f)
    }

    @Test fun narrowSplitWindowKeepsASingleFullSizeTargetForBothActions() {
        val mode = conversationHeaderActions(available = 216f, title = 100f, discovery = 150f, hasBack = true)
        assertEquals(ConversationHeaderActions.Overflow, mode)
        assertEquals(48f, mode.width(150f), 0f)
        assertEquals(ConversationHeaderActions.Icons,
            conversationHeaderActions(available = 216f, title = 100f, discovery = 150f, hasBack = false))
    }

    @Test fun widthsAtBreakpointsAreReservedForBothPages() {
        val title = 64f
        val label = 104f
        val withBack = 58f + title + 8f
        assertEquals(ConversationHeaderActions.Overflow,
            conversationHeaderActions(withBack + 99f, title, label, hasBack = true))
        assertEquals(ConversationHeaderActions.Icons,
            conversationHeaderActions(withBack + 100f, title, label, hasBack = true))
        assertEquals(ConversationHeaderActions.Labels,
            conversationHeaderActions(withBack + 156f, title, label, hasBack = true))
    }
}
