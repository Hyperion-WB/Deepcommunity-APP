package top.deepcommunity.app.ui.auth

import kotlin.math.pow
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.core.common.DockSample
import top.deepcommunity.app.core.common.dockSceneOpacity

class LoginOpticsPolicyTest {
    private fun budget(
        sdk: Int = 33, available: Boolean = true, settled: Boolean = true,
        provider: Boolean = true, qr: Boolean = true, enabled: Boolean = true
    ) = loginOpticsBudget(sdk, available, settled, provider, qr, enabled)

    @Test fun hardwareSupportAllowsOnePrimaryOneAlternateAndTheEmblem() {
        val result = budget()
        assertTrue(result.primary)
        assertTrue(result.emblem)
        assertTrue(result.alternateSampled)
        assertEquals(LoginAlternativeLens.WebsiteQr, result.alternate)
        assertEquals(3, result.sampleCount)
        assertEquals(LoginAlternativeLens.FirstProvider, budget(qr = false).alternate)
        assertEquals(2, budget(qr = false, provider = false).sampleCount)
    }

    @Test fun imEOrScrollingAndHardwareFallbackKeepTheSameStaticSelectedShell() {
        for (closed in listOf(budget(sdk = 32), budget(available = false), budget(settled = false))) {
            assertEquals(LoginAlternativeLens.WebsiteQr, closed.alternate)
            assertEquals(0, closed.sampleCount)
            assertFalse(closed.alternateSampled)
        }
        assertEquals(2, budget(enabled = false).sampleCount)
        assertEquals(LoginAlternativeLens.WebsiteQr, budget(enabled = false).alternate)
    }

    @Test fun filterBudgetStaysSmallerThanAnEntireActionOrFormAtHighDpi() {
        for (factor in 1..5) {
            val sampled = DockSample.fit(LoginLensWidthDp * factor, LoginLensHeightDp * factor)
            assertTrue(sampled.width <= 360 && sampled.height <= 72)
        }
        assertTrue(LoginLensHeightDp < 48)
    }

    @Test fun aPureBlackOrWhiteSampleDoesNotEraseLoginTextContrast() {
        for (preset in AppThemePreset.entries) for (dark in listOf(false, true)) {
            val surface = preset.tones(dark).surface
            val primary = mix(surface, preset.accent.argb(dark), if (dark) .15 else .10)
            val extreme = if (dark) 0xFFFFFFFFL else 0xFF000000L
            val ink = if (dark) 0xFFFAFAFAL else 0xFF171717L
            val afterLens = mix(primary, extreme, (dockSceneOpacity(33, dark) * LoginLensBlend).toDouble())
            val readable = mix(afterLens, primary, loginReadabilityVeil(dark).toDouble())
            assertTrue("$preset dark=$dark", contrast(ink, readable) >= 4.5)
        }
    }

    private fun mix(a: Long, b: Long, alpha: Double) =
        listOf(0, 8, 16).fold(0xFF000000L) { result, shift ->
            val from = (a shr shift) and 255
            val to = (b shr shift) and 255
            result or ((from + (to - from) * alpha).roundToInt().toLong() shl shift)
        }

    private fun contrast(a: Long, b: Long): Double {
        fun lum(argb: Long): Double {
            fun rgb(shift: Int): Double {
                val x = ((argb shr shift) and 255) / 255.0
                return if (x <= .04045) x / 12.92 else ((x + .055) / 1.055).pow(2.4)
            }
            return .2126 * rgb(16) + .7152 * rgb(8) + .0722 * rgb(0)
        }
        val x = lum(a)
        val y = lum(b)
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }
}
