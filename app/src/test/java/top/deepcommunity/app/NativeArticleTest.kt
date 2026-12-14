package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.ArticleContent
import top.deepcommunity.app.core.designsystem.component.ArticleParser
import top.deepcommunity.app.core.designsystem.component.ArticleStyle

class NativeArticleTest {
    private fun content(source: String) = ArticleParser.parse(source).map { it.content }
    private fun paragraphs(source: String) = content(source).filterIsInstance<ArticleContent.Paragraph>()
    private fun ArticleContent.Paragraph.text() = runs.joinToString("") { it.text }

    @Test fun plainDoesNotInterpretMarkdownTagsOrEntities() {
        val source = "# 标题\n\n**标记** <b>原文</b> &amp; /uploads/a.png"
        val p = ArticleParser.parse(source, "<b>不同内容</b>", "plain").single().content as ArticleContent.Paragraph
        assertEquals(source, p.text())
        assertEquals(ArticleStyle(), p.runs.single().style)
    }

    @Test fun originalRichMarkdownWinsAndNestedTypographySurvives() {
        val source = """## <span class="wb-typography-align-center"><span class="wb-typography-size-24"><span class="wb-typography-font-serif"><span class="wb-typography-color-blue">**标题**</span></span></span></span>

<span class="wb-typography-underline-wavy"><span style="color: #00aa55"><span style="background-color: #ffefaf">*注解*</span></span></span> ~~旧版~~
<u>第二行</u>"""
        val rows = ArticleParser.parse(source, "旧文本", "markdown").map { it.content as ArticleContent.Paragraph }
        assertEquals(2, rows[0].heading)
        assertEquals("center", rows.first().align)
        assertEquals("标题", rows.first().text())
        assertEquals(ArticleStyle(size = 24, font = "serif", foreground = "blue", bold = true), rows[0].runs.single().style)
        assertEquals("注解 旧版\n第二行", rows[1].text())
        assertEquals(ArticleStyle(italic = true, foreground = "#00aa55", highlight = "#ffefaf", underline = "wavy"),
            rows[1].runs.first().style)
        assertTrue(rows[1].runs.first { it.text == "旧版" }.style.strike)
        assertEquals("straight", rows[1].runs.last().style.underline)
    }

    @Test fun mixedHtmlFallbackRetainsBothSidesOfEveryImageAndLinks() {
        val html = """<p>甲<img src="/uploads/1.jpg" alt="图一">乙<a href="/p/123"><img src="https://example.org/2.png"></a><b>丙</b></p>"""
        val rows = ArticleParser.parse("", html).map { it.content }
        assertEquals(listOf("甲", "乙", "丙"), rows.filterIsInstance<ArticleContent.Paragraph>().map { it.text() })
        assertEquals(ArticleContent.Picture("https://deepcommunity.top/uploads/1.jpg", "图一", null), rows[1])
        assertEquals(ArticleContent.Picture("https://example.org/2.png", "配图", "https://deepcommunity.top/p/123"), rows[3])
        assertTrue((rows.last() as ArticleContent.Paragraph).runs.single().style.bold)
    }

    @Test fun escapedAndFencedMarkupRemainsLiteral() {
        val rows = content("&lt;span&gt;\n\n`**不加粗**`\n\n```html\n  <em>示例</em> &amp;\n```")
        assertEquals("<span>", (rows[0] as ArticleContent.Paragraph).text())
        val code = (rows[1] as ArticleContent.Paragraph).runs.single()
        assertEquals("**不加粗**", code.text)
        assertTrue(code.style.code && !code.style.bold)
        assertEquals(ArticleContent.Code("  <em>示例</em> &amp;", "html"), rows[2])
    }

    @Test fun nativeQuoteNestedListAndTable() {
        val rows = ArticleParser.parse("> 说明\n>\n> 3. 第三\n>    - 子项\n> 4. 第四\n\n名称 | 值\n--- | ---\n**版本** | 2.0")
        assertEquals(listOf(null, "3.", "•", "4."), rows.take(4).map { it.marker })
        assertEquals(listOf(0,1,2,1), rows.take(4).map { it.listDepth })
        assertTrue(rows.take(4).all { it.quoteDepth == 1 })
        val table = rows.map { it.content }.filterIsInstance<ArticleContent.TableRow>()
        assertTrue(table.first().header)
        assertTrue(table.last().cells.first().single().style.bold)
        assertEquals("2.0", table.last().cells.last().single().text)
    }

    @Test fun referenceLinksAndImagesWithParenthesesAndQuery() {
        val rows = content("前 ![风景](/uploads/a(1).png) 后 [**查看**][ref]\n\n[ref]: /p/abc?a=1&b=2\n\n/uploads/b.webp?v=7")
        val run = (rows[2] as ArticleContent.Paragraph).runs.last()
        assertTrue(run.style.bold)
        assertEquals("https://deepcommunity.top/p/abc?a=1&b=2", run.style.link)
        assertEquals("https://deepcommunity.top/uploads/a(1).png", (rows[1] as ArticleContent.Picture).url)
        assertEquals("https://deepcommunity.top/uploads/b.webp?v=7", (rows[3] as ArticleContent.Picture).url)
    }

    @Test fun onlyWebDestinationsAndSupportedStylesSurvive() {
        for (value in listOf("javascript:noop", "file:///sample", "content://sample", "data:,sample",
            "intent:sample", "//sample.com", "https://name@example.org", "https://exam\nple.org")) {
            assertNull(value, ArticleParser.webUrl(value))
        }
        val html = """<p><span style="color: #abc; background: url(x)" onclick="ignored">正文</span><a href="file:///sample">说明</a><img src="content://sample" alt="图片"></p><script>omit</script><iframe>omit</iframe>"""
        val p = ArticleParser.parse(null, html).single().content as ArticleContent.Paragraph
        assertEquals("正文说明图片", p.text())
        assertTrue(p.runs.all { it.style == ArticleStyle() })
    }

    @Test fun authorLineBreaksAndOneLineChaptersStayReadable() {
        assertEquals("甲\n乙\n丙", paragraphs("甲  \n乙\n丙").single().text())
        val singleLine = "开" + "🌿".repeat(35000)
        val rows = paragraphs("**$singleLine**")
        assertTrue(rows.all { it.runs.single().style.bold && it.text().length <= 4096 })
        assertEquals(singleLine, rows.joinToString("") { it.text() })
    }

    @Test fun chapterNearServiceLimitKeepsItsTail() {
        val body = "在春日的河边，有一座小屋。".repeat(9)
        val chapter = (1..1450).joinToString("\n\n") { "**第${it}段** $body" }
        assertTrue(chapter.length in 175000..200000)
        val paragraphs = paragraphs(chapter)
        assertEquals(1450, paragraphs.size)
        assertEquals("第1450段 $body", paragraphs.last().text())
    }
}
