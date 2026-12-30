package top.deepcommunity.app.ui.parity

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.ui.blessings.*
import top.deepcommunity.app.ui.travel.*

@RunWith(AndroidJUnit4::class)
class LatestNativeParityUiTest {
    @get:Rule val compose = createComposeRule()
    private fun screenshot(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val screen = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(instrumentation.targetContext.filesDir, "$name.png").outputStream().use {
                check(screen.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { screen.recycle() }
    }
    @Test fun nativeTravelOfficeShowsWalletAndAllFivePagesAtSmallWidth() {
        val city = TravelCity("beijing","北京","来信","胡同","糖葫芦","邮票","兔子","近郊","故事")
        val state = TravelOfficeState(1, 100, 800, 80, mapOf(city.id to city), mapOf(city.id to ""), mapOf("meal" to 20))
        compose.setContent { DeepCommunityTheme {
            Box(Modifier.width(320.dp)) {
                TravelOfficeContent(TravelUi(office = state), 100, {}, {}, {}, { _, _, _ -> }, {}, {}, {})
            }
        } }
        compose.onNodeWithText("D小妹旅行邮局").assertIsDisplayed()
        compose.onNodeWithText("菜园金币 800 · 已寄 0 封信").assertIsDisplayed()
        compose.onNodeWithText("出发").assertIsDisplayed().performClick()
        compose.onNodeWithText("行程准备 · 北京").assertIsDisplayed()
        compose.onNodeWithText("确认行程").assertExists()
        screenshot("parity-travel")
    }
    @Test fun weddingBannerQuickOpenAndDismissAreIndependentNativeControls() {
        var open = 0; var quick = 0; var close = 0
        val row = BlessingEvent("event","喜结良缘","百年好合","wedding",
            "2026-12-30T00:00:00Z","2026-12-31T00:00:00Z", active = true, revision = 1, quickWishes = listOf("新婚快乐"))
        compose.setContent { DeepCommunityTheme {
            Box(Modifier.width(320.dp)) {
                BlessingBannerContent(row, emptyList(), false, { open++ }, {}, { close++ }, { quick++ })
            }
        } }
        compose.onNodeWithText("喜结良缘").assertIsDisplayed()
        screenshot("parity-blessing")
        compose.onNodeWithText("送祝福").assertIsDisplayed().performClick()
        compose.onNodeWithText("一键祝福").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("关闭本次横幅").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, open); assertEquals(1, quick); assertEquals(1, close) }
    }
}
