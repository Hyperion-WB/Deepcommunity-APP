package top.deepcommunity.app.ui.post

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.model.PostAuthorDto
import top.deepcommunity.app.data.model.PostLikerDto
import top.deepcommunity.app.data.model.PostLikesPageDto

class PostLikesPolicyTest {
    private val post = PostItemDto("id", "title", authorId = "author", createdAt = "", status = "published")

    @Test fun onlyPublishedArticleAuthorIsEligible() {
        assertTrue(canViewPostLikes("author", post))
        assertFalse(canViewPostLikes("administrator", post))
        assertFalse(canViewPostLikes(null, post))
        assertFalse(canViewPostLikes("author", post.copy(status = "draft")))
        assertFalse(canViewPostLikes("author", post.copy(postType = "food_topic")))
        assertTrue(canViewPostLikes("author", post.copy(authorId = null, author = PostAuthorDto(id = "author"))))
    }

    @Test fun pageDeduplicatesAndDoesNotLoopCursor() {
        val first = appendPostLikes(PostLikesState(), null,
            PostLikesPageDto(listOf(PostLikerDto("a"), PostLikerDto("a"), PostLikerDto("bot")), "one", true))
        assertEquals(listOf("a", "bot"), first.rows.map { it.username })
        assertEquals("one", first.nextCursor)
        val final = appendPostLikes(first, "one", PostLikesPageDto(listOf(PostLikerDto("b")), "one", true))
        assertEquals(listOf("a", "bot", "b"), final.rows.map { it.username })
        assertNull(final.nextCursor)
        assertNotNull(final.error)
    }
}
