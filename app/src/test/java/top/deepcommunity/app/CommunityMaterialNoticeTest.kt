package top.deepcommunity.app

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.AppAccent
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.core.common.communityMaterial
import top.deepcommunity.app.core.common.effectiveAccent
import top.deepcommunity.app.core.common.mixMaterialTones
import top.deepcommunity.app.ui.toolbox.noticeTimesInline

class CommunityMaterialNoticeTest {
    @Test fun legacyMaterialStaysNeutralWithSavedAccent() {
        for (dark in listOf(false, true)) {
            val material = communityMaterial(AppThemePreset.CLASSIC, dark)
            for (tone in listOf(material.keyLight, material.reflectedLight, material.base,
                material.floor, material.face, material.elevated)) {
                assertEquals(tone shr 16 and 255, tone shr 8 and 255)
                assertEquals(tone shr 8 and 255, tone and 255)
            }
            for (accent in AppAccent.entries) {
                assertEquals(accent, effectiveAccent(AppThemePreset.CLASSIC, accent))
                assertTrue("$accent dark=$dark", contrast(accent.argb(dark), material.face) >= 4.5)
            }
        }
    }

    @Test fun sixPalettesKeepReadableTextAcrossCanvasAndNoticeGlassHighlight() {
        for (preset in AppThemePreset.entries) for (dark in listOf(false, true)) {
            val material = communityMaterial(preset, dark)
            val neutral = if (dark) 0xFF252527 else 0xFFF9F9FA
            val opacity = if (dark) .66f else .58f
            val maxWhite = if (dark) .16f else .37f
            val ink = AppAccent.INK.argb(dark)
            val helper = if (dark) 0xFFD7D7D7 else 0xFF4D4D4D
            val lowerInk = if (dark) 0xFFB3B3B3 else 0xFF606060
            val accent = preset.accent.argb(dark)
            if (preset != AppThemePreset.CLASSIC) assertTrue(material.keyLight != material.reflectedLight)
            val canvas = listOf(material.keyLight, material.reflectedLight, material.base, material.floor, material.elevated)
            for (back in canvas) {
                // Both endpoints bound neutral-to-tinted glass without assuming Compose's color interpolation.
                for (body in listOf(neutral, material.face)) {
                    val centre = mixMaterialTones(back, body, opacity)
                    val rim = mixMaterialTones(centre, 0xFFFFFFFF, maxWhite)
                    for (surface in listOf(back, centre, rim)) {
                        assertTrue("$preset dark=$dark body", contrast(ink, surface) >= 7)
                        assertTrue("$preset dark=$dark description", contrast(helper, surface) >= 4.5)
                        assertTrue("$preset dark=$dark action", contrast(accent, surface) >= 4.5)
                    }
                }
                assertTrue("$preset dark=$dark canvas hint", contrast(lowerInk, back) >= 4.5)
            }
        }
    }

    @Test fun adaptiveQuietTimeTargetsStackAtNarrowWidthsOrLargerFonts() {
        assertTrue(noticeTimesInline(300f, 1.15f))
        assertTrue(noticeTimesInline(480f, 2f))
        assertFalse(noticeTimesInline(224f, 1f))
        assertFalse(noticeTimesInline(300f, 1.4f))
        assertFalse(noticeTimesInline(340f, 2f))
        assertFalse(noticeTimesInline(Float.NaN, 1f))
        assertFalse(noticeTimesInline(300f, Float.POSITIVE_INFINITY))
    }

    private fun contrast(a: Long, b: Long): Double {
        val first = luminance(a)
        val second = luminance(b)
        return (maxOf(first, second) + .05) / (minOf(first, second) + .05)
    }

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 255L) / 255.0
            return if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4)
        }
        return .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
    }
}
