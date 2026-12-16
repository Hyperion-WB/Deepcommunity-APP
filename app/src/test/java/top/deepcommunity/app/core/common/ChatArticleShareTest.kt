package top.deepcommunity.app.core.common

import org.junit.Assert.*
import org.junit.Test

class ChatArticleShareTest {
    @Test fun onlyExactCanonicalSingleLinksBecomeNativeCards() {
        val link = "https://deepcommunity.top/p/book-42"
        val parsed = ChatContentParser.parse(link)
        assertEquals("book-42", parsed.articleShare?.id)
        assertEquals(link, parsed.pureText)
        assertEquals("[文章分享]", ChatContentParser.formatReplySnippet(link))
        for (invalid in listOf(
            "https://deepcommunity.top.evil.invalid/p/book-42",
            "https://deepcommunity.top/p/book-42?redirect=https://evil.invalid",
            "https://deepcommunity.top/p/../../outside",
            "https://deepcommunity.top/p/book-42\n其它正文",
            "http://deepcommunity.top/p/book-42"
        )) {
            assertNull(invalid, ChatContentParser.parse(invalid).articleShare)
        }
    }

    @Test fun legacyCardsIgnoreUntrustedUrlAndStripDirectionControls() {
        val parsed = ChatContentParser.parse(
            """{"post_id":"post_12","title":"清晨\u202E阅读","url":"https://evil.invalid/x","avatar":"https://evil.invalid/a.jpg"}""",
            "post_share"
        )
        assertEquals("清晨 阅读", parsed.articleShare?.title)
        assertEquals("https://deepcommunity.top/p/post_12", parsed.articleShare?.link)
        assertTrue(parsed.imageUrls.isEmpty())
    }

    @Test fun invalidLegacyCardsDoNotLeakJsonOrOpen() {
        val parsed = ChatContentParser.parse("""{"post_id":"../auth","title":"隐藏内容"}""", "post_share")
        assertNull(parsed.articleShare)
        assertEquals("文章分享已不可用", parsed.pureText)
    }
}
