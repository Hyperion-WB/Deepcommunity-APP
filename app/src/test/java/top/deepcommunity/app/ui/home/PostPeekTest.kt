package top.deepcommunity.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import top.deepcommunity.app.data.model.PostItemDto

class PostPeekTest {
    @Test fun onlyDeliberateVerticalSwipeNavigatesOrCloses() {
        assertEquals(PostPeekAction.Keep, finishPostPeekDrag(0f, 0f))
        assertEquals(PostPeekAction.Keep, finishPostPeekDrag(-65.9f, 6f))
        assertEquals(PostPeekAction.Keep, finishPostPeekDrag(-85f, 90f))
        assertEquals(PostPeekAction.Keep, finishPostPeekDrag(Float.NaN, 0f))
        assertEquals(PostPeekAction.Open, finishPostPeekDrag(-66f, 0f))
        assertEquals(PostPeekAction.Close, finishPostPeekDrag(66f, 10f))
    }
    @Test fun excerptTakesOnlyTheLeadAndMarksOmittedParagraphs() {
        val p = PostItemDto("k", "标题", createdAt = "", summary = "<p>一&nbsp;段</p><p>二</p><p>三</p>",
            contentMd = "**正文**\n\n![图](https://example.com/x) [名称](https://example.com)\n\n第三段")
        assertEquals("一 段…", postPeekExcerpt(p))
        assertEquals("正文…", postPeekExcerpt(p.copy(summary = " ")))
        assertEquals("正文 & 高清",
            postPeekExcerpt(p.copy(summary = null, contentMd = null, contentHtml = "<script>不要</script><div>正文 &amp; 高清</div>")))
        assertFalse(postPeekExcerpt(p).contains("https://"))
    }
    @Test fun excerptSkipsMediaOnlySummaryAndKeepsEmojiIntactAtLimit() {
        val lead = "字".repeat(117) + "🌱" + "剩余正文"
        val p = PostItemDto("k", "标题", createdAt = "", summary = "![图](https://example.com/x)", contentMd = lead)
        assertEquals("字".repeat(117) + "🌱…", postPeekExcerpt(p))
    }

    @Test fun rawUrlsDoNotTurnIntoAnExtraPreviewLine() {
        val p = PostItemDto("k", "标题", createdAt = "",
            summary = "活动详情 https://example.com/long-slug?q=2 见正文")
        assertEquals("活动详情 见正文", postPeekExcerpt(p))
    }

    @Test fun invalidCoverSchemesStayOutOfThePreview() {
        val p = PostItemDto("k", "标题", createdAt = "", coverImage = "file:///private")
        assertNull(postPeekCover(p))
        assertNull(postPeekCover(p.copy(coverImage = "//example.com/leak")))
        assertEquals("https://example.com/a", postPeekCover(p.copy(coverImage = null, displayImage = "https://example.com/a")))
    }
}
