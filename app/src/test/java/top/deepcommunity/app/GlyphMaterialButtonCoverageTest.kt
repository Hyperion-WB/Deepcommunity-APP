package top.deepcommunity.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class GlyphMaterialButtonCoverageTest {
    @Test fun standardFeatureButtonsUseTheSharedTraceWrappers() {
        val source = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
        val component = "top.deepcommunity.app.core.designsystem.component"
        val buttons = listOf("Button", "TextButton", "OutlinedButton", "FilledTonalButton")
        val files = source.walkTopDown().filter { it.extension == "kt" }.toList()
        val missing = mutableListOf<String>()
        for (file in files) {
            val kotlin = file.readText()
            // Design-system bases own their own effects; never wrap their buttons twice.
            if ("package ${component}\n" in kotlin) continue
            for (button in buttons) {
                val qualified = Regex("""\bandroidx\.compose\.material3\.$button\b""")
                val bareCall = Regex("""(?<![\w.])$button\s*\(""")
                val alias = "import $component.Glyph$button as $button"
                if (qualified.containsMatchIn(kotlin) ||
                    (bareCall.containsMatchIn(kotlin) && alias !in kotlin)) {
                    missing += "${file.relativeTo(source)}: $button"
                }
            }
        }
        assertEquals(emptyList<String>(), missing)
    }
}
