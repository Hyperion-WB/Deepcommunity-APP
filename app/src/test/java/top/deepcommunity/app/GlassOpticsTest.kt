package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.dockSceneOpacity
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.designsystem.component.glassOpticProfile
import top.deepcommunity.app.core.designsystem.component.glassSceneProfile

class GlassOpticsTest {
    @Test fun raisedFacesStayTranslucentAndSheetsRetainReadableBacking() {
        for (dark in listOf(false, true)) {
            val tool = glassOpticProfile(GlassPlane.Tool, dark)
            val dock = glassOpticProfile(GlassPlane.Dock, dark)
            val composer = glassOpticProfile(GlassPlane.Composer, dark)
            val sheet = glassOpticProfile(GlassPlane.Sheet, dark)
            assertTrue(tool.bodyOpacity in .58f.. .72f)
            assertTrue(dock.bodyOpacity in tool.bodyOpacity.. .82f)
            assertTrue(composer.bodyOpacity > dock.bodyOpacity)
            assertTrue(sheet.bodyOpacity > composer.bodyOpacity)
            assertTrue(sheet.bodyOpacity < 1f)
            for (plane in GlassPlane.entries) {
                val material = glassOpticProfile(plane, dark)
                assertTrue(material.keyLight in 0f..1f)
                assertTrue(material.rimLight in 0f..1f)
                assertTrue(material.shadowLobe in 0f..1f)
            }
        }
    }

    @Test fun dockBlendDependsOnlyOnRendererAndCannotReplaceItsShell() {
        assertEquals(0f, dockSceneOpacity(30), .0001f)
        assertEquals(.30f, dockSceneOpacity(31), .0001f)
        assertEquals(.30f, dockSceneOpacity(32), .0001f)
        for (sdk in 33..36) assertEquals(.63f, dockSceneOpacity(sdk), .0001f)
        assertTrue(glassSceneProfile(true).contrast * dockSceneOpacity(33) > .18f)
        assertTrue(glassSceneProfile(false).contrast * dockSceneOpacity(33) > .18f)
    }

    @Test fun centerToneDoesNotFollowBrightOrDarkBackgroundAllTheWay() {
        val night = glassSceneProfile(true)
        val day = glassSceneProfile(false)
        // Backdrop's colorControls maps a black/white channel through
        // contrast around its centre, then shifts brightness. Bright photos
        // must not turn the dock into the opposite theme.
        val maxNight = .5f + night.contrast * .5f + night.brightness
        val minDay = .5f - day.contrast * .5f + day.brightness
        assertTrue(maxNight < .36f)
        assertTrue(minDay > .78f)
        assertTrue(night.saturation < .50f && day.saturation < .50f)
    }
}
