package top.deepcommunity.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class GlyphMaterialButtonCoverageTest {
    @Test fun standardFeatureButtonsShareTheirInputWithGlyphChildren() {
        val source = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
        val component = "top.deepcommunity.app.core.designsystem.component"
        val buttons = listOf("Button", "TextButton", "OutlinedButton", "FilledTonalButton", "IconButton")
        val files = source.walkTopDown().filter { it.extension == "kt" }.toList()
        val missing = mutableListOf<String>()
        for (file in files) {
            val kotlin = file.readText()
            // Design-system bases own their own effects; never wrap their buttons twice.
            if (kotlin.lineSequence().any { it.trim() == "package $component" }) continue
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

    @Test fun buttonFacesDoNotDrawTravelingRails() {
        val source = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
        val legacy = listOf("actionTraceModifier", "glyphTrace(", "withButtonTrace(")
        val matches = source.walkTopDown().filter { it.extension == "kt" }
            .flatMap { file -> legacy.filter { it in file.readText() }.map { file.name + ": " + it } }
            .toList()
        assertEquals(emptyList<String>(), matches)
    }
}
