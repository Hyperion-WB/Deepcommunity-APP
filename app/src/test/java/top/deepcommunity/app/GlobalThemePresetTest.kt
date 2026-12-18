package top.deepcommunity.app

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.AppAccent
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.core.common.ThemePresetFamily
import top.deepcommunity.app.core.common.PresetOutgoingInk
import top.deepcommunity.app.core.common.themePresets
import top.deepcommunity.app.core.common.effectiveAccent
import top.deepcommunity.app.core.common.presetGalleryColumns
import top.deepcommunity.app.core.designsystem.theme.ThemeAppearance
import top.deepcommunity.app.core.designsystem.theme.ThemeChangeDecision
import top.deepcommunity.app.core.designsystem.theme.themeChangeDecision

class GlobalThemePresetTest {
    @Test fun legacyInstallKeepsItsSwatchAndEachPresetHasStableSeparateSurfaceTones() {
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
            assertEquals(presets.size, presets.map { it.tones(dark).background }.toSet().size)
            assertEquals(presets.size, presets.map { it.tones(dark).surface }.toSet().size)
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

    @Test fun vividChatFillIsSeparateFromInkAndLegacyPresetsAreUnchanged() {
        assertEquals(0xFFB4D400L, AppThemePreset.SPROUT.tones(false).outgoingBubble)
        for (p in AppThemePreset.entries) for (dark in listOf(false, true)) {
            val tones = p.tones(dark)
            val bubble = tones.outgoingBubble
            if (p.family == ThemePresetFamily.CLASSIC) {
                assertEquals(null, bubble)
            } else {
                checkNotNull(bubble)
                assertTrue("$p dark=$dark bubble text", contrast(PresetOutgoingInk, bubble) >= 7.0)
                assertTrue("$p bubble/ink separated", bubble != p.accent.argb(dark))
            }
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
