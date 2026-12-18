package top.deepcommunity.app.ui.post

import org.junit.Assert.assertEquals
import org.junit.Test

class ArticleCommentStageTest {
    @Test fun slowDragFindsNearestStage() {
        assertEquals(ArticleCommentStage.Hidden, settleArticleCommentStage(.20f, 0f))
        assertEquals(ArticleCommentStage.Half, settleArticleCommentStage(.55f, 0f))
        assertEquals(ArticleCommentStage.Expanded, settleArticleCommentStage(.81f, 0f))
    }

    @Test fun flingsFindTheNextOpenStage() {
        assertEquals(ArticleCommentStage.Half, settleArticleCommentStage(.12f, -850f))
        assertEquals(ArticleCommentStage.Expanded, settleArticleCommentStage(.51f, -850f))
        assertEquals(ArticleCommentStage.Half, settleArticleCommentStage(.83f, 850f))
        assertEquals(ArticleCommentStage.Hidden, settleArticleCommentStage(.51f, 850f))
    }
    @Test fun briefFingerDriftDoesNotCloseHalfSheet() {
        assertEquals(ArticleCommentStage.Half, settleArticleCommentStage(.37f, 640f))
    }
    @Test
    fun springRetainsOnlyVelocityTowardItsTarget() {
        assertEquals(3f, articleCommentSpringVelocity(.51f, .92f, 6f), 0f)
        assertEquals(-2f, articleCommentSpringVelocity(.92f, .51f, -2f), 0f)
        assertEquals(0f, articleCommentSpringVelocity(.51f, .92f, -2f), 0f)
        assertEquals(0f, articleCommentSpringVelocity(.51f, .51f, 2f), 0f)
    }
}
