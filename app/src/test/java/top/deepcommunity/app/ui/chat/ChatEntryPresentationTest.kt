package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.messageIndex
import top.deepcommunity.app.core.notification.initialMessageIndex

class ChatEntryPresentationTest {
    @Test fun groupHintAndMentionOnlyDeterminePresentation() {
        assertTrue(chatEntryHint("group", "群", false).group)
        assertTrue(chatEntryHint("private", null, true).group)
        assertFalse(chatEntryHint("true", null, false).group)
        assertFalse(chatEntryHint(null, null, false).group)
        assertEquals("会话详情", chatEntryHint(null, "  ", false).title)
        assertEquals("群聊", chatEntryHint("group", null, false).title)
        assertEquals("真实标题", chatEntryHint("group", "  真\n实\u202e标题  ", false).title)
        assertEquals(100, chatEntryHint("group", "长".repeat(2000), false).title.length)
    }

    @Test fun firstPositionUsesTheExistingUnreadPolicyAndHistoryOffset() {
        assertNull(chatEntryTargetRow(0, 5, true))
        for (count in listOf(1, 3, 50)) {
            for (unread in listOf(0, 2, 20, 100)) {
                val expected = initialMessageIndex(count, unread)
                for (history in listOf(false, true)) {
                    assertEquals(expected?.let { messageIndex(it.coerceIn(0, count - 1), history) },
                        chatEntryTargetRow(count, unread, history))
                }
            }
        }
        assertEquals(messageIndex(23, true), chatEntryTargetRow(50, 1, true, 23))
        assertEquals(chatEntryTargetRow(50, 1, false), chatEntryTargetRow(50, 1, false, 51))
    }
}
