package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import top.deepcommunity.app.core.common.ChatContentParser
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupAnnouncement
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.model.OfficialStickerCatalog
import top.deepcommunity.app.ui.chat.latestGroupPreview

class GroupChatExtrasTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun catalogAndAnnouncementKeepServerContract() {
        val catalog = json.decodeFromString<OfficialStickerCatalog>(
            """{"can_manage":false,"series":[{"id":"spring","name":"Spring","items":[]}]}"""
        )
        assertEquals("spring", catalog.series.single().id)
        val announcement = json.decodeFromString<GroupAnnouncement>(
            """{"id":"12","content":"## Welcome\n**Read this**","created_at":"2026-12-13T10:00:00Z","is_read":true}"""
        )
        assertEquals("## Welcome\n**Read this**", announcement.content)
        assertEquals(true, announcement.isRead)
    }

    @Test fun groupsNeverUseIntroductionAsLatestMessage() {
        val group = GroupRoomDto(id = "room", name = "Test", description = "not a preview")
        assertEquals("\u6682\u65E0\u6D88\u606F", latestGroupPreview(group))
        assertEquals("Ada: Hello there", latestGroupPreview(group.copy(lastMessagePreview = "Ada:  Hello\nthere")))
        val last = ChatMessageDto(
            id = "msg", senderId = "u", senderNickname = "Ada", content = """{"points":2}""",
            msgType = "dice", createdAt = "2026-12-13T10:00:00Z"
        )
        assertEquals("Ada\uFF1A[\u9AB0\u5B50]", latestGroupPreview(group.copy(lastMessage = last)))
        assertEquals("[\u56FE\u7247]", latestGroupPreview(group.copy(lastMessagePreview = "/uploads/last.png")))
    }

    @Test fun diceUsesServerValueWithoutInventingMalformedResults() {
        for (face in 1..6) {
            assertEquals(face, ChatContentParser.parse("""{"points":$face}""", "dice").dicePoints)
        }
        listOf("{}", """{"points":8}""", """{"points":-1}""").forEach {
            assertFalse(ChatContentParser.parse(it, "dice").isDice)
        }
    }
}
