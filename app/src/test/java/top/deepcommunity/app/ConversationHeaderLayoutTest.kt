package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Test
import top.deepcommunity.app.ui.chat.ConversationHeaderActions
import top.deepcommunity.app.ui.chat.conversationHeaderActions

class ConversationHeaderLayoutTest {
    @Test fun readableDiscoveryLabelStaysVisibleWhenRoomAllows() {
        val mode = conversationHeaderActions(available = 324f, title = 56f, discovery = 98f, hasBack = true)
        assertEquals(ConversationHeaderActions.Labels, mode)
        assertEquals(202f, mode.width(98f), 0f)
        assertEquals(ConversationHeaderActions.Icons,
            conversationHeaderActions(323f, 56f, 98f, hasBack = true))
    }

    @Test fun largerFontSwitchesToThreeFullSizeIconTargetsRatherThanWrapping() {
        val mode = conversationHeaderActions(available = 315f, title = 90f, discovery = 134f, hasBack = true)
        assertEquals(ConversationHeaderActions.Icons, mode)
        assertEquals(152f, mode.width(134f), 0f)
    }

    @Test fun narrowSplitWindowKeepsASingleFullSizeTargetForAllActions() {
        val mode = conversationHeaderActions(available = 216f, title = 100f, discovery = 150f, hasBack = true)
        assertEquals(ConversationHeaderActions.Overflow, mode)
        assertEquals(48f, mode.width(150f), 0f)
        assertEquals(ConversationHeaderActions.Icons,
            conversationHeaderActions(available = 264f, title = 100f, discovery = 150f, hasBack = false))
    }

    @Test fun widthsAtBreakpointsAreReservedForBothPages() {
        val title = 64f
        val label = 104f
        val withBack = 58f + title + 8f
        assertEquals(ConversationHeaderActions.Overflow,
            conversationHeaderActions(withBack + 151f, title, label, hasBack = true))
        assertEquals(ConversationHeaderActions.Icons,
            conversationHeaderActions(withBack + 152f, title, label, hasBack = true))
        assertEquals(ConversationHeaderActions.Labels,
            conversationHeaderActions(withBack + 208f, title, label, hasBack = true))
    }
}
