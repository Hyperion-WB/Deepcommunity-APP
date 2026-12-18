package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatInlineSpansTest {
    private fun spans(text: String, group: Boolean = true) =
        chatInlineSpans(text, group).map { it.kind to text.substring(it.start, it.end) }

    @Test fun groupMentionsRespectOffsetsAndPunctuation() {
        assertEquals(listOf(
            ChatInlineKind.Mention to "@Alice",
            ChatInlineKind.Mention to "＠阿青",
            ChatInlineKind.Mention to "@全体成员",
            ChatInlineKind.Mention to "@ab.cd-2"
        ), spans("🌱请@Alice. 和 ＠阿青，@全体成员 @ab.cd-2!"))
    }

    @Test fun linksAndMailDoNotCreateMentionHighlights() {
        assertEquals(listOf(
            ChatInlineKind.Link to "https://deepcommunity.top/@alice",
            ChatInlineKind.Mention to "@bob"
        ), spans("ask+hello@domain.com https://deepcommunity.top/@alice @bob"))
    }

    @Test fun keepsLiteralPrivateTextAndRejectsOverlongHandles() {
        assertEquals(emptyList<Pair<ChatInlineKind, String>>(), spans("Hi @alice", false))
        assertEquals(emptyList<Pair<ChatInlineKind, String>>(), spans("@${"a".repeat(33)}"))
    }
}
