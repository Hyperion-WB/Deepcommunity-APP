package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test
import top.deepcommunity.app.data.model.ChatMessageDto

class ChatMotionPolicyTest {
    private val confirmed = ChatMessageDto("server-id", senderId = "me", content = "hi",
        clientMsgId = "send-id", createdAt = "2026-12-16T00:00:00Z")

    @Test fun confirmedOwnMessageKeepsOriginalPendingKey() {
        assertEquals(pendingTimelineKey("send-id"), chatTimelineKey(confirmed, "me"))
        assertEquals("server:server-id", chatTimelineKey(confirmed, "someone-else"))
        assertEquals("server:server-id", chatTimelineKey(confirmed, null))
        assertEquals("server:server-id", chatTimelineKey(confirmed.copy(clientMsgId = ""), "me"))
    }

    @Test fun onlyRecentLiveArrivalsRemainEligibleForVisualFade() {
        assertEquals((8..15).map(Int::toString).toSet(), (1..15).map(Int::toString).toSet().takeLastChatArrivals())
        assertEquals(emptySet<String>(), emptySet<String>().takeLastChatArrivals())
    }

    @Test fun unreadAnchorTakesPriorityOnlyOverPassiveSync() {
        assertEquals(ChatRealtimeSync.Idle, chatOverlayStatus(ChatRealtimeSync.Syncing, true))
        assertEquals(ChatRealtimeSync.Syncing, chatOverlayStatus(ChatRealtimeSync.Syncing, false))
        listOf(ChatRealtimeSync.Continue, ChatRealtimeSync.Retry, ChatRealtimeSync.Reload).forEach {
            assertEquals(it, chatOverlayStatus(it, true))
        }
    }

    @Test fun returnToLatestIsUsefulEvenWithFewLargeMessages() {
        assertEquals(true, showChatReturnToLatest(lastVisible = 1, total = 3, canScrollForward = true))
        assertEquals(true, showChatReturnToLatest(lastVisible = 0, total = 1, canScrollForward = true))
        assertEquals(false, showChatReturnToLatest(lastVisible = 2, total = 3, canScrollForward = false))
        assertEquals(false, showChatReturnToLatest(lastVisible = -1, total = 0, canScrollForward = false))
    }

    @Test fun everyImeFrameReusesOneProjectionEvenIfDraftChangesOnALongTimeline() {
        val rows = (0 until 2_000).map { confirmed.copy(id = "m$it", clientMsgId = "c$it") }
        val state = ChatUiState(messages = rows, currentUserId = "me",
            queuedMessages = listOf(ChatQueuedMessage("pending", "p", null, true)))
        val projection = state.renderTimeline()
        repeat(120) { frame ->
            org.junit.Assert.assertSame(projection.edge,
                projection.edgeFor(state.copy(inputText = frame.toString())))
        }
    }

    @Test fun newerQueueHistoryAccountOrReceiptAlwaysUsesLatestAuthoritativeEdge() {
        val base = ChatUiState(messages = listOf(confirmed), currentUserId = "me", hasMoreHistory = false)
        val projection = base.renderTimeline()
        val pending = ChatQueuedMessage("p", "test", null, true)
        val next = listOf(base.copy(queuedMessages = listOf(pending)),
            base.copy(messages = listOf(confirmed, confirmed.copy(id = "other", clientMsgId = "duplicate"))),
            base.copy(currentUserId = "other"), base.copy(isLoadingOlder = true),
            base.copy(queuedMessages = listOf(pending), viewingMentionHistory = true),
            base.copy(messages = listOf(confirmed, confirmed.copy(id = "duplicate"))))
        for (generation in next) assertEquals(generation.renderTimeline().edge, projection.edgeFor(generation))
    }
}
