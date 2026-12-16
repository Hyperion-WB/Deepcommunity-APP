package top.deepcommunity.app.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlyphMotionPolicyTest {
    @Test
    fun newAndExistingInstallsDoNotEnableMotionByDefault() {
        assertFalse(GLYPH_MOTION_DEFAULT)
        assertFalse(glyphMotionAllowed(GLYPH_MOTION_DEFAULT, deviceAllowsMotion = true))
    }

    @Test
    fun optInRequiresTheSystemMotionPolicyToAllowIt() {
        assertTrue(glyphMotionAllowed(optedIn = true, deviceAllowsMotion = true))
        assertFalse(glyphMotionAllowed(optedIn = true, deviceAllowsMotion = false))
        assertFalse(glyphMotionAllowed(optedIn = false, deviceAllowsMotion = false))
    }
}
