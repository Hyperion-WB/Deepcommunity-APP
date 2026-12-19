package top.deepcommunity.app.ui.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GengMailNotificationTargetTest {
    private val root = "https://deepcommunity.top/?tab=geng"
    private val id = "ade0fea5-1aa1-4c85-ba6f-8f4137f3c729"

    @Test fun opensOnlyExactOfficialPageForRealIssue() {
        assertEquals(InboxTarget.GengMail("$root&geng_mail=$id"), resolveInboxTarget("geng_game_mail", id, null))
        assertNull(resolveInboxTarget("geng_brawl_mail", id, null))
    }

    @Test fun malformedTargetOpensGenericInboxWithoutTransmittingPayload() {
        for (bad in listOf(null, "", "opaque", "https://bad.invalid/", "$id&extra=1", "../$id", "${id}%0a")) {
            assertEquals(InboxTarget.GengMail(root), resolveInboxTarget("geng_game_mail", bad, "irrelevant"))
        }
    }

    @Test fun preExistingDestinationsAreUnchanged() {
        assertEquals(InboxTarget.Chat("safe-chat"), resolveInboxTarget("chat_message", "safe-chat", null))
        assertEquals(InboxTarget.Post("post-1", "comment-2"), resolveInboxTarget("reply", "post-1", "comment-2"))
        assertNull(resolveInboxTarget("reply", "../post", null))
    }
}
