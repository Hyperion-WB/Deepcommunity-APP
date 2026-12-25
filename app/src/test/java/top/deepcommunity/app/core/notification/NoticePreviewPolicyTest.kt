package top.deepcommunity.app.core.notification

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.NotificationDto
import top.deepcommunity.app.data.model.UserNoticePreferences

class NoticePreviewPolicyTest {
    private val event = """{"type":"group_msg","room_id":"room","msg_id":"message",
        "sender_id":"peer","sender_nickname":"D小妹","sender_avatar":"/uploads/avatars/a.webp",
        "msg_type":"text","content":"今晚好呀 https://site.example/uploads/private.png",
        "created_at":"2026-12-25T08:00:00Z"}"""

    @Test fun previewsRequireExplicitLocalFlagAndRedactDebugStrings() {
        val countsOnly = groupSignal(event) as GroupSignal.Arrived
        assertNull(countsOnly.arrival.preview)
        val detail = groupSignal(event, includePreview = true) as GroupSignal.Arrived
        assertEquals("D小妹", detail.arrival.preview?.sender)
        assertEquals("今晚好呀 [图片]", detail.arrival.preview?.text)
        assertFalse(detail.toString().contains("今晚好呀"))
        assertFalse(detail.toString().contains("/uploads/"))
        assertEquals("[图片]", messageNotice("image", "https://site.example/raw.png"))
        assertEquals("[表情]", messageNotice("sticker", "/uploads/stickers/a.gif"))
        assertEquals("[互动消息]", messageNotice("identity_card", """{"id":"hidden"}"""))
        assertEquals("[互动消息]", messageNotice("text", """{"id":"hidden"}"""))
    }

    @Test fun onlyVerifiedEligibleMemberMessagesCanSupplyPreview() {
        val input = groupSignal(event, includePreview = true)!!
        fun reconcile(muted: Set<String> = emptySet(), quiet: Boolean = false,
                      membership: Map<String, Int> = mapOf("room" to 2), user: String = "me"): GroupUnreadAlert {
            val signals = GroupAlertSignals()
            signals.queue(input)
            return signals.reconcile(signals.begin(), membership, muted, user, quiet, null, null,
                mapOf("room" to "D友大家庭"))
        }
        val card = reconcile().preview!!
        assertEquals("D友大家庭", card.title)
        assertEquals("D小妹：今晚好呀 [图片]", card.text)
        assertEquals(NoticeChatAnchor("room", "message", true), card.anchor)
        assertNull(reconcile(muted = setOf("room")).preview)
        assertNull(reconcile(quiet = true).preview)
        assertNull(reconcile(membership = emptyMap()).preview)
        assertNull(reconcile(user = "peer").preview)
        val signals = GroupAlertSignals()
        signals.queue(input)
        val batch = signals.begin()
        signals.queue(GroupSignal.Recalled("room", "message"))
        assertNull(signals.reconcile(batch, mapOf("room" to 2), emptySet(), "me", false, null, null,
            mapOf("room" to "D友大家庭")).preview)
    }

    @Test fun inboxUsesBackendSenderFieldsAndRespectsMutedCategories() {
        val dto = Json.decodeFromString<NotificationDto>("""{"id":"notice","action_type":"chat_message",
            "brief":"发来私信: /uploads/image.jpg","target_id":"conversation","created_at":"2026-12-25T08:00:00Z",
            "sender_nickname":"小明","sender_username":"ming","sender_avatar":"/uploads/a.jpg"}""")
        val preview = inboxNotice(dto)
        assertEquals("小明", preview.title)
        assertEquals("发来私信: [图片]", preview.text)
        assertEquals(NoticeChatAnchor("conversation", group = false), preview.anchor)
        val prefs = UserNoticePreferences(replies = false, mentions = false, announcements = false, farm = false)
        assertFalse(permitsInboxPreview("comment", prefs))
        assertFalse(permitsInboxPreview("mention_all", prefs))
        assertFalse(permitsInboxPreview("group_announcement", prefs))
        assertFalse(permitsInboxPreview("farm_theft_attempt", prefs))
        assertTrue(permitsInboxPreview("chat_message", prefs))
        assertNull(inboxNotice(dto.copy(targetId = "../m")).anchor)
    }

    @Test fun previewTextIsBoundedAndAccountNavigationCanBeBoundWithoutTokens() {
        assertEquals("hello world [链接]", boundedNotice("hello\nworld https://example.com/q"))
        assertEquals("abc", boundedNotice("ab\u202Ec").replace(" ", ""))
        assertEquals("🙂🙂…", boundedNotice("🙂🙂🙂", 2))
        assertFalse(NoticeChatAnchor("../private", "target", true).valid)
        assertEquals(64, noticeOwner("user_a")!!.length)
        assertNotEquals(noticeOwner("user_a"), noticeOwner("user_b"))
        assertNull(noticeOwner("path/secret"))
    }
}
