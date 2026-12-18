package top.deepcommunity.app

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.AppAccent
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.core.common.ThemePresetFamily
import top.deepcommunity.app.core.common.PresetGlowInk
import top.deepcommunity.app.core.common.themePresets
import top.deepcommunity.app.core.common.effectiveAccent
import top.deepcommunity.app.core.common.presetGalleryColumns
import top.deepcommunity.app.core.designsystem.theme.ThemeAppearance
import top.deepcommunity.app.core.designsystem.theme.ThemeChangeDecision
import top.deepcommunity.app.core.designsystem.theme.themeChangeDecision

class GlobalThemePresetTest {
    @Test fun legacyInstallKeepsItsSwatchAndAllThemesUseNeutralReadingSurfaces() {
        assertEquals(AppThemePreset.CLASSIC, AppThemePreset.fromKey(null))
        assertEquals(AppThemePreset.CLASSIC, AppThemePreset.fromKey("not-a-real-preset"))
        assertEquals(AppAccent.OLIVE, effectiveAccent(AppThemePreset.CLASSIC, AppAccent.OLIVE))
        val presets = AppThemePreset.entries
        val legacy = listOf("classic", "tidepool", "moss", "lavender", "oat", "rosewood")
        assertEquals(legacy, themePresets(ThemePresetFamily.CLASSIC).map { it.key })
        assertEquals(presets.size, presets.map { it.key }.toSet().size)
        assertEquals(presets.toSet(), ThemePresetFamily.entries.flatMap { themePresets(it) }.toSet())
        assertEquals(5, themePresets(ThemePresetFamily.CLEAR).size)
        assertEquals(4, themePresets(ThemePresetFamily.SEASONAL).size)
        assertEquals(3, themePresets(ThemePresetFamily.FESTIVE).size)
        for (dark in listOf(false, true)) {
            assertEquals(1, presets.map { it.tones(dark) }.toSet().size)
            val t = AppThemePreset.CLASSIC.tones(dark)
            for (tone in listOf(t.background, t.surface, t.elevated, t.glow, t.ambient)) {
                assertEquals(tone shr 16 and 255, tone shr 8 and 255)
                assertEquals(tone shr 8 and 255, tone and 255)
            }
        }
        for (preset in presets) assertEquals(preset, AppThemePreset.fromKey(preset.key))
        assertEquals(AppAccent.PINE, effectiveAccent(AppThemePreset.MOSS, AppAccent.OLIVE))
    }

    @Test fun allDayAndNightPresetsRetainReadableBodyTextAndAccentControls() {
        for (p in AppThemePreset.entries) for (dark in listOf(false, true)) {
            val t = p.tones(dark)
            val ink = AppAccent.INK.argb(dark)
            val helper = if (dark) 0xFFD7D7D7 else 0xFF4D4D4D
            val action = p.accent.argb(dark)
            for (surface in listOf(t.background, t.surface, t.elevated, t.glow)) {
                assertTrue("$p dark=$dark body", contrast(ink, surface) >= 7.0)
                assertTrue("$p dark=$dark secondary", contrast(helper, surface) >= 4.5)
                assertTrue("$p dark=$dark accent", contrast(action, surface) >= 4.5)
            }
            assertTrue(contrast(action, if (dark) t.background else t.surface) >= 4.5)
        }
    }

    @Test fun presetColorLivesInLocalizedControlGlowButNotTextOrReadingSurfaces() {
        assertEquals(0xFFB4D400L, AppThemePreset.SPROUT.interactionGlow(false, AppAccent.OLIVE))
        assertEquals(null, AppThemePreset.CLASSIC.interactionGlow(false, AppAccent.INK))
        assertEquals(AppAccent.OCEAN.argb(true),
            AppThemePreset.CLASSIC.interactionGlow(false, AppAccent.OCEAN))
        for (p in AppThemePreset.entries) for (dark in listOf(false, true)) {
            if (p == AppThemePreset.CLASSIC) continue
            val glow = checkNotNull(p.interactionGlow(dark, p.accent))
            assertTrue("$p dark=$dark swatch ink", contrast(PresetGlowInk, glow) >= 7.0)
            assertTrue("$p glow separate from reading surface", glow != p.tones(dark).surface)
        }
    }

    @Test fun sameModePaletteChangeStillUsesTheFrameBlend() {
        val initial = ThemeAppearance(false, AppThemePreset.CLASSIC, AppAccent.INK)
        val next = ThemeAppearance(false, AppThemePreset.MOSS, AppAccent.PINE)
        assertEquals(ThemeChangeDecision.CaptureThenCommit, themeChangeDecision(initial, next, true))
        assertEquals(ThemeChangeDecision.FinishFade, themeChangeDecision(next, next.copy(), true))
        assertEquals(ThemeChangeDecision.Snap, themeChangeDecision(next, initial, false))
    }

    @Test fun galleryAdaptsToNarrowScreensAndLargeText() {
        assertEquals(2, presetGalleryColumns(320f, 1f))
        assertEquals(1, presetGalleryColumns(275f, 1f))
        assertEquals(1, presetGalleryColumns(425f, 1.35f))
    }

    private fun contrast(a: Long, b: Long): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }
    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val x = ((argb shr shift) and 255L) / 255.0
            return if (x <= .04045) x / 12.92 else ((x + .055) / 1.055).pow(2.4)
        }
        return .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
    }
}
