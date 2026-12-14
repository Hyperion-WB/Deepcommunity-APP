package top.deepcommunity.app

import org.junit.Assert.assertTrue
import org.junit.Test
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

    @Test fun centerToneDoesNotFollowBrightOrDarkBackgroundAllTheWay() {
        val night = glassSceneProfile(true)
        val day = glassSceneProfile(false)
        // Conservative sRGB envelopes for the shader centre. Even a fully
        // saturated backdrop cannot turn the centre into the opposite theme.
        val maxNight = night.base + night.brightening * .49f + .085f * .32f
        val minDay = day.base - day.darkening * .49f - .085f * .32f
        assertTrue(maxNight < .28f)
        assertTrue(minDay > .80f)
        assertTrue(night.dispersion < .50f && day.dispersion < .50f)
    }
}
