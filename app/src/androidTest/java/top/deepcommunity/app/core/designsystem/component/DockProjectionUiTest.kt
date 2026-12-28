package top.deepcommunity.app.core.designsystem.component

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.ui.chat.GroupActionChip
import top.deepcommunity.app.ui.chat.GroupControl
import top.deepcommunity.app.ui.chat.groupComposerIconOnly

class DockProjectionUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun leftSampleFollowsScrollAndExpandDoesNotNavigate() {
        val shifted = mutableStateOf(false)
        val mask = mutableStateOf(false)
        var navigations = 0
        var sampling = false
        compose.setContent {
            DeepCommunityTheme {
                val scene = rememberDockBackdrop()
                val visibility = rememberDockVisibility(MainTab.HOME)
                androidx.compose.runtime.SideEffect { sampling = scene != null }
                Box(Modifier.fillMaxSize().testTag("window")) {
                    Box(Modifier.matchParentSize().nestedScroll(visibility).dockSource(scene)
                        .background(Color(0xff344456)).drawBehind {
                            val x = if (shifted.value) size.width - 96.dp.toPx() else 0f
                            drawRect(Color(0xffff8235), Offset(x, 0f), Size(96.dp.toPx(), size.height))
                        }.verticalScroll(rememberScrollState())) {
                        Spacer(Modifier.fillMaxWidth().height(2600.dp))
                    }
                    // Block direct transmission. Only the sampled layer can now
                    // respond to the stripe moving away from the left edge.
                    if (mask.value) Box(Modifier.matchParentSize().background(Color.Gray))
                    DockVisibilityFrame(visibility, Modifier.align(Alignment.BottomCenter)) {
                        GlassFloatingNavigationBar(MainTab.HOME, visibility, { navigations++ }, backdrop = scene)
                    }
                }
            }
        }
        val window = compose.onNodeWithTag("window")
        fun capture(name: String): Bitmap {
            compose.waitForIdle()
            val bitmap = window.captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
            InstrumentationRegistry.getInstrumentation().targetContext.openFileOutput("$name.png", 0).use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            return bitmap
        }
        capture("expanded")
        compose.runOnIdle { assertTrue("GPU sampling unavailable", sampling) }
        window.performTouchInput { swipeUp() }
        capture("collapsed")
        val ball = compose.onNodeWithContentDescription("首页")
        ball.assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp)
        val bounds = ball.fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.left < bounds.width)
        compose.runOnIdle { mask.value = true }
        val before = capture("stripe-left")
        compose.runOnIdle { shifted.value = true }
        val after = capture("stripe-right")
        var changed = 0
        for (dx in -16..16) for (dy in -16..16) {
            val x = bounds.center.x.toInt() + dx
            val y = bounds.center.y.toInt() + dy
            val delta = android.graphics.Color.red(before.getPixel(x, y)) - android.graphics.Color.red(after.getPixel(x, y))
            if (delta > 8) changed++
        }
        assertTrue("left stripe changed only $changed pixels", changed > 150)
        assertEquals(bounds, ball.fetchSemanticsNode().boundsInRoot)
        ball.performClick()
        compose.waitForIdle()
        compose.onNodeWithText("会话").assertHasClickAction()
        compose.runOnIdle { assertEquals(0, navigations) }
    }

    @Test fun referenceUsesSiblingHeightAndBlocksBusyTaps() {
        var taps = 0
        val busy = mutableStateOf(false)
        compose.setContent {
            DeepCommunityTheme {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                    val labels = !groupComposerIconOnly(maxWidth.value,
                        androidx.compose.ui.platform.LocalDensity.current.fontScale, false, true)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        GroupActionChip(GroupControl.Calendar, "签到", labels) {}
                        GroupActionChip(GroupControl.Dice, "掷骰子", labels) {}
                        GroupActionChip(GroupControl.Reference, "以图生图", labels, busy.value) { taps++ }
                    }
                }
            }
        }
        fun chip(text: String) = compose.onNode(hasContentDescription(text) or hasText(text))
        val reference = chip("以图生图")
        reference.assertHeightIsAtLeast(44.dp).assertIsEnabled()
        val bounds = reference.fetchSemanticsNode().boundsInRoot
        for (label in listOf("签到", "掷骰子")) {
            val other = chip(label).fetchSemanticsNode().boundsInRoot
            assertEquals(other.height, bounds.height, 1f)
            assertEquals(other.center.y, bounds.center.y, 1f)
        }
        reference.performClick()
        compose.runOnIdle { busy.value = true }
        reference.assertIsNotEnabled().performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, taps) }
    }
}
