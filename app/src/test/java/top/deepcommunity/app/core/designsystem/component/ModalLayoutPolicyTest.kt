package top.deepcommunity.app.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModalLayoutPolicyTest {
    @Test fun fixedResultBodyAdaptsToPhoneTabletAndShortWindow() {
        assertEquals(700.52f, stableSheetBodyDp(844, .83f, 280, 760), .01f)
        assertEquals(760f, stableSheetBodyDp(1200, .83f, 280, 760), 0f)
        assertEquals(180f, stableSheetBodyDp(220, .83f, 280, 760), 0f)
        assertEquals(1f, stableSheetBodyDp(20, .83f, 280, 760), 0f)
        assertTrue(stableSheetBodyDp(600, Float.NaN, 200, 500).isFinite())
        for (height in 100..1800 step 17) {
            val body = stableSheetBodyDp(height, .78f, 240, 660)
            assertTrue(body in 1f..(height - 40).toFloat())
            assertTrue(body <= 660f)
        }
    }

    @Test fun sheetShinePaintsOnlyTheActualReach() {
        assertEquals(0f, sheetGlowBandPx(0f, 92f), 0f)
        assertEquals(0f, sheetGlowBandPx(Float.NaN, 92f), 0f)
        val reach = 276f
        val band = sheetGlowBandPx(1800f, reach)
        assertEquals(reach * .72f + 1f, band, .001f)
        assertTrue(band < 1800f * .12f)
        assertEquals(24f, sheetGlowBandPx(24f, 92f), 0f)
    }

    @Test fun edgeRetentionOutlastsFadeButAlwaysReleases() {
        assertTrue(edgeFeatherMillis(true, entering = true) > edgeFeatherMillis(true, entering = false))
        assertTrue(edgeFeatherReleaseMillis(true) > edgeFeatherMillis(true, entering = false))
        assertTrue(edgeFeatherReleaseMillis(true) < 400L)
        assertEquals(0, edgeFeatherMillis(false, entering = true))
        assertEquals(0L, edgeFeatherReleaseMillis(false))
    }

    @Test fun dialogSettlesBeforeSoftMaterialRevealAndFallbackIsImmediate() {
        assertTrue(dialogEnterMillis(true) >= 280)
        assertTrue(dialogBlurBlendMillis(true, nativeBlur = true) > 0)
        assertEquals(0, dialogBlurBlendMillis(true, nativeBlur = false))
        assertEquals(0, dialogBlurBlendMillis(false, nativeBlur = true))
        assertEquals(0, dialogEnterMillis(false))
    }
}
