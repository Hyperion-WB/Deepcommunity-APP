package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.notification.*
import top.deepcommunity.app.data.model.ChatReadResponse
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.ui.chat.ConversationListUiState

class UnreadPolicyTest {
    @Test fun badgeHidesEmptyAndCapsLongNumbers() {
        assertNull(unreadLabel(-1))
        assertNull(unreadLabel(0))
        assertEquals("1", unreadLabel(1))
        assertEquals("99", unreadLabel(99))
        assertEquals("99+", unreadLabel(100))
    }

    @Test fun firstUnreadWinsAndMissingTargetFallsBackToTail() {
        assertNull(initialMessageIndex(0, 0))
        assertEquals(0, initialMessageIndex(50, 50))
        assertEquals(43, initialMessageIndex(50, 7))
        assertEquals(49, initialMessageIndex(50, 0))
        assertEquals(49, initialMessageIndex(50, 83))
    }

    @Test fun requireAnExplicitReadReceipt() {
        assertTrue(Json.decodeFromString<ChatReadResponse>("""{"success":true}""").success)
        assertFalse(Json.decodeFromString<ChatReadResponse>("{}").success)
        assertFalse(Json.decodeFromString<ChatReadResponse>("""{"success":false}""").success)
    }

    @Test fun readOnlyCoversTheRightRoomUpToTheVisibleTail() {
        val read = ConfirmedRead("g", true, "2026-12-14T02:00:00Z")
        assertTrue(read.covers("g", true, "2026-12-14T09:59:59+08:00"))
        assertFalse(read.covers("g", true, "2026-12-14T02:00:01Z"))
        assertFalse(read.covers("p", true, null))
        assertFalse(read.covers("g", false, null))
        assertFalse(read.covers("g", true, "unparseable"))
    }

    @Test fun receiptUpdatesAllBadgeScopesWithoutErasingNewArrivals() {
        val read = ConfirmedRead("g", true, "2026-12-14T02:00:00Z")
        val group = GroupRoomDto("g", "群聊", isMember = true, unreadCount = 1, lastMessageAt = read.through)
        val initial = ConversationListUiState(
            conversations = listOf(ConversationDto("p", unreadCount = 2)),
            groups = listOf(group)
        )
        assertEquals(3, initial.effectiveTotalUnread)
        val cleared = initial.afterRead(read)
        assertEquals(2, cleared.effectiveTotalUnread)
        assertEquals(2, cleared.privateUnreadCount)
        assertEquals(0, cleared.groupUnreadCount)
        val later = initial.copy(groups = listOf(group.copy(lastMessageAt = "2026-12-14T02:00:01Z")))
        assertEquals(1, later.afterRead(read).groupUnreadCount)
    }

    @Test fun startupAndDecreasesAreSilentAndSameHeadDoesNotRealert() {
        val signals = InboxSignals()
        assertEquals(InboxAction.SYNC_ACTIVE, signals.accept(3))
        assertEquals(InboxAction.ANNOUNCE, signals.accept(4, "fresh"))
        assertEquals(InboxAction.NONE, signals.accept(4, "fresh"))
        assertEquals(InboxAction.SYNC_ACTIVE, signals.accept(5, "fresh"))
        assertEquals(InboxAction.SYNC_ACTIVE, signals.accept(2))
        assertEquals(InboxAction.CANCEL, signals.accept(0))
        assertEquals(InboxAction.NONE, signals.accept(0))
        assertEquals(InboxAction.SYNC_ACTIVE, signals.accept(2, "fresh"))
        assertEquals(InboxAction.ANNOUNCE, signals.accept(3, "newer"))
    }
}
