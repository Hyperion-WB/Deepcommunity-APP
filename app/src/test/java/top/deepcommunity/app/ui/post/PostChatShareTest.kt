package top.deepcommunity.app.ui.post

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto

class PostChatShareTest {
    private val direct = PostShareRecipient("same", false, "联系人")
    private val group = PostShareRecipient("same", true, "会话群")

    @Test fun onlyJoinedGroupsAndRealConversationsAppear() {
        val groups = postShareGroups(listOf(
            GroupRoomDto("public", "公开但未加入", isPublic = true),
            GroupRoomDto("private", "已加入私密群", isPublic = false, isMember = true),
            GroupRoomDto("private", "重复群", isMember = true),
            GroupRoomDto("../unsafe", "异常 ID", isMember = true)
        ))
        val directs = postShareDirect(listOf(
            ConversationDto("one", peerNickname = "", peerUsername = "用户一"),
            ConversationDto("one", peerUsername = "重复")
        ))
        assertEquals(listOf("group:private"), groups.map { it.key })
        assertEquals(listOf("用户一"), directs.map { it.name })
    }

    @Test fun routeTypeIsExplicitAndPublicLinkContainsOnlyPostId() {
        val attempts = PostShareAttempts()
        val pm = checkNotNull(postShareMessage("p1", "published", direct, attempts))
        val gm = checkNotNull(postShareMessage("p1", "published", group, attempts))
        assertEquals("https://deepcommunity.top/p/p1", pm.content)
        assertEquals(pm.content, gm.content)
        assertFalse(pm.group)
        assertTrue(gm.group)
        assertNull(gm.replyId)
        assertNotEquals(pm.clientId, gm.clientId)
    }

    @Test fun retryKeepsIdUntilServerConfirmsThenRequiresNewId() {
        val attempts = PostShareAttempts()
        val first = attempts.idFor("p1", direct)
        assertEquals(first, attempts.idFor("p1", direct.copy(name = "改昵称")))
        assertNotEquals(first, attempts.idFor("p2", direct))
        attempts.confirm("p1", direct)
        assertNotEquals(first, attempts.idFor("p1", direct))
    }

    @Test fun invalidOrUnpublishedPostNeverBuildsAMessage() {
        var allocated = 0
        val attempts = PostShareAttempts { "id-${++allocated}" }
        for (status in listOf(null, "draft", "scheduled", "hidden")) {
            assertNull(postShareMessage("p1", status, direct, attempts))
        }
        assertNull(postShareMessage("../other", "published", direct, attempts))
        assertNull(postShareMessage("p1", "published", direct.copy(id = "../other"), attempts))
        assertEquals(0, allocated)
    }
}
