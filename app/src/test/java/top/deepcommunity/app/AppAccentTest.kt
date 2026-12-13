package top.deepcommunity.app

import kotlin.math.pow
import kotlin.math.roundToLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.AppAccent

class AppAccentTest {
    @Test fun oldInstallsKeepInkAndKeysRoundTripWithoutDependingOnOrder() {
        assertEquals(AppAccent.INK, AppAccent.fromKey(null))
        assertEquals(AppAccent.INK, AppAccent.fromKey("retired"))
        assertEquals(AppAccent.PINE, AppAccent.fromKey("pine"))
        for (accent in AppAccent.entries) {
            assertEquals(accent, AppAccent.fromKey(accent.key))
        }
    }

    @Test fun actionLabelsAndIconsStayReadableInBothAppearances() {
        for (dark in listOf(false, true)) {
            // Buttons use the page background as onPrimary. Check elevated cards,
            // tinted selection chips and representative neutral glass as well.
            val page = if (dark) 0xFF0D0D0D else 0xFFF3F3F3
            val surface = if (dark) 0xFF1B1B1B else 0xFFFFFFFF
            val elevated = if (dark) 0xFF2B2B2B else 0xFFE7E7E7
            val glass = if (dark) 0xFF4D4D4D else 0xFFD8D8D8
            for (accent in AppAccent.entries) {
                val ink = accent.argb(dark)
                assertEquals(255L, ink shr 24)
                val chip = blend(surface, ink, if (dark) 0.16 else 0.10)
                val label = blend(elevated, ink, 0.12)
                for (background in listOf(page, surface, elevated, glass, chip, label)) {
                    val fg = luminance(ink)
                    val bg = luminance(background)
                    val ratio = (maxOf(fg, bg) + 0.05) / (minOf(fg, bg) + 0.05)
                    assertTrue("$accent on ${background.toString(16)}: $ratio", ratio >= 4.5)
                }
            }
        }
    }

    private fun blend(base: Long, ink: Long, alpha: Double): Long {
        fun channel(shift: Int): Long {
            val from = (base shr shift) and 255L
            val to = (ink shr shift) and 255L
            return (from + (to - from) * alpha).roundToLong() shl shift
        }
        return 0xFF000000 or channel(16) or channel(8) or channel(0)
    }

    private fun luminance(rgb: Long): Double {
        fun linear(shift: Int): Double {
            val c = ((rgb shr shift) and 255L) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
    }
}
