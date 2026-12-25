package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.chat.galleryImagePath
import top.deepcommunity.app.ui.chat.galleryThumbnail
import top.deepcommunity.app.ui.chat.galleryLocalDate
import top.deepcommunity.app.ui.chat.GalleryFilter
import java.time.ZoneId

class GroupGalleryTest {
    @Test fun filtersValidateAndDisplayLocalClock() {
        assertNull(GalleryFilter().validation())
        assertNull(GalleryFilter("甲","2026-12-01","2026-12-31").validation())
        assertNotNull(GalleryFilter(from="2026-02-30").validation())
        assertNotNull(GalleryFilter(from="2026-12-31",until="2026-12-01").validation())
        assertNotNull(GalleryFilter(author="a".repeat(65)).validation())
        assertEquals("2026-12-25 07:00",galleryLocalDate("2026-12-24T23:00:00Z",ZoneId.of("Asia/Shanghai")))
        assertEquals("2026-12-24 15:00",galleryLocalDate("2026-12-24T23:00:00Z",ZoneId.of("America/Los_Angeles")))
        assertEquals("时间未知",galleryLocalDate("invalid"))
    }

    @Test fun onlyFirstPartyPhotos() {
        assertEquals("/uploads/2026/12/a.webp", galleryImagePath("/uploads/2026/12/a.webp"))
        assertEquals("/uploads/a.gif", galleryImagePath("/uploads/a.gif"))
        listOf("https://evil.example/uploads/a.png", "/uploads/stickers/a.webp", "/uploads/../a.png",
            "//evil.example/a.png", "/uploads/a.svg", "/uploads/a.png?token=private", "/uploads/%2e%2e/a.png").forEach {
            assertNull(it, galleryImagePath(it))
        }
        assertTrue(galleryThumbnail("/uploads/a.webp").contains("w=320"))
        assertTrue(galleryThumbnail("/uploads/a.webp").contains("%2Fuploads%2Fa.webp"))
    }
}
