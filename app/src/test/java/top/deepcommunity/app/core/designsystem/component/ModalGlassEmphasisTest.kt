package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertTrue
import org.junit.Test

class ModalGlassEmphasisTest {
    @Test
    fun onlyReadingPanelsUseDenserTintWithNativeBlur() {
        for (dark in listOf(false, true)) {
            val standard = liquidDialogFaceOpacity(dark, nativeBlur = true)
            val reading = liquidDialogFaceOpacity(dark, nativeBlur = true, emphasis = ModalGlassEmphasis.Reading)
            assertTrue(standard <= .80f)
            assertTrue(reading >= .92f && reading < 1f)
            assertTrue(reading > standard)
        }
    }

    @Test
    fun readingPanelsStayLegibleWhenLauncherDisablesSystemBlur() {
        for (dark in listOf(false, true)) {
            val fallback = liquidDialogFaceOpacity(dark, nativeBlur = false, emphasis = ModalGlassEmphasis.Reading)
            val withBlur = liquidDialogFaceOpacity(dark, nativeBlur = true, emphasis = ModalGlassEmphasis.Reading)
            assertTrue(fallback >= .97f && fallback < 1f)
            assertTrue(fallback > withBlur)
        }
    }
}
