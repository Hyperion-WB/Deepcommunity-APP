package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.notification.InboxTarget
import top.deepcommunity.app.ui.notification.resolveInboxTarget

class NotificationTargetTest {
    @Test fun commentsAndRepliesUseTheirOwnTargetUnderTheSameArticle() {
        assertEquals(InboxTarget.Post("post", "comment-a"), resolveInboxTarget("comment", "post", "comment-a"))
        assertEquals(InboxTarget.Post("post", "comment-b"), resolveInboxTarget("reply", "post", "comment-b"))
        assertEquals(InboxTarget.Post("post", "comment-c"), resolveInboxTarget("like_comment", "post", "comment-c"))
    }

    @Test fun oldNotificationsAndUnrelatedTargetsKeepTheirOriginalBehavior() {
        assertEquals(InboxTarget.Post("post"), resolveInboxTarget("comment", "post", null))
        assertEquals(InboxTarget.Post("post"), resolveInboxTarget("mention", "post", null))
        assertEquals(InboxTarget.Post("post"), resolveInboxTarget("like_post", "post", "not-used"))
        assertEquals(InboxTarget.Chat("group"), resolveInboxTarget("chat_message", "group", "not-used"))
        assertNull(resolveInboxTarget("comment", "../post?evil=true", "clean"))
        assertEquals(InboxTarget.Post("post"), resolveInboxTarget("comment", "post", "../comment"))
    }
}
