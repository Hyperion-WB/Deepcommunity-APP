package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaViewerActionPolicyTest {
    @Test fun heldPressOnlyOpensSingleMenuWithoutChangingGalleryOrStickers() {
        val closed = MediaViewerActions()
        assertNull(closed.select(MediaViewerChoice.SaveToGallery, true).effect)
        assertNull(closed.select(MediaViewerChoice.AddToMyStickers, true).effect)
        val opened = closed.open()
        assertTrue(opened.showMenu)
        assertFalse(opened.saving)
        assertEquals(opened, opened.open())
    }

    @Test fun saveConsumesSingleExplicitChoiceAndLocksOutRepeat() {
        val action = MediaViewerActions().open().select(MediaViewerChoice.SaveToGallery, true)
        assertEquals(MediaViewerChoice.SaveToGallery, action.effect)
        assertTrue(action.state.saving)
        assertFalse(action.state.showMenu)
        assertEquals(action.state, action.state.open())
        assertNull(action.state.select(MediaViewerChoice.SaveToGallery, true).effect)
    }

    @Test fun cancelAndBackOnlyCloseTheMenu() {
        val opened = MediaViewerActions().open()
        val cancel = opened.select(MediaViewerChoice.Cancel, true)
        assertNull(cancel.effect)
        assertEquals(MediaViewerActions(), cancel.state)
        assertEquals(cancel.state, opened.dismiss())
    }

    @Test fun stickerOptionRequiresEligibilityAndIsConsumedOnce() {
        val opened = MediaViewerActions().open()
        val denied = opened.select(MediaViewerChoice.AddToMyStickers, false)
        assertNull(denied.effect)
        assertEquals(opened, denied.state)
        val add = opened.select(MediaViewerChoice.AddToMyStickers, true)
        assertEquals(MediaViewerChoice.AddToMyStickers, add.effect)
        assertFalse(add.state.showMenu)
        assertNull(add.state.select(MediaViewerChoice.AddToMyStickers, true).effect)
    }

    @Test fun longPressTargetsImageNotLetterboxAndAccountsForZoomAndPan() {
        val portrait = ViewerSize(400f, 800f)
        val landscapeImage = ViewerSize(640f, 320f)
        val centered = ViewerPoint(0f, 0f)
        assertFalse(isOnViewerMedia(ViewerPoint(200f, 270f), portrait, landscapeImage, centered, 1f))
        assertTrue(isOnViewerMedia(ViewerPoint(200f, 390f), portrait, landscapeImage, centered, 1f))
        assertTrue(isOnViewerMedia(ViewerPoint(200f, 270f), portrait, landscapeImage, ViewerPoint(0f, -30f), 1.5f))
        assertFalse(isOnViewerMedia(ViewerPoint(200f, 390f), portrait, ViewerSize(0f, 0f), centered, 1f))
    }
}
