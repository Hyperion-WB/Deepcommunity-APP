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
}
