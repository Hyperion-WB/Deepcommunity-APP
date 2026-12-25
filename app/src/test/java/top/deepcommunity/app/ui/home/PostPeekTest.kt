package top.deepcommunity.app.ui.home

import org.junit.Assert.assertEquals
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import top.deepcommunity.app.data.model.PostItemDto

class PostPeekTest {
    @Test fun measurementGateNeverShowsAFlashBeforeAnchoring() {
        val source = Rect(80f, 65f, 360f, 210f)
        assertEquals(0f, postPeekLiftPose(source, null, .6f, true).alpha, 0f)
        assertEquals(0f, postPeekLiftPose(source, Rect.Zero, .8f, true).alpha, 0f)
        assertFalse(peekGeometryReady(Rect(0f, Float.NaN, 30f, 50f)))
        assertTrue(peekGeometryReady(Rect(36f, 240f, 394f, 455f)))
    }

    @Test fun uniformLiftAndExitShareMeasuredSourceAndDestination() {
        val source = Rect(80f, 65f, 360f, 210f)
        val panel = Rect(30f, 270f, 390f, 520f)
        val start = postPeekLiftPose(source, panel, 0f, true)
        assertEquals(.69f, start.scale, .0001f)
        assertEquals(10f, start.x, .001f)
        assertEquals(-257.5f, start.y, .001f)
        assertEquals(0f, start.alpha, 0f)
        val mid = postPeekLiftPose(source, panel, .4f, true, dragPx = 20f)
        assertTrue(mid.alpha in 0.3f..0.4f)
        assertEquals(start.y * .6f + 20f, mid.y, .01f)
        val end = postPeekLiftPose(source, panel, 1f, true)
        assertEquals(1f, end.scale, 0f)
        assertEquals(0f, end.x, 0f)
        assertEquals(0f, end.y, 0f)
        assertEquals(1f, end.alpha, 0f)
        var previous = 0f
        for (sample in 0..50) {
            val next = postPeekLiftPose(source, panel, sample / 50f, true).alpha
            assertTrue(next >= previous)
            previous = next
        }
    }

    @Test fun reducedMotionAndMissingSourceStayLegibleAndStable() {
        val panel = Rect(30f, 270f, 390f, 520f)
        val reduced = postPeekLiftPose(null, panel, 1f, false, dragPx = 12f)
        assertEquals(PostPeekLiftPose(1f, 0f, 12f, 1f), reduced)
        val fallback = postPeekLiftPose(null, panel, 0f, true, fallbackTravelPx = 16f)
        assertEquals(.94f, fallback.scale, .001f)
        assertEquals(16f, fallback.y, .001f)
        assertEquals(0f, fallback.alpha, 0f)
    }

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
