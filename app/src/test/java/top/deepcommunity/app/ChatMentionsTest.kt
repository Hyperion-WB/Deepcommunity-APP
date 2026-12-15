package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.MENTION_ALL_NAME
import top.deepcommunity.app.core.common.MENTION_ALL_TOKEN
import top.deepcommunity.app.core.common.MentionAllStatus
import top.deepcommunity.app.core.common.findMentionQuery
import top.deepcommunity.app.core.common.matchesMentionAllQuery
import top.deepcommunity.app.core.common.mayOfferMentionAll
import top.deepcommunity.app.core.common.replaceMention
import top.deepcommunity.app.core.common.resolveMentionAllQuota
import top.deepcommunity.app.data.model.ChatMention
import top.deepcommunity.app.data.model.MentionAllQuota
import top.deepcommunity.app.data.model.exactMentionContext

class ChatMentionsTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Test fun websiteInboxAndContextShapeAreDecoded() {
        val rows = json.decodeFromString<List<ChatMention>>("""
            [{"id":"target","content":"@海棠 来看看","seq_id":421,"created_at":"2026-12-15T14:33:24Z",
              "sender_username":"sender","sender_nickname":"小猫","sender_avatar":"/uploads/user.webp",
              "room_id":"chat-7","room_name":"测试群"},
             {"id":"neighbor","content":"图片","seq_id":null,"msg_type":"image",
              "created_at":"2026-12-15T14:34:24Z","room_id":"chat-7","room_name":"测试群"}]
        """.trimIndent())
        assertEquals(421L, rows[0].sequence)
        assertEquals("小猫", rows[0].displayName)
        assertEquals("https://deepcommunity.top/uploads/user.webp", rows[0].avatarUrl)
        assertEquals("chat-7", rows[0].roomId)
        assertNull(rows[0].messageType)
        assertEquals("image", rows[1].messageType)
        assertEquals(0L, rows[1].sequence)
    }

    @Test fun exactContextKeepsChronologyAndNeverFallsBackToAnotherMessageOrRoom() {
        val rows = listOf(row("before"), row("target"), row("after"))
        val context = exactMentionContext("chat-7", "target", rows)
        assertEquals(1, context?.anchorIndex)
        assertEquals(rows, context?.rows)
        assertNull(exactMentionContext("chat-7", "recalled", rows))
        assertNull(exactMentionContext("chat-7", "target", rows + row("foreign", "chat-8")))
        assertNull(exactMentionContext("chat-7", "target", rows + row("target")))
        assertNull(exactMentionContext("chat-7", "target", emptyList()))
        assertNull(exactMentionContext("chat-7", "target", rows + List(20) { row("overflow-$it") }))
    }

    @Test fun entitlementNeedsServerConfirmationAndAConsistentRemainingQuota() {
        val quota = json.decodeFromString<MentionAllQuota>("""{"limit":10,"used":7,"remaining":3,"can_use":true}""")
        assertEquals(MentionAllStatus.Available(3, 10),
            resolveMentionAllQuota(true, quota.canUse, quota.used, quota.remaining, quota.limit))
        assertEquals(MentionAllStatus.Hidden, resolveMentionAllQuota(false, true, 7, 3, 10))
        assertEquals(MentionAllStatus.Exhausted(10), resolveMentionAllQuota(true, false, 10, 0, 10))
        assertEquals(MentionAllStatus.Exhausted(10), resolveMentionAllQuota(true, false, 11, 0, 10))
        assertFalse((resolveMentionAllQuota(true, false, 7, 3, 10) as MentionAllStatus.Unavailable).retryable)
        assertTrue((resolveMentionAllQuota(true, true, 10, 5, 10) as MentionAllStatus.Unavailable).retryable)
    }

    @Test fun onlyDocumentedManagerRolesOfferAllAndChosenTokenMatchesTheSite() {
        assertTrue(mayOfferMentionAll("owner", null))
        assertTrue(mayOfferMentionAll("admin", "user"))
        assertTrue(mayOfferMentionAll(null, "super_admin"))
        assertTrue(mayOfferMentionAll("member", "admin"))
        assertFalse(mayOfferMentionAll("moderator", "moderator"))
        assertFalse(mayOfferMentionAll(null, null))
        assertTrue(matchesMentionAllQuery("全体"))
        assertTrue(matchesMentionAllQuery("EVER"))
        assertFalse(matchesMentionAllQuery("海棠"))
        val text = "Hi ＠全体！"
        val query = checkNotNull(findMentionQuery(text, 6, 6))
        val result = checkNotNull(replaceMention(text, query, MENTION_ALL_NAME))
        assertEquals("Hi $MENTION_ALL_TOKEN ！", result.text)
        assertEquals(9, result.cursor)
    }

    private fun row(id: String, room: String = "chat-7") =
        ChatMention(id, "text", createdAt = "2026-12-15T14:33:24Z", roomId = room, roomName = "测试群")
}
