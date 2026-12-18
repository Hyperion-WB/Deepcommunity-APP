package top.deepcommunity.app.ui.post

import org.junit.Assert.assertEquals
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.ArticleBlock
import top.deepcommunity.app.core.designsystem.component.ArticleContent
import top.deepcommunity.app.core.designsystem.component.ArticleRun

class ArticleDiscussionLayoutTest {
    private fun paragraph(text: String) = ArticleBlock(ArticleContent.Paragraph(listOf(ArticleRun(text))))
    @Test fun shortPostKeepsNaturalDiscussionUnderBody() {
        assertEquals(ArticleDiscussionLayout.Inline, articleDiscussionLayout(listOf(paragraph("两句更新。"))))
        assertEquals(ArticleDiscussionLayout.Inline, articleDiscussionLayout(emptyList()))
    }

    @Test fun genuinelyLongTextAndCodeUseTheDrawer() {
        assertEquals(ArticleDiscussionLayout.Drawer, articleDiscussionLayout(listOf(paragraph("更多正文".repeat(220)))))
        assertEquals(ArticleDiscussionLayout.Drawer, articleDiscussionLayout(listOf(
            ArticleBlock(ArticleContent.Code("println(1)\n".repeat(22), "kt"))
        )))
    }

    @Test fun decisionCountsHeavyMediaButNotAnIdenticalGalleryReferenceTwice() {
        val u = "https://example.com/cover.webp"
        val pic = ArticleBlock(ArticleContent.Picture(u, "", null))
        assertEquals(ArticleDiscussionLayout.Inline, articleDiscussionLayout(listOf(pic,pic,pic),listOf(u)))
        assertEquals(ArticleDiscussionLayout.Drawer, articleDiscussionLayout(listOf(pic,pic,pic,pic)))
    }

    @Test fun largerTypeUsesAConservativeReadingBudget() {
        val p = listOf(paragraph("正文".repeat(180)))
        assertEquals(ArticleDiscussionLayout.Inline, articleDiscussionLayout(p))
        assertEquals(ArticleDiscussionLayout.Drawer, articleDiscussionLayout(p, fontScale = 1.75f))
        assertEquals(ArticleDiscussionLayout.Inline, articleDiscussionLayout(p, fontScale = Float.NaN))
    }
}
