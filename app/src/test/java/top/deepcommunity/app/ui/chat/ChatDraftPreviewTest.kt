package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatDraftPreviewTest {
    @Test fun previewKeepsTextButNotQuoteOrFormatting() {
        val quote = ChatDraftQuote("1", "someone", "do not show", "text")
        assertEquals("第一行 第二行", ChatDraftWork(" \n第一行\t\n第二行 \u202E", quote).listPreview())
        assertNull(ChatDraftWork("　 \n", quote).listPreview())
        assertNull(ChatDraftWork().listPreview())
    }

    @Test fun truncationDoesNotSplitEmojiSurrogatePairs() {
        val draft = ChatDraftWork("🐟".repeat(65))
        assertEquals("🐟".repeat(63) + "…", draft.listPreview())
    }

    @Test fun identicalConversationKeysRemainSeparatedByAccount() {
        assertNotEquals(ChatWorkKey("account1", "room").fileName(), ChatWorkKey("account2", "room").fileName())
    }
}
