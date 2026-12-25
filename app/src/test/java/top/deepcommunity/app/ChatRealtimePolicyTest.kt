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
import top.deepcommunity.app.ui.chat.ChatRealtimeSync
import top.deepcommunity.app.ui.chat.canPaintLiveMessage
import top.deepcommunity.app.ui.chat.chatBridgeRetryDelay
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

    @Test fun completeBroadcastPaintsCanonicalRowWithoutWaitingForHistory() {
        val wire = parseChatRealtime("""{"type":"group_msg","room_id":"room","msg_id":"m","sender_id":"u","sender_nickname":"D友","content":"hello","msg_type":"text","seq_id":23,"created_at":"2026-12-25T03:04:05+00:00","client_msg_id":"request","reply_to_id":"before","reply_sender":"小D","reply_snippet":"reply"}""")!!
        val row = wire.message!!
        assertEquals("room", row.roomId)
        assertEquals("m", row.id)
        assertEquals("u", row.senderId)
        assertEquals("D友", row.displayName)
        assertEquals("request", row.clientMsgId)
        assertEquals("before", row.effectiveReplyId)
        assertEquals("reply", row.replySnippet)
        assertEquals(23L, row.seqId)
        val dm = parseChatRealtime("""{"type":"new_msg","conversation_id":"dm","msg_id":"d","sender_id":"u","content":"hi","seq_id":8,"created_at":"2026-12-25T03:04:05+00:00","reply_to_id":null,"reply_sender":null,"reply_snippet":null}""")!!.message!!
        assertEquals("dm", dm.conversationId)
        assertEquals("text", dm.msgType)
        assertEquals("", dm.replySnippet)
    }

    @Test fun suspiciousIncompleteOrLegacyFramesOnlyRequestHistory() {
        val base = """{"type":"new_message","conversation_id":"dm","message":{"id":"m","conversation_id":"foreign","sender_id":"u","msg_type":"text","content":"secret","created_at":"2026-12-25T03:04:05+00:00"}}"""
        assertNull(parseChatRealtime(base)?.message)
        val valid = base.replace("foreign", "dm")
        assertEquals("m", parseChatRealtime(valid)?.message?.id)
        assertNull(parseChatRealtime(valid.replace("2026-12-25T03:04:05+00:00", "invalid"))?.message)
        val missingSender = valid.replace("\"sender_id\":\"u\",", "")
        assertFalse(missingSender.contains("sender_id"))
        assertNull(parseChatRealtime(missingSender)?.message)
        assertTrue(parseChatRealtime("""{"type":"group_kicked","room_id":"room"}""")!!.groupRevoked)
        assertTrue(parseChatRealtime("""{"type":"group_left","room_id":"room"}""")!!.groupRevoked)
        assertTrue(parseChatRealtime("""{"type":"group_closed","room_id":"room"}""")!!.groupRevoked)
    }

    @Test fun directPaintNeverCrossesAnUnverifiedBridgeOrHistoricalAnchor() {
        assertTrue(canPaintLiveMessage(true, false, false, ChatRealtimeSync.Idle))
        assertTrue(canPaintLiveMessage(true, false, false, ChatRealtimeSync.Syncing))
        assertFalse(canPaintLiveMessage(false, false, false, ChatRealtimeSync.Idle))
        assertFalse(canPaintLiveMessage(true, true, false, ChatRealtimeSync.Syncing))
        assertFalse(canPaintLiveMessage(true, false, true, ChatRealtimeSync.Idle))
        for (state in listOf(ChatRealtimeSync.Continue, ChatRealtimeSync.Retry, ChatRealtimeSync.Reload)) {
            assertFalse(canPaintLiveMessage(true, false, false, state))
        }
        assertEquals(650L, chatBridgeRetryDelay(0))
        assertEquals(1_800L, chatBridgeRetryDelay(1))
        assertNull(chatBridgeRetryDelay(2))
    }

    @Test fun immediateFastPathThenHistoryReceiptDoesNotDuplicateArrivalOrRecall() {
        data class Row(val id: String, val seq: Long, val recalled: Boolean = false)
        fun order(row: Row) = ChatOrder("2026-12-25T03:04:05+00:00", row.seq, row.id)
        fun update(before: Row?, incoming: Row) =
            incoming.copy(recalled = incoming.recalled || before?.recalled == true)
        val baseline = listOf(Row("one", 1))
        val (live, arrival) = mergeLiveChat(baseline, listOf(Row("three", 3)), ::order, ::update)
        assertEquals(listOf("one", "three"), live.map { it.id })
        assertEquals(listOf("three"), arrival.map { it.id })
        val (bridged, added) = mergeLiveChat(live, listOf(Row("two", 2), Row("three", 3)), ::order, ::update)
        assertEquals(listOf("one", "two", "three"), bridged.map { it.id })
        assertEquals(listOf("two"), added.map { it.id })
        val (recalled, recallArrivals) = mergeLiveChat(bridged, listOf(Row("three", 3, true)), ::order, ::update)
        assertTrue(recalled.last().recalled)
        assertTrue(recallArrivals.isEmpty())
        val (stale, staleArrivals) = mergeLiveChat(recalled, listOf(Row("three", 3)), ::order, ::update)
        assertTrue(stale.last().recalled)
        assertTrue(staleArrivals.isEmpty())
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
