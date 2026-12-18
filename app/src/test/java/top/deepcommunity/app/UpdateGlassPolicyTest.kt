package top.deepcommunity.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.liquidDialogFaceOpacity
import top.deepcommunity.app.core.update.Release
import top.deepcommunity.app.ui.update.UpdateState
import top.deepcommunity.app.ui.update.UpdateVisualPhase
import top.deepcommunity.app.ui.update.updateVisualPhase

class UpdateGlassPolicyTest {
    private val release = Release("2.1.8", 28_000_000L, "0".repeat(64))

    @Test fun downloadTicksKeepTheSameAnimationKeyUntilVerification() {
        (0..99).forEach {
            assertEquals(UpdateVisualPhase.Downloading, updateVisualPhase(UpdateState.Downloading(release, it)))
        }
        assertEquals(UpdateVisualPhase.Verifying, updateVisualPhase(UpdateState.Downloading(release, 100)))
    }

    @Test fun successErrorAndPermissionHaveDistinctPresentationStates() {
        assertEquals(UpdateVisualPhase.Available, updateVisualPhase(UpdateState.Available(release)))
        assertEquals(UpdateVisualPhase.Current, updateVisualPhase(UpdateState.Current))
        assertEquals(UpdateVisualPhase.Failed, updateVisualPhase(UpdateState.Failed("test", release)))
        assertEquals(UpdateVisualPhase.Permission, updateVisualPhase(UpdateState.Verified(File("test.apk"), true)))
    }

    @Test fun noBlurUsesReadableHighOpacityRatherThanClearUnfilteredBackdrop() {
        listOf(false, true).forEach { dark ->
            val fallback = liquidDialogFaceOpacity(dark, nativeBlur = false)
            val clear = liquidDialogFaceOpacity(dark, nativeBlur = true)
            assertEquals(if (dark) 0.93f else 0.92f, clear, 0.0001f)
            assertTrue(fallback in 0.94f..0.99f)
            assertTrue(clear < fallback)
        }
    }
}
