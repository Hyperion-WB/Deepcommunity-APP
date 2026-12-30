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

    @Test fun viewerKeepsArtistPageButNeverGrantsCacheThroughOrdinaryNeighborsOrDuplicate() {
        val chat = ViewerMedia("/uploads/chat.webp", "chat", cacheAllowed = true)
        val artist = ViewerMedia("/uploads/artist.webp", "artist", cacheAllowed = false)
        val pages = viewerMediaSnapshot(listOf(chat, artist, artist.copy(cacheAllowed = true)),
            artist.url, artist.locateId, allowed = false)
        assertEquals(listOf("chat", "artist"), pages.map { it.locateId })
        assertTrue(pages[0].cacheAllowed)
        assertFalse(pages[1].cacheAllowed)
        assertFalse(viewerMediaSnapshot(emptyList(), artist.url, artist.locateId, false).single().cacheAllowed)
        assertFalse(viewerMediaSnapshot(listOf(chat), chat.url, chat.locateId, false).single().cacheAllowed)
    }
}
