package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ConversationFilterTest {
    private data class Row(val id: String, val unread: Int)

    @Test fun unreadKeepsOnlyPositiveCountsAndDoesNotReorder() {
        val rows = listOf(Row("read", 0), Row("first", 1), Row("invalid", -1), Row("last", 30))
        assertEquals(listOf("first", "last"), filterUnreadConversations(rows, true, Row::unread).map(Row::id))
        assertSame(rows, filterUnreadConversations(rows, false, Row::unread))
    }

    @Test fun refreshedReadReceiptRemovesTheConversationWithoutMutatingOtherRows() {
        val rows = listOf(Row("a", 2), Row("b", 3))
        assertEquals(listOf(Row("b", 3)), filterUnreadConversations(listOf(rows.first().copy(unread = 0), rows.last()), true, Row::unread))
        assertEquals(listOf("a", "b"), filterUnreadConversations(rows, true, Row::unread).map(Row::id))
    }
}
