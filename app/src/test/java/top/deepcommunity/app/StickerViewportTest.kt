package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.stickers.StickerViewportBounds
import top.deepcommunity.app.ui.stickers.stickerViewportBounds

class StickerViewportTest {
    @Test fun gridStartsAfterMeasuredOfficialOrPersonalToolbar() {
        assertEquals(StickerViewportBounds(44, 49, 261), stickerViewportBounds(310, 44, 5))
        assertEquals(StickerViewportBounds(59, 64, 246), stickerViewportBounds(310, 59, 5))
    }

    @Test fun sameViewportSupportsNoPackToolbarAndVeryTallFonts() {
        assertEquals(StickerViewportBounds(0, 0, 335), stickerViewportBounds(335, 0, 5))
        assertEquals(StickerViewportBounds(80, 80, 0), stickerViewportBounds(80, 117, 5))
        assertEquals(StickerViewportBounds(70, 73, 0), stickerViewportBounds(73, 70, 5))
    }

    @Test fun resizingKeepsToolbarAndGridDisjoint() {
        for (window in listOf(0, 55, 87, 180, 323, 454, 620)) {
            for (tools in listOf(0, 41, 48, 54, 80)) {
                val bounds = stickerViewportBounds(window, tools, 5)
                assertTrue(bounds.gridTop >= bounds.toolHeight)
                assertTrue(bounds.gridHeight >= 0)
                assertEquals(window, bounds.gridTop + bounds.gridHeight)
            }
        }
    }
}
