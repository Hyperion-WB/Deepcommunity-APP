package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.NotificationDetailsDto
import top.deepcommunity.app.data.model.NotificationDto
import top.deepcommunity.app.data.model.ReadNotificationGroup
import top.deepcommunity.app.ui.notification.NotificationStack

class NotificationStackTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun serverGroupsControlUnreadAndIdentity() {
        val group = json.decodeFromString<NotificationDto>(
            """{"id":"head","action_type":"comment","target_id":"post","brief":"new","created_at":"now","group_total":9,"group_unread_count":2,"is_read":false}"""
        )
        assertTrue(group.isStack)
        assertEquals(2, group.groupUnreadCount)
        assertEquals(0, group.readCopy().groupUnreadCount)
        assertTrue(group.readCopy().isRead)
        assertEquals("""{"anchor_id":"head"}""",
            json.encodeToString(ReadNotificationGroup.serializer(), ReadNotificationGroup(group.id)))
    }

    @Test fun detailsKeepIndividualReadStateAndIgnoreRepeatedCursor() {
        val page = json.decodeFromString<NotificationDetailsDto>(
            """{"items":[{"id":"head","action_type":"comment","brief":"one","created_at":"now","is_read":true},
                {"id":"other","action_type":"comment","brief":"two","created_at":"then","is_read":false}],"has_more":true}"""
        )
        val stack = NotificationStack("head", loading = true).append(page)
        assertFalse(stack.loading)
        assertTrue(stack.hasMore)
        assertFalse(stack.items[0].isStack)
        assertTrue(stack.items[0].isRead)
        assertFalse(stack.items[1].isRead)
        assertEquals("other", stack.items.last().id)
        assertFalse(stack.append(page).hasMore)
        assertEquals(stack.items, stack.append(page).items)
    }
}
