package top.deepcommunity.app.ui.travel

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme

@RunWith(AndroidJUnit4::class)
class TravelPassportUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun passportEntrySearchesAndExplicitlySavesReturnCardThenChoosesCompanion() {
        val city = TravelCity("beijing", "北京", "借一片荷叶", "故宫", "豌豆黄", "书签", "小熊猫", "城市", second = "长城上的书签")
        val state = TravelOfficeState(1, 100, 800, 80,
            mapOf(city.id to city), mapOf(city.id to ""), mapOf("meal" to 20),
            stamps = mapOf(city.id to TravelStamp(2, second = true, marks = listOf("夏 · 日间"))),
            bonds = mapOf("小熊猫" to 3))
        var downloaded: String? = null
        var action: TravelAction? = null
        compose.setContent { DeepCommunityTheme {
            Box(Modifier.width(320.dp)) {
                TravelOfficeContent(TravelUi(office = state), 100, {}, {}, { action = it }, { _, _, _ -> }, {}, {}, {},
                    downloadOriginal = { downloaded = it })
            }
        } }
        compose.onNodeWithText("图鉴").assertIsDisplayed().performClick()
        compose.onNodeWithText("旅行护照 · 初次启程").assertIsDisplayed()
        compose.onNodeWithText("2 / 2 张明信片 · 双卡城市重游解锁第二幅").assertExists()
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(instrumentation.targetContext.filesDir, "travel-passport.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bitmap.recycle() }
        val list = compose.onNodeWithTag("travel-office-list")
        list.performScrollToNode(hasContentDescription("搜索城市、地标、旅伴、卡名"))
        compose.onNodeWithContentDescription("搜索城市、地标、旅伴、卡名").performTextInput("长城")
        compose.onNodeWithContentDescription("搜索城市、地标、旅伴、卡名").performImeAction()
        list.performScrollToNode(hasText("下载重游卡原图"))
        compose.onNodeWithText("下载重游卡原图").performClick()
        compose.runOnIdle { assertEquals("beijing-return", downloaded) }
        compose.onNodeWithText("出发").performClick()
        list.performScrollToNode(hasText("小熊猫", substring = false))
        compose.onNodeWithText("小熊猫", substring = false).performClick()
        list.performScrollToNode(hasText("确认行程"))
        compose.onNodeWithText("确认行程").performClick()
        compose.onNodeWithText("开始旅行").performClick()
        compose.runOnIdle {
            assertEquals("go", action?.op)
            assertEquals("小熊猫", action?.companion)
        }

    }
}
