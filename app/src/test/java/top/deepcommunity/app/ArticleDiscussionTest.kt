package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.CommentDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.ui.post.articleDiscussionTotal
import top.deepcommunity.app.ui.post.insertAcknowledgedComment
import top.deepcommunity.app.ui.post.mergeAcknowledgedReplies
import top.deepcommunity.app.ui.post.mergeArticleRoots

class ArticleDiscussionTest {
    private fun entry(id: String, parent: String? = null) = CommentDto(
        id = id, postId = "post", parentId = parent, content = id
    )

    @Test fun articleTotalAndRootHeaderAreNotInterchangeable() {
        val post = Json.decodeFromString<PostItemDto>(
            """{"id":"post","title":"标题","created_at":"2026-12-15","comment_count":7}"""
        )
        val roots = listOf(entry("root").copy(replyTotal = 6))
        assertEquals(1, roots.size)
        assertEquals(7, articleDiscussionTotal(post.commentCount))
        assertEquals(8, articleDiscussionTotal(post.commentCount, 1))
        assertEquals(6, articleDiscussionTotal(post.commentCount, -1))
        assertEquals(0, articleDiscussionTotal(0, -1))
        assertEquals(Int.MAX_VALUE, articleDiscussionTotal(Int.MAX_VALUE, 1))
    }

    @Test fun ackAddsRootOrReplyToTheLoadedDiscussionWithoutDuplicate() {
        val roots = listOf(entry("root").copy(replyTotal = 4, replies = listOf(entry("child", "root"))))
        val nested = entry("nested", "child")
        val merged = insertAcknowledgedComment(roots, nested)
        assertEquals(1, merged.size)
        assertEquals(5, merged.single().replyTotal)
        assertEquals(listOf("child", "nested"), merged.single().replies.map { it.id })
        assertSame(merged, insertAcknowledgedComment(merged, nested))
        assertEquals(listOf("root", "new"), insertAcknowledgedComment(merged, entry("new")).map { it.id })
    }

    @Test fun staleRootOrReplyReadDoesNotDiscardAnAcknowledgedChild() {
        val old = entry("child", "root")
        val root = entry("root").copy(replyTotal = 4, replies = listOf(old))
        val before = listOf(root)
        val recent = entry("new", "root")
        val current = insertAcknowledgedComment(before, recent)
        val replies = mergeAcknowledgedReplies(root.replies, current.single().replies, listOf(old))
        assertEquals(listOf("child", "new"), replies.map { it.id })
        val recentRoot = entry("new-root")
        val refreshed = mergeArticleRoots(before, current + recentRoot, before)
        assertEquals(listOf("root", "new-root"), refreshed.map { it.id })
        assertEquals(listOf("child", "new"), refreshed[0].replies.map { it.id })
        assertEquals(5, refreshed[0].replyTotal)
        val echoed = mergeArticleRoots(before, current, current)
        assertEquals(5, echoed[0].replyTotal)
        val headOnly = listOf(root.copy(replyTotal = 5))
        val countedButNotInPreview = mergeArticleRoots(before, current, headOnly)
        assertEquals(5, countedButNotInPreview[0].replyTotal)
        assertEquals(listOf("child", "new"), countedButNotInPreview[0].replies.map { it.id })
    }

    @Test fun deletedRootStaysKnownWithoutInventingAuthorOrDeletingItsReplies() {
        val tombstone = Json.decodeFromString<CommentDto>(
            """{"id":"root","post_id":"post","content":"已删除","is_deleted":true,
                "reply_total":1,"replies":[{"id":"reply","post_id":"post","parent_id":"root","content":"仍可见"}]}"""
        )
        assertTrue(tombstone.isDeleted)
        assertFalse(tombstone.replies.single().isDeleted)
        assertNull(tombstone.effectiveAuthorId)
    }
}
