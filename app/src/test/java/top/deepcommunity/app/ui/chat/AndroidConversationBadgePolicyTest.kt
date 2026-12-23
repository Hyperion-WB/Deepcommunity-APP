package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test
import top.deepcommunity.app.data.model.GroupRoomDto

class AndroidConversationBadgePolicyTest {
    @Test fun globalUnreadOmitsMutedAndNonMemberGroups() {
        val state = ConversationListUiState(groups = listOf(
            GroupRoomDto("normal", "Normal", isMember = true, unreadCount = 3),
            GroupRoomDto("muted", "Muted", isMember = true, unreadCount = 7, unreadMentionCount = 2),
            GroupRoomDto("other", "Other", isMember = false, unreadCount = 50)
        ))
        assertEquals(3, state.unreadOutsideMute { it.id == "muted" })
        assertEquals(10, state.groupUnreadCount)
    }

    @Test fun invalidNegativeCountsDoNotSubtractFromGlobalUnread() {
        val state = ConversationListUiState(groups = listOf(
            GroupRoomDto("normal", "Normal", isMember = true, unreadCount = -3)
        ))
        assertEquals(0, state.unreadOutsideMute { false })
    }
}
