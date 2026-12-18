package top.deepcommunity.app.ui.post

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentDraftTest {
    @Test fun storageKeysSeparateAccountsAndPostsWithoutWritingTheirIds() {
        val key = CommentDraftKey("account", "post").fileName
        assertTrue(key.matches(Regex("[a-f0-9]{64}")))
        assertEquals(key, CommentDraftKey("account", "post").fileName)
        assertNotEquals(key, CommentDraftKey("other", "post").fileName)
        assertNotEquals(key, CommentDraftKey("account", "other").fileName)
        assertNotEquals(CommentDraftKey("ab", "c").fileName, CommentDraftKey("a", "bc").fileName)
    }

    @Test fun textAndReplyRoundTripWithoutTransientMedia() {
        val draft = CommentDraft("first-write", "你好\n🌱", "comment-9", "匿名读者")
        val blob = Json.encodeToString(CommentDraft.serializer(), draft)
        assertEquals(draft, Json.decodeFromString(CommentDraft.serializer(), blob))
        assertFalse(blob.contains("image", ignoreCase = true))
        assertFalse(CommentDraft("first-write", "", "comment-9", "匿名读者").isEmpty)
        assertTrue(CommentDraft("first-write", "").isEmpty)
    }

    @Test fun lateReceiptNeverMatchesANewerRevisionEvenIfUserRetypedTheSameText() {
        assertTrue(matchesCommentDraftReceipt("original-revision", "original-revision"))
        assertFalse(matchesCommentDraftReceipt("original-revision", "retyped-revision"))
        assertFalse(matchesCommentDraftReceipt(null, "restored-draft"))
    }
}
