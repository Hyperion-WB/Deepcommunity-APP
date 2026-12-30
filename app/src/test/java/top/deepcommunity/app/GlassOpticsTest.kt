package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.dockSceneOpacity
import top.deepcommunity.app.core.designsystem.component.GlassPlane
import top.deepcommunity.app.core.common.DockSample
import top.deepcommunity.app.core.designsystem.component.glassLensProfile
import top.deepcommunity.app.core.designsystem.component.glassBackingOpacity
import top.deepcommunity.app.core.designsystem.component.glassReadabilityOpacity
import kotlin.math.pow
import top.deepcommunity.app.core.designsystem.component.glassOpticProfile
import top.deepcommunity.app.core.designsystem.component.glassSceneProfile
import top.deepcommunity.app.core.designsystem.component.glassToolFilmOpacity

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
        for (sdk in 33..36) assertEquals(.69f, dockSceneOpacity(sdk), .0001f)
        assertTrue(glassSceneProfile(true).contrast * dockSceneOpacity(33) > .24f)
        assertTrue(glassSceneProfile(false).contrast * dockSceneOpacity(33, dark = false) >= .41f)
        assertEquals(.83f, dockSceneOpacity(33, dark = false), .0001f)
        assertEquals(.37f, dockSceneOpacity(31, dark = false), .0001f)
        assertEquals(0f, dockSceneOpacity(30, dark = false), .0001f)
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
        val maxDay = .5f + day.contrast * .5f + day.brightness
        assertTrue(minDay in .52f.. .53f)
        assertTrue(maxDay <= 1.026f)
        assertTrue(day.saturation > night.saturation)
        assertEquals(.60f, night.saturation, .0001f)
    }

    @Test fun agslSamplingRemainsSmallSharperAndThemeIndependent() {
        for ((w,h) in listOf(360 to 64, 1080 to 168, 1760 to 320, 4000 to 1250)) {
            val low = DockSample.fit(w,h)
            val detailed = DockSample.fit(w,h, detailed = true)
            assertTrue(detailed.width >= low.width && detailed.height >= low.height)
            assertTrue(detailed.width <= 480 && detailed.height <= 96)
            assertTrue(detailed.width * detailed.height <= 46_080)
        }
        val dark = glassLensProfile(true)
        val light = glassLensProfile(false)
        assertEquals(27f, dark.offsetDp, .0001f)
        assertTrue(light.offsetDp > dark.offsetDp && light.offsetDp <= 32f)
        assertTrue(light.shoulderDp > dark.shoulderDp)
        assertTrue(light.fallbackBlurDp < dark.fallbackBlurDp)
    }

    @Test fun realSampleRetainsDayContrastWithoutWhiteoutAndHintStaysReadable() {
        fun luminance(v: Double) = if (v <= .04045) v / 12.92 else ((v + .055) / 1.055).pow(2.4)
        fun contrast(ink: Double, background: Double) = (luminance(background) + .05) / (luminance(ink) + .05)
        val film = glassSceneProfile(false)
        for (plane in listOf(GlassPlane.Dock, GlassPlane.Composer, GlassPlane.Search, GlassPlane.Segments)) {
            val body = when (plane) {
                GlassPlane.Search -> 244.0 / 255
                GlassPlane.Segments -> 222.0 / 255
                else -> 249.0 / 255
            }
            val backing = body * glassBackingOpacity(plane, dark = false, hasBackdrop = true)
            val sample = (.5 - film.contrast * .5 + film.brightness).coerceIn(0.0, 1.0)
            val composite = backing + (sample - backing) * dockSceneOpacity(33, dark = false)
            // Actual glyph center is still dark-on-light against a fully black source;
            // only input/search add a local veil for muted placeholder ink.
            assertTrue("$plane center contrast", contrast(23.0/255, composite) >= 4.5)
            val veil = glassReadabilityOpacity(plane, dark = false, sampled = true)
            if (plane == GlassPlane.Dock) assertEquals(0f, veil, .0001f)
            else assertTrue("$plane placeholder contrast", contrast(77.0/255,
                composite + (1 - composite) * veil) >= 4.5)
            assertEquals(0f, glassReadabilityOpacity(plane, dark = true, sampled = true), .0001f)
            assertEquals(0f, glassReadabilityOpacity(plane, dark = false, sampled = false), .0001f)
        }
    }

    @Test fun compactLensPreservesRealDetailAndToolVeilNoLongerHidesScene() {
        val ball = DockSample.fit(56, 56, detailed = true)
        assertTrue(ball.width >= 44 && ball.height >= 44)
        // At xxxhdpi these remain constrained, not a full page render buffer.
        val highDpiBall = DockSample.fit(224, 224, detailed = true)
        assertTrue(highDpiBall.width <= 96 && highDpiBall.height <= 96)
        val lightTransmission = glassSceneProfile(false).contrast * dockSceneOpacity(33, false) *
            (1f - glassToolFilmOpacity(false, prominent = false))
        val darkTransmission = glassSceneProfile(true).contrast * dockSceneOpacity(33, true) *
            (1f - glassToolFilmOpacity(true, prominent = false))
        // Previous fixed toolbar response: .46*.74*.57=.194 and .31*.63*.52=.102.
        assertTrue(lightTransmission >= .32f)
        assertTrue(darkTransmission >= .18f)
        assertTrue(glassToolFilmOpacity(false, prominent = true) >= .70f)
        assertTrue(glassToolFilmOpacity(true, prominent = true) >= .75f)
    }

}
