package top.deepcommunity.app.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickImageEditorGeometryTest {
    @Test fun coordinatesIgnoreLetterboxingAndClampReverseDrag() {
        val fit = editPhotoFit(Size(300f, 300f), 400, 200)
        assertEquals(Rect(0f, 75f, 300f, 225f), fit)
        assertEquals(QuickImageRect(0f, 0f, .5f, 1f),
            normalizeEditPhotoRect(fit, Offset(150f, 255f), Offset(-15f, 40f)))
    }

    @Test fun zeroAreaDoesNotEnterEditPlan() {
        val fit = editPhotoFit(Size(120f, 100f), 200, 400)
        assertNull(normalizeEditPhotoRect(fit, Offset(65f, 10f), Offset(65f, 40f)))
        assertNull(normalizeEditPhotoRect(Rect.Zero, Offset.Zero, Offset(1f, 1f)))
    }
}
