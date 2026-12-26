package top.deepcommunity.app.ui.chat

import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.ChatMessageDto

class ChatSocialPolicyTest {
    @Test fun ownerAndPeersAreProtected() {
        assertFalse(mayManageChatTarget("a","admin","user","b","owner"))
        assertFalse(mayManageChatTarget("a","admin","user","b","admin"))
        assertFalse(mayManageChatTarget("a","admin","user","b",null))
        assertTrue(mayManageChatTarget("a","admin","user","b","member"))
        assertTrue(mayManageChatTarget("a","owner","user","b","admin"))
        assertTrue(mayManageChatTarget("a","member","super_admin","b","owner"))
        assertFalse(mayManageChatTarget("a","owner","super_admin","a","owner"))
    }

    @Test fun strictReplySurvivesRetryWithoutDestroyingMainDraft() {
        val draft = ChatDraftWork("unfinished",ChatDraftQuote("old","name","quote","text"))
        val message = ChatQueuedMessage("one","thread", "root", true, strictReply=true)
        val first=ChatSavedWork(draft).enqueue(message,draft,null,false)!!
        val persisted=Json.decodeFromString(ChatSavedWork.serializer(),Json.encodeToString(ChatSavedWork.serializer(),first))
        assertEquals(draft,persisted.draft)
        assertTrue(persisted.pending.single().strictReply)
        assertEquals(persisted,persisted.enqueue(message,draft,null,false))
        assertFalse(Json.decodeFromString(ChatQueuedMessage.serializer(), """{"clientId":"old","content":"hi","replyId":null,"group":true}""").strictReply)
    }

    @Test fun duplicateServerIdsAndLegacyAliasesNeverProduceDuplicateLazyKeys() {
        val row=ChatMessageDto("s",senderId="me",content="hi",clientMsgId="nonce",createdAt="2026-12-16T00:00:00Z")
        val pending=ChatQueuedMessage("nonce","hi",null,true)
        val timeline=ChatRenderTimeline(listOf(row,row,row.copy(id="different")),listOf(pending,pending),"me",false,false)
        assertEquals(2,timeline.messages.size)
        assertEquals(2,timeline.messages.map(timeline::messageKey).distinct().size)
        assertTrue(timeline.queued.isEmpty())
    }

    @Test fun trustedFlagAloneDisplaysInfinity() {
        assertEquals("∞",GroupLevelProgress(1,10,100,42,true).displayXp)
        assertEquals("42 XP",GroupLevelProgress(1,10,100,42).displayXp)
    }

    @Test fun inputsAndCaptureAreBounded() {
        assertEquals("2026-12-26T16:00:00Z",localSocialTime("2026-12-27 00:00",ZoneId.of("Asia/Shanghai")))
        assertNull(localSocialTime("2026-02-30 08:00"))
        assertNull(socialCollectionId("【消息合集】not-an-id"))
        assertEquals("00000000-0000-0000-0000-000000000001",socialCollectionId("【消息合集】00000000-0000-0000-0000-000000000001"))
        assertTrue(safeChatCapture(1200,1000))
        assertFalse(safeChatCapture(100000,100000))
        assertFalse(safeChatCapture(0,100))
        val book=SocialAttemptBook()
        assertEquals("stable",book.id("request"){"stable"})
        assertEquals("stable",book.id("request"){"different"})
        book.confirmed("request","stable")
        assertEquals("new",book.id("request"){"new"})
    }
}
