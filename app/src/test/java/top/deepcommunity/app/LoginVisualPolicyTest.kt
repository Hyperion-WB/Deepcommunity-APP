package top.deepcommunity.app

import kotlin.math.pow
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.AppAccent
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.ui.auth.loginLayout

class LoginVisualPolicyTest {
    @Test fun normalPhoneShowsBothProvidersInOneRow() {
        val layout = loginLayout(390f, 760f, 1f)
        assertTrue(layout.providerRow)
        assertFalse(layout.compact)
        assertFalse(layout.stackBrand)
    }

    @Test fun smallSplitOrLargeFontStacksSecondaryActions() {
        val narrow = loginLayout(276f, 565f, 1f)
        assertEquals(14, narrow.edgeDp)
        assertTrue(narrow.stackBrand)
        assertFalse(narrow.providerRow)
        val accessible = loginLayout(360f, 650f, 1.8f)
        assertTrue(accessible.stackBrand)
        assertFalse(accessible.providerRow)
        assertTrue(accessible.compact)
    }

    @Test fun openKeyboardReducesVerticalSpacingWithoutChangingWidthRules() {
        val closed = loginLayout(390f, 710f, 1.1f)
        val open = loginLayout(390f, 310f, 1.1f)
        assertTrue(open.compact)
        assertEquals(closed.providerRow, open.providerRow)
        assertTrue(open.gapDp < closed.gapDp)
        assertTrue(open.paneDp < closed.paneDp)
    }

    @Test fun paletteWashAndTextRemainReadableInBothModes() {
        for (preset in AppThemePreset.entries) for (dark in listOf(false, true)) {
            val t = preset.tones(dark)
            val action = preset.accent.argb(dark)
            val ink = AppAccent.INK.argb(dark)
            val secondary = if (dark) 0xFFD7D7D7 else 0xFF4D4D4D
            val error = if (dark) 0xFFFFB4AD else 0xFF9C211B
            for (surface in listOf(t.background, t.surface, t.elevated, t.glow, t.ambient)) {
                assertTrue("$preset $dark body", contrast(ink, surface) >= 7)
                assertTrue("$preset $dark action", contrast(action, surface) >= 4.5)
                assertTrue("$preset $dark help", contrast(secondary, surface) >= 4.5)
                assertTrue("$preset $dark login error", contrast(error, mix(surface, error, .08)) >= 4.5)
            }
            if (preset != AppThemePreset.CLASSIC) assertTrue(t.glow != t.ambient)
        }
    }

    @Test fun curatedGradientButtonsSupportReadableTextAcrossTheRamp() {
        for (accent in AppAccent.entries.filter { it.isGradient }) for (dark in listOf(false, true)) {
            val base = AppThemePreset.CLASSIC.tones(dark)
            val glyph = base.background // existing Material onPrimary token
            for (count in 0..10) {
                val face = mix(accent.argb(dark), accent.endArgb(dark), count / 10.0)
                assertTrue("$accent $dark at $count", contrast(glyph, mix(base.surface, face, .98)) >= 4.5)
            }
        }
    }

    private fun mix(a: Long, b: Long, amount: Double): Long =
        listOf(0, 8, 16).fold(0xFF000000L) { result, shift ->
            val from = (a shr shift) and 255L
            val to = (b shr shift) and 255L
            result or ((from + (to - from) * amount).roundToInt().toLong() shl shift)
        }

    private fun contrast(a: Long, b: Long): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val component = ((argb shr shift) and 255L) / 255.0
            return if (component <= .04045) component / 12.92 else ((component + .055) / 1.055).pow(2.4)
        }
        return .2126 * channel(16) + .7152 * channel(8) + .0722 * channel(0)
    }
}
