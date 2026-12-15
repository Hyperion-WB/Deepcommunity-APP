package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.CommentDto
import top.deepcommunity.app.data.model.CommentLocationDto
import top.deepcommunity.app.data.model.NotificationDto
import top.deepcommunity.app.ui.post.commentAnchorUnavailable
import top.deepcommunity.app.ui.post.exactPostComment
import top.deepcommunity.app.ui.post.injectAnchoredComment
import top.deepcommunity.app.ui.post.previewAnchoredReplies

class PostCommentAnchorTest {
    private val wire = Json { ignoreUnknownKeys = true }
    private fun comment(id: String, parent: String? = null, post: String = "p") =
        CommentDto(id = id, postId = post, content = "内容 $id", parentId = parent)

    @Test fun notificationIdsAndBoundedLocateShapeMatchServer() {
        val notification = wire.decodeFromString<NotificationDto>(
            """{"id":"notice","action_type":"reply","brief":"reply","target_id":"p","comment_id":"child","created_at":"2026-12-13"}"""
        )
        val location = wire.decodeFromString<CommentLocationDto>(
            """{"root":{"id":"root","post_id":"p","content":"visible root","replies":[
                {"id":"child","parent_id":"middle","post_id":"p","content":"deep reply"}
            ]},"has_replies":true}"""
        )
        assertTrue(location.hasReplies)
        val target = exactPostComment(notification.targetId!!, notification.commentId!!, location)
        assertEquals("child", target?.id)
        assertEquals("middle", target?.parentId)
        assertEquals("child", injectAnchoredComment(emptyList(), location.root, target!!).single().replies.single().id)
    }

    @Test fun neverJumpToWrongArticleMissingParentOrDeletedTarget() {
        val root = comment("root")
        val child = comment("child", "root")
        assertNull(exactPostComment("different", "child", CommentLocationDto(root.copy(replies = listOf(child)), true)))
        assertNull(exactPostComment("p", "child", CommentLocationDto(root.copy(replies = listOf(child.copy(postId = "other"))))))
        assertNull(exactPostComment("p", "child", CommentLocationDto(root.copy(replies = listOf(child.copy(isDeleted = true))))))
        assertNull(exactPostComment("p", "child", CommentLocationDto(root)))
        assertNull(exactPostComment("p", "root", CommentLocationDto(root.copy(isDeleted = true))))
        val tombstone = root.copy(content = "该评论已被删除", isDeleted = true, replies = listOf(child))
        assertEquals(child, exactPostComment("p", "child", CommentLocationDto(tombstone)))
        assertTrue(injectAnchoredComment(listOf(root), tombstone, child).single().isDeleted)
        assertTrue(commentAnchorUnavailable(404))
        assertTrue(commentAnchorUnavailable(410))
        assertFalse(commentAnchorUnavailable(500))
        assertFalse(commentAnchorUnavailable(null))
    }

    @Test fun olderRootAndDeepReplyDeduplicateWhenTheirPageLaterArrives() {
        val priorRoot = comment("older", post = "p")
        val child = comment("reply", "older")
        val shallow = (1..2).map { comment("preview-$it", "older") }
        val canonicalOlder = priorRoot.copy(replies = shallow, replyTotal = 183)
        val recent = comment("recent")
        val anchored = injectAnchoredComment(listOf(recent), priorRoot.copy(replies = listOf(child)), child)
        assertEquals(listOf("older", "recent"), anchored.map { it.id })
        val afterPage = injectAnchoredComment(anchored, priorRoot, child, canonicalOlder)
        assertEquals(listOf("older", "recent"), afterPage.map { it.id })
        assertEquals(listOf("preview-1", "preview-2", "reply"), afterPage.first().replies.map { it.id })
        assertEquals(183, afterPage.first().replyTotal)
        assertEquals(afterPage, injectAnchoredComment(afterPage, priorRoot, child))
    }

    @Test fun positionedReplyIsMountedEvenWhenFarDownWithoutGrowingTheEntireThread() {
        val replies = (1..380).map { comment("r$it", "root") }
        assertEquals(listOf("r1", "r2", "r365"), previewAnchoredReplies(replies, 2, "r365").map { it.id })
        assertEquals(listOf("r1", "r2"), previewAnchoredReplies(replies, 2, "r2").map { it.id })
        assertEquals(listOf("r1", "r2"), previewAnchoredReplies(replies, 2, "missing").map { it.id })
    }
}
