package top.deepcommunity.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.stickers.compactStickerTabs

class StickerTabLayoutTest {
    @Test fun retainsFullLabelsAtTypicalWidthsAndCompactsForLargeFonts() {
        assertFalse(compactStickerTabs(280f, 1f))
        assertTrue(compactStickerTabs(224f, 1f))
        assertTrue(compactStickerTabs(280f, 1.4f))
    }
}
