package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.*
import org.junit.Test

class ImageViewerGesturePolicyTest {
    @Test fun zoomedPanWinsOverDismissAndPaging() {
        assertEquals(1, viewerGestureMode(2.5f, 100f, 3f, true))
        assertEquals(1, viewerGestureMode(1.5f, 5f, 100f, true))
        assertEquals(2, viewerGestureMode(1f, 8f, 100f, true))
        assertEquals(3, viewerGestureMode(1f, -100f, 8f, true))
        assertEquals(-1, viewerGestureMode(1f, -100f, 8f, false))
        assertEquals(-1, viewerGestureMode(1f, 3f, -100f, true))
    }

    @Test fun swipeNeedsDistanceOrIntentionalFling() {
        assertFalse(viewerDragCommits(20f, 2000f, 1000f, 112f, 900f))
        assertFalse(viewerDragCommits(120f, -2000f, 1000f, 112f, 900f))
        assertTrue(viewerDragCommits(180f, 0f, 1000f, 112f, 900f))
        assertTrue(viewerDragCommits(40f, 1000f, 1000f, 112f, 900f))
        assertFalse(viewerDragCommits(40f, -1000f, 1000f, 112f, 900f))
        assertFalse(viewerDragCommits(100f, 1000f, 0f, 112f, 900f))
    }

    @Test fun focalZoomAndFitConstrainPanToVisibleImage() {
        val view = ViewerSize(400f, 800f)
        val picture = ViewerSize(800f, 400f)
        assertEquals(ViewerSize(400f, 200f), fitViewerImage(view, picture))
        val zoom = viewerFocalPan(ViewerPoint(0f, 0f), ViewerPoint(120f, 10f), ViewerPoint(0f, 0f), 2.5f)
        assertEquals(ViewerPoint(-180f, 0f), restrictViewerPan(zoom, view, picture, 2.5f))
        assertEquals(ViewerPoint(0f, 0f), restrictViewerPan(zoom, view, picture, 1f))
    }
}
