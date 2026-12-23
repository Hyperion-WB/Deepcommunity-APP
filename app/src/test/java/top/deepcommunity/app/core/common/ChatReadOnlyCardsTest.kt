package top.deepcommunity.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatReadOnlyCardsTest {
    private val id = "ade0fea5-1aa1-4c85-ba6f-8f4137f3c729"

    @Test fun websiteSnapshotFieldsArePlainAndOnlyPostIdIsActionable() {
        val parsed = ChatContentParser.parse(
            """{"post_id":"$id","title":"测试","summary":"一段内容","author":"作者","avatar":"https://bad.invalid/x","url":"https://bad.invalid/x"}""",
            "post_share"
        )
        val article = requireNotNull(parsed.articleShare)
        assertEquals(id, article.id)
        assertTrue(article.link.endsWith("/p/$id"))
        assertEquals("一段内容", article.summary)
        assertEquals("作者", article.author)
        assertTrue(parsed.imageUrls.isEmpty())
    }

    @Test fun forgedArticleAndFarmBulletinDoNotBecomeNavigationOrImages() {
        assertNull(ChatContentParser.parse("""{"post_id":"../chat"}""", "post_share").articleShare)
        val parsed = ChatContentParser.parse("公示内容 https://bad.invalid/art.png", "farm_apology")
        assertEquals("菜园赎罪公示", parsed.farmBulletin?.title)
        assertTrue(parsed.imageUrls.isEmpty())
        assertNull(parsed.articleShare)
        assertEquals(720, parseChatFarmBulletin("长".repeat(1000), "farm_notice").body?.length)
    }
}
