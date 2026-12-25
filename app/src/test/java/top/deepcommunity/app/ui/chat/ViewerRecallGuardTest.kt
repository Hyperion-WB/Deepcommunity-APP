package top.deepcommunity.app.ui.chat

import org.junit.Assert.*
import org.junit.Test

class ViewerRecallGuardTest {
    @Test fun recalledUnselectedPageInvalidatesFrozenSnapshot() {
        assertTrue(viewerRecallAffectsSnapshot("a", listOf("a", "b"), setOf("b")))
        assertTrue(viewerRecallAffectsSnapshot("a", emptyList(), setOf("a")))
        assertFalse(viewerRecallAffectsSnapshot("a", listOf("a", "b"), setOf("c")))
        assertFalse(viewerRecallAffectsSnapshot("a", listOf("a", "b"), emptySet()))
    }

    @Test fun normalGalleryRefreshDoesNotInvalidateLinkedArtwork() {
        assertFalse(linkedArtistSnapshotInvalidated(true, 7, 7))
        assertTrue(linkedArtistSnapshotInvalidated(true, 7, 8))
        assertFalse(linkedArtistSnapshotInvalidated(false, 7, 8))
    }

    @Test fun recallStateIsBoundedAndDuplicateDoesNotWakeGallery() {
        val initial = ChatUiState()
        val recalled = initial.withViewerRecalls(listOf("b", "b"), refreshGallery = true)
        assertEquals(setOf("b"), recalled.viewerRecallIds)
        assertEquals(1L, recalled.viewerRecallRevision)
        assertEquals(1L, recalled.galleryRevision)
        assertSame(recalled, recalled.withViewerRecalls(listOf("b"), true))
        val many = recalled.withViewerRecalls((1..1100).map { it.toString() }, false)
        assertEquals(1024, many.viewerRecallIds.size)
        assertTrue("1100" in many.viewerRecallIds)
        assertEquals(1L, many.galleryRevision)
    }

    @Test fun onlyExplicitAccessFailureRevokesVerifiedGallery() {
        assertTrue(galleryAccessDenied(401)); assertTrue(galleryAccessDenied(403)); assertTrue(galleryAccessDenied(404))
        assertFalse(galleryAccessDenied(null)); assertFalse(galleryAccessDenied(429)); assertFalse(galleryAccessDenied(502))
    }
}
