package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertTrue
import org.junit.Test

class ModalGlassEmphasisTest {
    @Test
    fun dialogGlassStaysReadableWithoutBecomingOpaqueWithNativeBlur() {
        for (dark in listOf(false, true)) {
            val standard = liquidDialogFaceOpacity(dark, nativeBlur = true)
            val reading = liquidDialogFaceOpacity(dark, nativeBlur = true, emphasis = ModalGlassEmphasis.Reading)
            assertTrue(standard in 0.88f..0.90f)
            assertTrue(reading >= .955f && reading < 1f)
            assertTrue(reading > standard)
        }
    }

    @Test
    fun readingPanelsStayLegibleWhenLauncherDisablesSystemBlur() {
        for (dark in listOf(false, true)) {
            val fallback = liquidDialogFaceOpacity(dark, nativeBlur = false, emphasis = ModalGlassEmphasis.Reading)
            val withBlur = liquidDialogFaceOpacity(dark, nativeBlur = true, emphasis = ModalGlassEmphasis.Reading)
            assertTrue(fallback >= .985f && fallback < 1f)
            assertTrue(fallback > withBlur)
        }
    }

    @Test
    fun denserReadingSheetsNeverChangeStandardOrReduceExistingOpacity() {
        for (dark in listOf(false, true)) {
            val base = if (dark) .93f else .95f
            assertTrue(sheetFaceOpacity(dark, base, ModalGlassEmphasis.Standard) == base)
            val reading = sheetFaceOpacity(dark, base, ModalGlassEmphasis.Reading)
            assertTrue(reading >= .985f && reading < 1f)
            assertTrue(sheetFaceOpacity(dark, .995f, ModalGlassEmphasis.Reading) == .995f)
        }
    }
}
