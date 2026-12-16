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
}
