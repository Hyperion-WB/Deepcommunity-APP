package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test
import top.deepcommunity.app.data.model.ChatMessageDto

class ChatReceiptTimelineTest {
    private val pending = ChatQueuedMessage("client", "你好", null, true)
    private val sent = ChatMessageDto("server", senderId = "me", content = "你好", clientMsgId = pending.clientId,
        createdAt = "2026-12-26T12:00:00Z")
    private val initial = ChatUiState(currentUserId = "me", hasMoreHistory = false, queuedMessages = listOf(pending))
    private fun ChatRenderTimeline.keys() = messages.map { messageKey(it) } + queued.map { pendingTimelineKey(it.clientId) }

    @Test fun pendingReceiptAndDurableCleanupAlwaysHaveOneStableRow() {
        val old = initial.renderTimeline()
        val arrived = initial.copy(messages = listOf(sent))
        val receipt = arrived.renderTimeline()
        val cleanup = arrived.copy(queuedMessages = emptyList()).renderTimeline()
        for (frame in listOf(old, receipt, cleanup, old)) {
            assertEquals(listOf("local:client"), frame.keys())
            assertEquals(ChatTimelineEdge(1, "local:client"), frame.edge)
        }
    }

    @Test fun sameLocalAliasDoesNotHideOtherPeopleOrDifferentServerMessages() {
        val peer = sent.copy(id = "peer", senderId = "other")
        val other = sent.copy(id = "second")
        val state = initial.copy(messages = listOf(peer, sent, other), hasMoreHistory = true)
        val rows = state.renderTimeline()
        assertEquals(listOf("server:peer", "local:client", "server:second"), rows.keys())
        assertEquals(ChatTimelineEdge(4, "server:second"), state.timelineEdge())
        val unrelated = initial.copy(messages = listOf(peer), queuedMessages = listOf(pending, pending))
        assertEquals(listOf("server:peer", "local:client"), unrelated.renderTimeline().keys())
    }

    @Test fun oldMentionWindowNeverCountsHiddenOutboxForScrollOrRead() {
        val state = initial.copy(viewingMentionHistory = true, messages = listOf(sent.copy(id = "old", clientMsgId = null)))
        assertEquals(listOf("server:old"), state.renderTimeline().keys())
        assertEquals(ChatTimelineEdge(1, "server:old"), state.timelineEdge())
        assertEquals(ChatTimelineEdge(0, null), state.copy(messages = emptyList()).timelineEdge())
    }
}
