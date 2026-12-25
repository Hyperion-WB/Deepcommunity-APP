package top.deepcommunity.app.core.notification

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.ChatMessageDto

class QuickReplyPolicyTest {
    private val owner = "a".repeat(64)
    private val conv = "2b42015a-791c-4bf9-bb70-ab7961027d46"
    private val message = "1a80e49f-89bc-4ba7-a860-15cd137d8b57"
    private val receipt = "a5ad5d16-1810-4d71-8f90-7f59a462217a"

    @Test fun exactConversationOnlyAndSingleUse() {
        val ledger = QuickReplyLedger()
        val direct = NoticeChatAnchor(conv, group = false)
        val first = ledger.issue(10, direct, owner, 2, now = 100)!!
        assertTrue(ledger.mayReplace(10, first.nonce))
        assertEquals(first, ledger.consume(first.nonce))
        assertNull(ledger.consume(first.nonce))
        // New messages invalidate the old action, even when Android retains
        // the old RemoteInput editor for a short time.
        val second = ledger.issue(10, direct, owner, 2, now = 101)!!
        assertNotEquals(first.nonce, second.nonce)
        assertFalse(ledger.mayReplace(10, first.nonce))
        ledger.revoke(10)
        assertNull(ledger.consume(second.nonce))
        assertFalse(ledger.mayReplace(10, second.nonce))
        assertNull(ledger.issue(10, direct.copy(conversation = "not-a-uuid"), owner, 2, 100))
        assertNull(ledger.issue(10, direct.copy(group = true), owner, 2, 100))
        assertNull(ledger.issue(10, direct.copy(message = message), owner, 2, 100))
    }

    @Test fun expiredOrAccountChangedTicketCannotSend() {
        val ledger = QuickReplyLedger()
        val ticket = ledger.issue(10, NoticeChatAnchor(conv, message, true), owner, 2, now = 100)!!
        fun allowed(o: String? = owner, generation: Long = 2, now: Long = 101,
                    enabled: Boolean = true, unlocked: Boolean = true) =
            quickReplyCurrent(ticket, o, generation, now, enabled, unlocked)
        assertTrue(allowed())
        assertFalse(allowed(o = "b".repeat(64)))
        assertFalse(allowed(o = null))
        assertFalse(allowed(generation = 3))
        assertFalse(allowed(now = ticket.expiresAt))
        assertFalse(allowed(enabled = false))
        assertFalse(allowed(unlocked = false))
        // A cold process cannot send an old action, but its feedback may
        // replace the original OS card if that exact nonce is still active.
        val restarted = QuickReplyLedger()
        assertNull(restarted.consume(ticket.nonce))
        assertTrue(restarted.mayReplace(10, ticket.nonce))
    }

    @Test fun legitimateInputIsPreservedAndInvalidInputNeverTruncated() {
        assertEquals("hi\n世界🙂", quickReplyText(" hi\r\n世界🙂 "))
        assertNull(quickReplyText("  "))
        assertNull(quickReplyText("abc\u0000xyz"))
        assertNull(quickReplyText("x".repeat(5001)))
        assertEquals(10_000, quickReplyText("🙂".repeat(5000))?.length)
        assertNull(quickReplyText("🙂".repeat(5001)))
    }

    @Test fun onlyExactServerReceiptOrHistoryCanConfirm() {
        val ledger = QuickReplyLedger()
        val direct = ledger.issue(10, NoticeChatAnchor(conv, group = false), owner, 2, 100)!!
        val row = ChatMessageDto(receipt, conversationId = conv, senderId = "self",
            clientMsgId = direct.nonce, content = "reply", createdAt = "2026-12-25T11:00:00Z")
        assertTrue(quickReplyReceiptMatches(row, direct, "self"))
        assertFalse(quickReplyReceiptMatches(row.copy(clientMsgId = null), direct, "self"))
        assertFalse(quickReplyReceiptMatches(row.copy(senderId = "other"), direct, "self"))
        assertFalse(quickReplyReceiptMatches(row.copy(conversationId = message), direct, "self"))
        assertFalse(quickReplyReceiptMatches(row.copy(roomId = conv), direct, "self"))
        val group = ledger.issue(11, NoticeChatAnchor(conv, message, true), owner, 2, 100)!!
        assertTrue(quickReplyReceiptMatches(row.copy(conversationId = null, roomId = conv,
            clientMsgId = group.nonce), group, "self"))
        assertFalse(quickReplyReceiptMatches(row.copy(clientMsgId = group.nonce), group, "self"))
    }
}
