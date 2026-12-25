package top.deepcommunity.app.ui.chat

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.notification.ConfirmedRead
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto

class ConversationExperienceTest {
    private val earlier = "2026-12-25T01:00:00Z"
    private val later = "2026-12-25T01:00:01Z"
    private fun msg(type: String, content: String, recalled: Boolean = false) =
        ChatMessageDto(id = "m", senderId = "u", senderNickname = "小妹", senderUsername = "old-name",
            msgType = type, content = content, createdAt = earlier, isRecalled = recalled)

    @Test fun completeMessageTypeAndNicknameTakePrecedenceOverLegacySummary() {
        val group = GroupRoomDto("g", "群", lastMessage = msg("image", "/uploads/a.webp"),
            lastMessagePreview = "old-name：/uploads/a.webp")
        assertEquals("小妹：[图片]", latestGroupPreview(group))
        assertEquals("小妹：[群投票]", latestGroupPreview(group.copy(lastMessage = msg("poll", """{"text":"投票"}"""))))
        assertEquals("小妹：[表情]", latestGroupPreview(group.copy(lastMessage = msg("sticker", "/uploads/stickers/a.webp"))))
        assertEquals("[消息已撤回]", latestGroupPreview(group.copy(lastMessage = msg("image", "/uploads/a.webp", true))))
        assertEquals("[图片]", latestDirectPreview(ConversationDto("c", lastMessage = msg("image", "/uploads/a.webp"),
            lastMessagePreview = "/uploads/a.webp")))
    }

    @Test fun summaryOnlyNeverDisplaysUploadPathOrStructuredPayload() {
        val group = GroupRoomDto("g", "群")
        assertEquals("小妹：[图片]", latestGroupPreview(group.copy(lastMessagePreview = "小妹：/uploads/a.png")))
        assertEquals("小妹：[互动消息]", latestGroupPreview(group.copy(lastMessagePreview = """小妹：{"text":"secret"}""")))
        assertEquals("小妹：[图片]", latestGroupPreview(group.copy(lastMessagePreview =
            """小妹：{"status":"done","revision":2,"image_url":"/uploads/a.webp"}""")))
        assertEquals("文字 [图片]", latestDirectPreview(ConversationDto("c", lastMessage = msg("text", "文字\n/uploads/a.webp"))))
        assertEquals("Ada: Hello there", latestGroupPreview(group.copy(lastMessagePreview = "Ada: Hello\nthere")))
    }

    @Test fun recentReadOnlyHidesStaleRowsForSameConversationKindAndTimestamp() {
        val read = RecentConversationReads(ttlMs = 30)
        read.record(ConfirmedRead("same", true, earlier), 100)
        val group = GroupRoomDto("same", "群", isMember = true, lastMessageAt = earlier, unreadCount = 5, unreadMentionCount = 2)
        val direct = ConversationDto("same", lastMessageAt = earlier, unreadCount = 3)
        val old = ConversationListUiState(groups = listOf(group), conversations = listOf(direct))
        val guarded = read.applyTo(old, 110)
        assertEquals(0, guarded.groups.single().unreadCount)
        assertEquals(0, guarded.groups.single().unreadMentionCount)
        assertEquals(3, guarded.conversations.single().unreadCount)
        assertEquals(5, read.applyTo(old.copy(groups = listOf(group.copy(lastMessageAt = later))), 115).groups.single().unreadCount)
        assertEquals(5, read.applyTo(old.copy(groups = listOf(group.copy(lastMessageAt = null))), 115).groups.single().unreadCount)
        assertEquals(5, read.applyTo(old, 130).groups.single().unreadCount)
    }

    @Test fun mutedRowsDoNotInflateTabBadgeAndReadClearsOrphanMention() {
        val state = ConversationListUiState(
            conversations = listOf(ConversationDto("muted", unreadCount = 7), ConversationDto("live", unreadCount = 2)),
            groups = listOf(GroupRoomDto("group", "群", isMember = true, unreadCount = 4),
                GroupRoomDto("muted-group", "静音", isMember = true, unreadCount = 8),
                GroupRoomDto("not-joined", "无关", isMember = false, unreadCount = 9),
                GroupRoomDto("ghost", "已读", isMember = true, lastMessageAt = earlier, unreadMentionCount = 1))
        )
        assertEquals(listOf(2, 4), state.unreadTabCounts { it.id.startsWith("muted") })
        assertEquals(0, state.afterRead(ConfirmedRead("ghost", true, earlier)).groups.last().unreadMentionCount)
    }

    @Test fun timestampsUseActualLocalCalendarAndSwipeNeedsDeliberateLeftMotion() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = Instant.parse("2026-12-25T00:05:00Z")
        assertEquals("08:00", conversationTimeLabel("2026-12-25T00:00:00Z", now, zone))
        assertEquals("昨天", conversationTimeLabel("2026-12-23T17:00:00Z", now, zone))
        assertEquals("12-21", conversationTimeLabel("2026-12-21T00:00:00Z", now, zone))
        assertEquals("2025-12-25", conversationTimeLabel("2025-12-25T00:00:00Z", now, zone))
        assertEquals("", conversationTimeLabel("invalid", now, zone))
        assertFalse(conversationActionSwipe(-37f, 38f))
        assertFalse(conversationActionSwipe(100f, 38f))
        assertTrue(conversationActionSwipe(-38f, 38f))
    }
}
