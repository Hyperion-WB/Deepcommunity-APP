package top.deepcommunity.app

import android.content.res.Configuration
import android.view.WindowManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowInsetsPolicyTest {
    @Test fun preAndroid11UsesShortEdgeCutoutsAndNewerAndroidUsesAllEdges() {
        for (api in 28..29) {
            assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES, supportedCutoutMode(api))
        }
        for (api in listOf(30, 34, 35, 36)) {
            assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS, supportedCutoutMode(api))
        }
    }

    @Test fun landscapeDelegatesHorizontalSafetyToNavigation() {
        assertTrue(navigationOwnsHorizontalInsets(Configuration.ORIENTATION_LANDSCAPE))
    }

    @Test fun portraitAndUndefinedRetainActivityCutoutProtection() {
        assertFalse(navigationOwnsHorizontalInsets(Configuration.ORIENTATION_PORTRAIT))
        assertFalse(navigationOwnsHorizontalInsets(Configuration.ORIENTATION_UNDEFINED))
    }
}
