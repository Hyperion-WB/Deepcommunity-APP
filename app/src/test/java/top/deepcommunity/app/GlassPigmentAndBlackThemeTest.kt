package top.deepcommunity.app

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.core.designsystem.component.GlassPigment
import top.deepcommunity.app.core.designsystem.component.glassPigmentAlpha

class GlassPigmentAndBlackThemeTest {
    @Test fun darknessDoesNotCollapseCardOrElevatedSeparation() {
        for (preset in AppThemePreset.entries) {
            val tones = preset.tones(dark = true)
            assertTrue((tones.background and 255L) <= 8L)
            assertTrue((tones.surface and 255L) >= (tones.background and 255L) + 9L)
            assertTrue((tones.elevated and 255L) >= (tones.surface and 255L) + 14L)
            for (surface in listOf(tones.background, tones.surface, tones.elevated)) {
                assertTrue(contrast(0xFFD7D7D7L, surface) >= 7.0)
            }
        }
    }

    @Test fun themedControlsPaintAnActualButNotOpaqueSurface() {
        for (dim in listOf(false, true)) {
            val rest = glassPigmentAlpha(GlassPigment.Rest, dim)
            val selected = glassPigmentAlpha(GlassPigment.Selected, dim)
            assertTrue(rest >= .16f && selected > rest && selected <= .35f)
            assertTrue(glassPigmentAlpha(GlassPigment.Prominent, dim) < selected)
            assertEquals(0f, glassPigmentAlpha(GlassPigment.Selected, dim, Float.NaN), 0f)
            assertEquals(selected, glassPigmentAlpha(GlassPigment.Selected, dim, 10f), 0f)
        }
    }

    private fun contrast(a: Long, b: Long): Double {
        fun lum(color: Long): Double {
            fun c(shift: Int): Double {
                val v = ((color shr shift) and 255L) / 255.0
                return if (v <= .04045) v / 12.92 else ((v + .055) / 1.055).pow(2.4)
            }
            return c(16) * .2126 + c(8) * .7152 + c(0) * .0722
        }
        val x = lum(a); val y = lum(b)
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }
}
