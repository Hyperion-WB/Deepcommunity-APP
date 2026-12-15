package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.chat.ChatDraftQuote
import top.deepcommunity.app.ui.chat.ChatDraftWork
import top.deepcommunity.app.ui.chat.ChatQueuedMessage
import top.deepcommunity.app.ui.chat.ChatSavedWork
import top.deepcommunity.app.ui.chat.ChatWorkKey
import top.deepcommunity.app.ui.chat.validOutgoingChatText

class ChatOutboxTest {
    private val old = ChatDraftWork("原草稿", ChatDraftQuote("quoted", "同学", "内容", "text"))
    private val item = ChatQueuedMessage("original-id", old.text, old.quote?.id, false)

    @Test fun durableSnapshotRetainsExactStableRetryPayloadOnReopen() {
        val saved = ChatSavedWork(draft = old).enqueue(item, old, old, clearText = true)!!
        assertEquals(ChatDraftWork(), saved.draft)
        val reopened = Json.decodeFromString<ChatSavedWork>(Json.encodeToString(ChatSavedWork.serializer(), saved))
        assertEquals(listOf(item), reopened.pending)
        assertEquals("original-id", reopened.pending.single().clientId)
        assertEquals("quoted", reopened.pending.single().replyId)
        assertEquals(false, reopened.knownGroup)
        val processedAgain = reopened.enqueue(item, old, old, clearText = true)
        assertEquals(1, processedAgain!!.pending.size)
    }

    @Test fun newInputAndReplyAreNotOverwrittenByOldSend() {
        val editing = ChatDraftWork("发送期间新输入", old.quote!!.copy(id = "new-reply"))
        val queued = ChatSavedWork().enqueue(item, editing, old, clearText = true)!!
        assertEquals(editing, queued.draft)
        assertEquals(old.text, queued.pending.single().content)
        assertEquals("quoted", queued.pending.single().replyId)
    }

    @Test fun stickerConsumesSameReplyButNotRetainedText() {
        val queued = ChatSavedWork().enqueue(item.copy(group = true), old, old, clearText = false)!!
        assertEquals(ChatDraftWork(old.text), queued.draft)
        assertTrue(queued.knownGroup == true)
    }

    @Test fun acknowledgementClearsOnlyMatchingClientIds() {
        val others = item.copy(clientId = "second")
        val saved = ChatSavedWork(draft = old, pending = listOf(item, others))
        assertEquals(saved, saved.acknowledge(setOf("unrelated")))
        assertEquals(saved.copy(pending = listOf(others)), saved.acknowledge(setOf("original-id")))
    }

    @Test fun outboxCapKeepsExistingItemsAndDraftIntact() {
        val full = ChatSavedWork(old, List(30) { item.copy(clientId = "other-" + it) })
        assertNull(full.enqueue(item, old, old, clearText = true))
        assertEquals(30, full.pending.size)
        assertEquals(old, full.draft)
    }

    @Test fun storageKeysSeparateAccountAndConversationAndNeverUseRawPath() {
        val names = listOf(ChatWorkKey("a", "shared"), ChatWorkKey("b", "shared"),
            ChatWorkKey("a", "other"), ChatWorkKey("a", "../../shared"), ChatWorkKey("as", "hared"))
            .map { it.fileName() }
        assertEquals(5, names.toSet().size)
        assertTrue(names.all { it.matches(Regex("[0-9a-f]{64}\\.json")) })
        assertEquals(names.first(), ChatWorkKey("a", "shared").fileName())
    }

    @Test fun matchServerCodePointLimitForEmojiAndChineseText() {
        assertTrue(validOutgoingChatText("🌱".repeat(5000)))
        assertFalse(validOutgoingChatText("你".repeat(5001)))
        assertFalse(validOutgoingChatText("  "))
    }
}
