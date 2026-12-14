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
        val legacy = listOf(AppAccent.INK, AppAccent.OCEAN, AppAccent.PINE,
            AppAccent.IRIS, AppAccent.ROSE, AppAccent.AMBER)
        assertEquals(legacy, listOf("ink", "ocean", "pine", "iris", "rose", "amber").map {
            AppAccent.fromKey(it)
        })
        assertTrue(legacy.none { it.isGradient })
        for (accent in AppAccent.entries) {
            assertEquals(accent, AppAccent.fromKey(accent.key))
        }
    }

    @Test fun gradientsHaveTwoDistinctStopsInBothModesAndSolidsStaySolid() {
        assertTrue(AppAccent.entries.any { it.isGradient })
        assertEquals(AppAccent.entries.size, AppAccent.entries.distinctBy { it.title }.size)
        for (dark in listOf(false, true)) {
            for (accent in AppAccent.entries) {
                val start = accent.argb(dark)
                val end = accent.endArgb(dark)
                assertEquals(255L, start shr 24)
                assertEquals(255L, end shr 24)
                assertEquals(accent.isGradient, start != end)
            }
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
                val start = accent.argb(dark)
                val end = accent.endArgb(dark)
                val backgrounds = listOf(page, surface, elevated, glass) + setOf(start, end).flatMap {
                    listOf(blend(surface, it, if (dark) 0.16 else 0.10), blend(elevated, it, 0.12))
                }
                // Two legible endpoints alone need not imply a legible middle.
                val samples = if (accent.isGradient) 0..100 else 0..0
                for (step in samples) {
                    val fg = luminance(blend(start, end, step / 100.0))
                    for (background in backgrounds) {
                        val bg = luminance(background)
                        val ratio = (maxOf(fg, bg) + 0.05) / (minOf(fg, bg) + 0.05)
                        assertTrue("$accent at $step% on ${background.toString(16)}: $ratio", ratio >= 4.5)
                    }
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
