package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.chat.galleryImagePath
import top.deepcommunity.app.ui.chat.galleryThumbnail

class GroupGalleryTest {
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
