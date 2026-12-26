package top.deepcommunity.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.ThemeControlGlyph

class ControlGlyphCoverageTest {
    private val root = listOf("src/main/java","app/src/main/java")
        .map(::File).first { it.isDirectory }.resolve("top/deepcommunity/app")
    private fun text(path: String) = root.resolve(path).readText()

    @Test fun realThemeTabsAndMenuUseDedicatedGlyphs() {
        val drawer = text("core/designsystem/component/CommunitySettingsDrawer.kt")
        val chrome = text("ui/home/HomeChrome.kt")
        assertTrue(drawer.contains("themeGlyphs = ThemeControlGlyph.entries"))
        assertTrue(ThemeControlGlyph.entries.map { it.name } == listOf("System", "Sun", "Moon"))
        assertTrue(chrome.contains("SettingsMenuGlyph(settingsOpen"))
    }

    @Test fun matchingIconUsesBothContactAndSelectionState() {
        val tabs = text("core/designsystem/component/GlassTabs.kt")
        assertTrue(tabs.contains("ThemeModeGlyph(themeGlyph, index == selectedIndex, ink, pressure"))
        assertTrue(tabs.contains("selectable(index == selectedIndex, source"))
        assertTrue(tabs.contains("rememberMicroIconPress(source)"))
    }

    @Test fun screenAndDrawerMotionRespectSystemPolicy() {
        val shell = text("ui/main/MainScreen.kt")
        val drawer = text("core/designsystem/component/CommunitySettingsDrawer.kt")
        // Progress 1 now means fully visible and at rest (no alpha or offset animation).
        assertTrue(shell.contains("if (!allowTabMotion) tabEntry.snapTo(1f)"))
        val scene = text("core/designsystem/component/SceneArrival.kt")
        val pager = text("core/designsystem/component/GlassTabs.kt")
        assertTrue(shell.contains("Modifier.sceneArrival(tabEntry.asState(), allowTabMotion"))
        // The common arrival now skips the layer altogether when motion is
        // disabled, instead of using a permanently attached alpha layer.
        assertTrue(scene.contains("if (!enabled || !active) return this"))
        assertTrue(scene.contains("if (!enabled) progress.snapTo(1f)"))
        assertTrue(pager.contains("val motionAllowed = LocalNavigationMotion.current"))
        assertTrue(drawer.contains("if (!motion) EnterTransition.None togetherWith ExitTransition.None"))
    }
}
