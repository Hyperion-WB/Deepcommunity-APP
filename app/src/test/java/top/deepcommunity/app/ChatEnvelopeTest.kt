package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.ChatContentParser
import top.deepcommunity.app.core.common.FireworksEnvelope
import top.deepcommunity.app.data.model.ChatHistoryHit
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.ui.chat.latestGroupPreview

class ChatEnvelopeTest {
    private val eventId = "f5f50867-6d5a-4bd2-aa8b-8e5114b007d1"
    private val message = ChatMessageDto(
        id = "m", senderId = "u", senderNickname = "小林", content = eventId,
        msgType = "farm_fireworks", createdAt = "2026-12-14"
    )
    private val room = GroupRoomDto(id = "r", name = "社区")

    @Test fun realEventIdIsNeverPresentedAsTextOrAnAction() {
        val parsed = ChatContentParser.parse(message.content, message.msgType)
        assertEquals("烟花红包", parsed.envelope?.title)
        assertNull(parsed.envelope?.greeting)
        assertEquals("[菜园烟花红包]", parsed.pureText)
        assertTrue(parsed.imageUrls.isEmpty())
        assertEquals(parsed.pureText, ChatHistoryHit("m", eventId, "farm_fireworks", createdAt = "").displayPreview())
    }

    @Test fun groupListRejectsServerIdAndRespectsRecall() {
        val withId = room.copy(lastMessagePreview = "小林：$eventId", lastMessage = message)
        assertEquals("小林：[菜园烟花红包]", latestGroupPreview(withId))
        assertEquals("[消息已撤回]", latestGroupPreview(withId.copy(lastMessage = message.copy(isRecalled = true))))
        assertEquals("[消息已撤回]", latestGroupPreview(withId.copy(lastMessagePreview = "[该消息已撤回]")))
        assertEquals("[群互动消息]", latestGroupPreview(room.copy(lastMessagePreview = eventId)))
    }

    @Test fun structuredLegacyMessagesOnlyExposeDisplayFields() {
        val body = """{"event_id":"$eventId","title":"新春红包","greeting":"新年\n快乐！","remaining":123}"""
        val parsed = ChatContentParser.parse(body, message.msgType)
        assertEquals("新春红包", parsed.envelope?.title)
        assertEquals("新年 快乐！", parsed.envelope?.greeting)
        assertEquals("[菜园烟花红包] 新春红包 新年 快乐！", parsed.pureText)
        assertFalse(parsed.pureText.contains(eventId))
        assertEquals("小林：" + parsed.pureText, latestGroupPreview(room.copy(lastMessage = message.copy(content = body))))
    }

    @Test fun malformedOrOpaqueFieldsDoNotTriggerCardsLinksOrImages() {
        for (raw in listOf(
            "", "{", "[]", "abc-code", """{"title":"$eventId","greeting":15}""",
            """{"title":"{\"text\":\"hi\"}","message":"https://example.org/photo.png"}""",
            """{"title":null,"text":"/uploads/file.jpg","points":6}""",
            """{"title":"${"x".repeat(4200)}"}"""
        )) {
            val parsed = ChatContentParser.parse(raw, message.msgType)
            assertEquals(FireworksEnvelope.LABEL, parsed.pureText)
            assertTrue(parsed.imageUrls.isEmpty())
            assertFalse(parsed.isDice || parsed.isPoll || parsed.isPureImage)
        }
    }

    @Test fun oldGroupQuotesUseSafeFallbackWithoutChangingNormalTextOrDice() {
        for (snapshot in listOf(
            "[菜园烟花红包]", "【菜园烟花红包】", "[烟花红包] $eventId", "小林：[菜园红包] $eventId",
            """{"msg_type":"farm_fireworks","content":"$eventId"""
        )) {
            assertEquals(FireworksEnvelope.LABEL, ChatContentParser.formatReplySnippet(snapshot, isGroup = true))
            assertEquals(FireworksEnvelope.LABEL, latestGroupPreview(room.copy(lastMessagePreview = snapshot)))
        }
        assertEquals("[群互动消息]", ChatContentParser.formatReplySnippet(eventId, isGroup = true))
        assertEquals(eventId, ChatContentParser.parse(eventId, "text").pureText)
        assertNull(ChatContentParser.parse("烟花红包", "text").envelope)
        assertEquals("普通消息", ChatContentParser.formatReplySnippet("普通消息", isGroup = true))
        assertEquals(5, ChatContentParser.parse("""{"points":5}""", "dice").dicePoints)
    }
}
