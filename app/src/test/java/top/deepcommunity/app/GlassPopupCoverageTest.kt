package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.liquidDialogFaceOpacity
import java.io.File
import kotlin.math.pow

class GlassPopupCoverageTest {
    @Test
    fun noStockAppDialogsOrDirectFeatureDropdowns() {
        val source = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
        val files = source.walkTopDown().filter { it.extension == "kt" }.toList()
        val alert = Regex("""(?<![\w])AlertDialog\s*\(""")
        val menu = Regex("""(?<![\w])DropdownMenu\s*\(""")
        val sheet = Regex("""(?<![\w])ModalBottomSheet\s*\(""")
        assertEquals(emptyList<String>(), files.filter { alert.containsMatchIn(it.readText()) }.map { it.name })
        assertEquals(listOf("GlassContextMenu.kt"), files.filter { menu.containsMatchIn(it.readText()) }.map { it.name })
        assertEquals(listOf("GlassChrome.kt"), files.filter { sheet.containsMatchIn(it.readText()) }.map { it.name })
    }

    @Test
    fun unavailableSystemBlurKeepsSupportingBackgroundBelowText() {
        for (dark in listOf(false, true)) {
            val opaqueFallback = liquidDialogFaceOpacity(dark, nativeBlur = false)
            val blurredFace = liquidDialogFaceOpacity(dark, nativeBlur = true)
            assertTrue(opaqueFallback >= .96f)
            // Verify actual worst-case supporting ink. An opacity constant by
            // itself did not test legibility and hid most supported native blur.
            fun lum(v: Double): Double = if (v <= .04045) v / 12.92 else ((v + .055) / 1.055).pow(2.4)
            val body = (if (dark) 37.0 else 249.0) / 255.0
            val background = body * blurredFace + (if (dark) 1.0 else 0.0) * (1 - blurredFace)
            val ink = (if (dark) 179.0 else 77.0) / 255.0
            val contrast = (maxOf(lum(background), lum(ink)) + .05) / (minOf(lum(background), lum(ink)) + .05)
            assertTrue("native dialog contrast dark=$dark: $contrast", contrast >= 4.5)
            assertTrue(opaqueFallback - blurredFace >= .10f)
        }
    }
}
