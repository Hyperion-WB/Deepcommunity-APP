package top.deepcommunity.app.ui.post

import org.junit.Assert.assertEquals
import org.junit.Test

class ArticleCommentComposerFitTest {
    @Test fun fullHeightAllowsSeparateReplyAndLabeledSend() {
        assertEquals(ArticleComposerFit(compact = false, showSendLabel = true), articleComposerFit(360f, 320f, 1f))
    }

    @Test fun imeAndNarrowSplitWindowsKeepReplyAndSendOnSameRail() {
        assertEquals(ArticleComposerFit(compact = true, showSendLabel = false), articleComposerFit(360f, 128f, 1f))
        assertEquals(ArticleComposerFit(compact = true, showSendLabel = false), articleComposerFit(230f, 300f, 1f))
    }

    @Test fun largeTextUsesIconSendAndReservesAnExtraLineBeforeChangingRails() {
        assertEquals(ArticleComposerFit(compact = true, showSendLabel = false), articleComposerFit(360f, 202f, 1.8f))
        assertEquals(ArticleComposerFit(compact = false, showSendLabel = false), articleComposerFit(360f, 300f, 1.8f))
    }
}
