package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageViewerGeometryTest {
    @Test fun tallPhotoCannotPanHorizontallyUntilItFillsTheViewport() {
        val view = ViewerSize(400f, 800f)
        val image = ViewerSize(240f, 1800f)
        val limited = restrictViewerPan(ViewerPoint(800f, 800f), view, image, 2f)
        assertEquals(0f, limited.x, .001f)
        assertEquals(400f, limited.y, .001f)
    }

    @Test fun landscapePhotoOnlyMovesOnOverflowingAxis() {
        val view = ViewerSize(400f, 800f)
        val image = ViewerSize(1600f, 800f)
        assertEquals(ViewerSize(400f, 200f), fitViewerImage(view, image))
        assertEquals(ViewerPoint(300f, 0f), restrictViewerPan(ViewerPoint(400f, -50f), view, image, 2.5f))
        assertEquals(ViewerPoint(0f, 0f), restrictViewerPan(ViewerPoint(23f, -42f), view, image, 1f))
    }

    @Test fun zoomKeepsTheChosenImagePointUnderTheMovingGestureCenter() {
        val pan = viewerFocalPan(ViewerPoint(20f, -5f), ViewerPoint(100f, -30f), ViewerPoint(8f, 4f), 2f)
        assertEquals(ViewerPoint(-52f, 24f), pan)
    }
}
