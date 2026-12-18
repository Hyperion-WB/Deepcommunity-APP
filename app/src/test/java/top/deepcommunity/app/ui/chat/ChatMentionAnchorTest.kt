package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.data.model.ChatMessageDto

class ChatMentionAnchorTest {
    @Test fun cursorUsesExclusiveHistoryWithoutWalkingRecentPages() {
        val id = "ebc28550-402b-4321-adc5-54a42d5927f7"
        val cursor = inclusiveMentionCursor(id, "2026-12-12T00:15:00.000010+00:00") as ChatHistoryCursor.Group
        assertEquals("""["2026-12-12T00:15:00.000011Z",null,"$id"]""", cursor.value)
        assertNull(inclusiveMentionCursor("invalid", "2026-12-12T00:15:00Z"))
        assertNull(inclusiveMentionCursor(id, "invalid"))
    }

    @Test fun exactMessageMustBeUnrecalledAndFromTheVerifiedGroup() {
        val row = ChatMessageDto("id", roomId = "room", senderId = "sender", content = "hi", createdAt = "")
        assertTrue(exactMentionInPage(listOf(row), "room", "id"))
        assertFalse(exactMentionInPage(listOf(row), "other", "id"))
        assertFalse(exactMentionInPage(listOf(row), "room", "wrong"))
        assertFalse(exactMentionInPage(listOf(row.copy(isRecalled = true)), "room", "id"))
        assertFalse(exactMentionInPage(listOf(row), "room", "id", setOf(true to "id")))
    }
}
