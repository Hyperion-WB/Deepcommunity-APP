package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.post.ArticleGlassFace
import top.deepcommunity.app.ui.post.articleTapPeak

class ArticleGlassResponseTest {
    @Test fun pressureSpreadsWidthAndCompressesHeightThenReturnsExactly() {
        for (face in ArticleGlassFace.entries) {
            assertEquals(1f, face.scaleX(0f), .0001f)
            assertEquals(1f, face.scaleY(0f), .0001f)
            assertEquals(0f, face.offsetDp(0f), .0001f)
            assertTrue(face.scaleX(1f) > 1f)
            assertTrue(face.scaleY(1f) < 1f)
            assertTrue(face.scaleY(-.13f) > 1f)
        }
    }

    @Test fun largeEditorUsesLessStretchAndOvershootIsBounded() {
        val rail = ArticleGlassFace.Rail
        val editor = ArticleGlassFace.Editor
        assertTrue(editor.scaleY(1f) > rail.scaleY(1f))
        assertEquals(rail.scaleY(-.25f), rail.scaleY(-10f), .0001f)
        assertEquals(editor.scaleX(1f), editor.scaleX(10f), .0001f)
        assertTrue(rail.scaleY(-.25f) <= 1.021f)
    }

    @Test fun shortValidTapLandsButDragOrLongPressDoesNotRetrigger() {
        assertEquals(.66f, articleTapPeak(0f, true) ?: -1f, .0001f)
        assertNull(articleTapPeak(.7f, true))
        assertNull(articleTapPeak(.15f, false))
        assertNull(articleTapPeak(.9f, false))
    }
}
