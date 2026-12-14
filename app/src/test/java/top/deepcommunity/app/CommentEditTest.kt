package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Test
import top.deepcommunity.app.ui.post.commentHeadingIndex
import top.deepcommunity.app.ui.post.insertCommentEmoji

class CommentEditTest {
    @Test fun emojiFollowsSelectionInsteadOfAppending() {
        val edited = insertCommentEmoji("开头\n结尾", 2, 2, "😀")
        assertEquals("开头😀\n结尾", edited.text)
        assertEquals(4, edited.cursor)
        val next = insertCommentEmoji(edited.text, edited.cursor, edited.cursor, "❤️")
        assertEquals("开头😀❤️\n结尾", next.text)
        assertEquals(6, next.cursor)
    }

    @Test fun reverseSelectionAndStaleCursorAreSafe() {
        val edited = insertCommentEmoji("早上好", 2, 0, "🔥")
        assertEquals("🔥好", edited.text)
        assertEquals(2, edited.cursor)
        assertEquals("新文👍", insertCommentEmoji("新文", 16, 16, "👍").text)
    }

    @Test fun commentJumpSkipsGalleryAndPollEvenWithoutTextOrReplies() {
        assertEquals(2, commentHeadingIndex(0))
        assertEquals(1202, commentHeadingIndex(1200))
    }
}
