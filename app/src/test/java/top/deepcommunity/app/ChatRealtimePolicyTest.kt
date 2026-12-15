package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.chat.ChatCatchupStep
import top.deepcommunity.app.ui.chat.ChatCatchupWindow
import top.deepcommunity.app.ui.chat.ChatHistoryCursor
import top.deepcommunity.app.ui.chat.ChatHistoryPage
import top.deepcommunity.app.ui.chat.ChatOrder
import top.deepcommunity.app.ui.chat.ChatRealtimeWire
import top.deepcommunity.app.ui.chat.mergeLiveChat
import top.deepcommunity.app.ui.chat.olderChatCursor
import top.deepcommunity.app.ui.chat.parseChatRealtime

class ChatRealtimePolicyTest {
    @Test fun socketFramesOnlyClassifyConfirmedChatTypesAndRoomIds() {
        assertEquals(ChatRealtimeWire(false, "dm", null),
            parseChatRealtime("""{"type":"new_msg","conversation_id":"dm","msg_id":"m"}"""))
        assertEquals(ChatRealtimeWire(true, "room", "old"),
            parseChatRealtime("""{"type":"group_recall","room_id":"room","message_id":"old"}"""))
        assertEquals(ChatRealtimeWire(false, "dm", "old"),
            parseChatRealtime("""{"type":"recall","conversation_id":"dm","message_id":"old"}"""))
        assertNull(parseChatRealtime("""{"type":"group_recall","room_id":"room"}"""))
        assertNull(parseChatRealtime("""{"type":"typing","conversation_id":"dm"}"""))
        assertNull(parseChatRealtime("""not JSON"""))
    }

    @Test fun olderWireCursorsMatchWebsiteIncludingSameTimestampAndNullLegacySequence() {
        assertEquals(ChatHistoryCursor.Direct("oldest"), olderChatCursor(false, "oldest", "", null))
        assertEquals(ChatHistoryCursor.Group("""["2026-12-15T03:04:05+00:00",14,"oldest"]"""),
            olderChatCursor(true, "oldest", "2026-12-15T03:04:05+00:00", 14))
        assertTrue((olderChatCursor(true, "oldest", "old", null) as ChatHistoryCursor.Group).value.contains(",null,"))
    }

    @Test fun reconnectDoesNotPublishUntilAllMissingPagesReachTheAnchor() {
        var window = ChatCatchupWindow<String>(boundary = "n60")
        for (page in 0..3) {
            val min = 301 - (page + 1) * 60
            val rows = (min until min + 60).map { "n" + it }
            val result = window.advance(ChatHistoryPage(rows, ChatHistoryCursor.Direct(rows.first()), true)) { it }
            assertTrue(result is ChatCatchupStep.More)
            window = (result as ChatCatchupStep.More).resume
        }
        assertEquals(ChatHistoryCursor.Direct("n61"), window.cursor)
        val final = window.advance(ChatHistoryPage((1..60).map { "n" + it }, null, false)) { it }
        assertEquals((60..300).map { "n" + it }, (final as ChatCatchupStep.Complete).ascending)
    }

    @Test fun repeatedOrMissingCursorsDoNotSilentlySkipLargeGaps() {
        val initial = ChatCatchupWindow<String>(boundary = "known")
        val first = initial.advance(ChatHistoryPage(listOf("recent"), ChatHistoryCursor.Direct("recent"), true)) { it }
            as ChatCatchupStep.More
        assertSame(ChatCatchupStep.CannotBridge, first.resume.advance(
            ChatHistoryPage(listOf("recent"), ChatHistoryCursor.Direct("recent"), true)) { it })
        assertSame(ChatCatchupStep.CannotBridge, initial.advance(ChatHistoryPage(listOf("new"), null, true)) { it })
        assertSame(ChatCatchupStep.CannotBridge, initial.advance(ChatHistoryPage(listOf("new"), null, false)) { it })
        val fromEmpty = ChatCatchupWindow<String>(boundary = null)
        assertEquals(ChatCatchupStep.Complete(listOf("new")),
            fromEmpty.advance(ChatHistoryPage(listOf("new"), null, false)) { it })
    }

    @Test fun updateExistingMessageAndKeepRecallStickyWithoutDuplicateUnreadArrival() {
        data class Message(val id: String, val seq: Long, val recall: Boolean = false, val reply: String = "")
        val sameTime = "2026-12-15T01:01:02.015+00:00"
        fun order(it: Message) = ChatOrder(sameTime, it.seq, it.id)
        val old = listOf(Message("a", 1), Message("c", 3, recall = true))
        val fresh = listOf(Message("a", 1, recall = true), Message("b", 2, reply = "修正引用"), Message("c", 3))
        val (merged, added) = mergeLiveChat(old, fresh, ::order) { previous, remote ->
            remote.copy(recall = previous?.recall == true || remote.recall)
        }
        assertEquals(listOf("a", "b", "c"), merged.map { it.id })
        assertEquals(listOf("b"), added.map { it.id })
        assertTrue(merged[0].recall)
        assertFalse(merged[1].recall)
        assertTrue(merged[2].recall)
        assertEquals("修正引用", merged[1].reply)
    }

    @Test fun maliciousOrHugeGapCannotKeepUnboundedBackfillInMemory() {
        var window = ChatCatchupWindow<String>(boundary = "b")
        repeat(15) {
            window = (window.advance(ChatHistoryPage(listOf("n"+it), ChatHistoryCursor.Direct("n"+it), true)) { it }
                as ChatCatchupStep.More).resume
        }
        assertSame(ChatCatchupStep.CannotBridge,
            window.advance(ChatHistoryPage(listOf("next"), ChatHistoryCursor.Direct("next"), true)) { it })
    }
}
