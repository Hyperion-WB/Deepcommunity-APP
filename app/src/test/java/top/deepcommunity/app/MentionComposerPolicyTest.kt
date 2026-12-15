package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import top.deepcommunity.app.core.common.MentionQuery
import top.deepcommunity.app.core.common.MentionReplacement
import top.deepcommunity.app.core.common.findMentionQuery
import top.deepcommunity.app.core.common.replaceMention

class MentionComposerPolicyTest {
    private fun at(input: String, composing: Boolean = false): MentionQuery? {
        val caret = input.indexOf('|')
        return findMentionQuery(input.replace("|", ""), caret, caret, composing)
    }

    @Test fun locatesTheCaretTokenAndShowsAllMembersForLoneAt() {
        assertEquals(MentionQuery(0, 1, ""), at("@|"))
        assertEquals(MentionQuery(3, 8, "小"), at("你好 @小|星星a"))
        assertEquals(MentionQuery(2, 5, "安"), at("好！@安|宁"))
        assertEquals(MentionQuery(2, 5, "a"), at("🙂@a|b"))
        assertEquals(MentionQuery(2, 5, "a"), at("🙂＠a|b"))
    }

    @Test fun scopedReplacementKeepsOtherMentionsSuffixAndOneSeparator() {
        val source = "给 @old 和 @albert 开会"
        val caret = source.indexOf("bert")
        val word = findMentionQuery(source, caret, caret)!!
        val result = replaceMention(source, word, "Alice")
        val expected = "给 @old 和 @Alice 开会"
        assertEquals(MentionReplacement(expected, expected.indexOf("开")), result)
        val edited = "🙂 @阿\n下一行 🎈"
        val index = edited.indexOf('\n')
        val found = findMentionQuery(edited, index, index)!!
        val withSuffix = "🙂 @阿里 \n下一行 🎈"
        assertEquals(MentionReplacement(withSuffix, withSuffix.indexOf('\n')),
            replaceMention(edited, found, "阿里"))
        assertEquals(MentionReplacement("@bob ", 5), replaceMention("@", MentionQuery(0, 1, ""), "bob"))
    }

    @Test fun noSuggestionsDuringImeSelectionOrEmail() {
        assertNull(at("alice@example|.org"))
        assertNull(at("first.last+team@ex|"))
        assertNull(at("你好 @@|"))
        assertNull(at("你好 @li|", composing = true))
        assertNull(at("你好 @王|", composing = true))
        assertNull(at("你好 @li |"))
        assertNull(findMentionQuery("@alice", 6, 1))
        assertNull(findMentionQuery("@alice", 8, 8))
        assertNull(findMentionQuery("@alice", 0, 0))
    }

    @Test fun outOfDateTapAndMalformedUsernamesNeverModifyDraft() {
        val stale = at("先 @al|fred 后")!!
        assertNull(replaceMention("先 @bo 后", stale, "Alice"))
        assertNull(replaceMention("先 @alfred 后", stale, "@all"))
        assertNull(replaceMention("先 @alfred 后", stale, "含 空格"))
        assertNull(replaceMention("@", MentionQuery(-1, 2, "wrong"), "bob"))
        assertNull(at("@" + "a".repeat(33) + "|"))
        assertEquals("a".repeat(32), at("@" + "a".repeat(32) + "|")?.query)
    }
}
