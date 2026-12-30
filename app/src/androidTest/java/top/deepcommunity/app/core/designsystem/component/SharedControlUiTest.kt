package top.deepcommunity.app.core.designsystem.component

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.onAllNodesWithTag

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.core.designsystem.theme.LocalGlyphMotionEnabled

/** Exercise the real shared entry points, not synthetic pointer handlers. */
@RunWith(AndroidJUnit4::class)
class SharedControlUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun configureDisplay() {
        val rotation = InstrumentationRegistry.getArguments().getString("feedbackRotation")?.toIntOrNull() ?: 0
        if (rotation == 0) return
        compose.runOnUiThread {
            compose.activity.requestedOrientation = if (rotation == 1) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        }
        compose.waitUntil(20_000) {
            compose.activity.window.decorView.display?.rotation == rotation &&
                compose.activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        }
    }

    private fun awaitControl(tag: String) {
        // Rotation can briefly recreate the host before its Compose root is attached.
        // Require the real target to exist before preserving its exact measured bounds.
        compose.waitUntil(15_000) {
            runCatching { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1 }.getOrDefault(false)
        }
    }

    @Test fun materialAndGlassKeepSemanticsAndDoNotDoubleDispatchWhenGlyphSettingChanges() {
        configureDisplay()
        val glyphs = mutableStateOf(false)
        val locked = mutableStateOf(false)
        var actions = 0
        var icons = 0
        compose.setContent {
            DeepCommunityTheme {
                CompositionLocalProvider(LocalGlyphMotionEnabled provides glyphs.value) {
                    Column {
                        GlyphButton(onClick = { actions++ }, modifier = Modifier.width(180.dp).testTag("action"),
                            enabled = !locked.value) { Text("保存") }
                        Row {
                            GlyphFilledTonalButton(onClick = { actions++ }, modifier = Modifier.testTag("tonal"),
                                enabled = !locked.value) { Text("继续") }
                            GlyphOutlinedButton(onClick = { actions++ }, modifier = Modifier.testTag("outlined"),
                                enabled = !locked.value) { Text("取消") }
                            GlyphIconButton(onClick = { icons++ }, modifier = Modifier.testTag("icon"), enabled = !locked.value) {
                                GlyphIcon(Icons.Default.Close, "关闭")
                            }
                        }
                    }
                }
            }
        }
        awaitControl("action")
        val primary = compose.onNodeWithTag("action")
        val icon = compose.onNodeWithTag("icon")
        primary.assertHasClickAction().assertIsEnabled()
        icon.assertHasClickAction().assertIsEnabled()
        val before = primary.fetchSemanticsNode().boundsInRoot
        val tonal = compose.onNodeWithTag("tonal").assertHeightIsEqualTo(48.dp)
        val outlined = compose.onNodeWithTag("outlined").assertHeightIsEqualTo(48.dp)
        assertEquals(tonal.fetchSemanticsNode().boundsInRoot.height, outlined.fetchSemanticsNode().boundsInRoot.height)
        tonal.performTouchInput { click() }
        outlined.performTouchInput { click() }
        repeat(2) { primary.performTouchInput { click() } }
        icon.performTouchInput { click() }
        compose.runOnIdle { glyphs.value = true }
        repeat(2) { primary.performTouchInput { click() } }
        icon.performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(6, actions)
            assertEquals(2, icons)
            locked.value = true
        }
        primary.assertIsNotEnabled().performTouchInput { click() }
        icon.assertIsNotEnabled().performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(6, actions)
            assertEquals(2, icons)
        }
        assertEquals(before, primary.fetchSemanticsNode().boundsInRoot)
    }

    @Test fun loadingButtonPreservesItsMeasuredLabelAndDisablesNewActions() {
        configureDisplay()
        val busy = mutableStateOf(false)
        var calls = 0
        compose.setContent {
            DeepCommunityTheme {
                DeepButton(text = "确认并保存全部设置", onClick = { calls++ },
                    modifier = Modifier.width(142.dp).testTag("submit"), isLoading = busy.value)
            }
        }
        awaitControl("submit")
        val button = compose.onNodeWithTag("submit")
        val before = button.fetchSemanticsNode().boundsInRoot
        button.performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(1, calls)
            busy.value = true
        }
        compose.waitForIdle()
        button.assertIsNotEnabled().performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, calls) }
        assertEquals(before, button.fetchSemanticsNode().boundsInRoot)
    }
}
