package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.*
import org.junit.Test

class ViewerWindowTest {
    @Test fun twoNeighborsAtMostAndNeverCurrent() {
        assertEquals(listOf(2, 0), viewerNeighbors(1, 4))
        assertEquals(listOf(1), viewerNeighbors(0, 4))
        assertEquals(listOf(2), viewerNeighbors(3, 4))
        assertTrue(viewerNeighbors(0, 1).isEmpty())
        assertTrue(viewerNeighbors(-1, 2).isEmpty())
    }

    @Test fun onlySafeFirstPartyStaticPhotosMayBePrefetched() {
        assertEquals("https://deepcommunity.top/uploads/2026/abc.jpg", viewerPrefetchSource("/uploads/2026/abc.jpg"))
        for (url in listOf("https://example.org/uploads/a.jpg", "/uploads/a.gif",
            "/uploads/stickers/a.png", "/uploads/../secret.png", "/uploads/a.webp?token=private"))
            assertNull(viewerPrefetchSource(url))
    }
}
