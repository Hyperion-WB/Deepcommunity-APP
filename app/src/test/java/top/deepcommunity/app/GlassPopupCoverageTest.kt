package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.liquidDialogFaceOpacity
import java.io.File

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
            // Even native blur needs a stable base over high-contrast page content.
            assertTrue(blurredFace >= .88f)
            assertTrue(blurredFace < opaqueFallback)
        }
    }
}
