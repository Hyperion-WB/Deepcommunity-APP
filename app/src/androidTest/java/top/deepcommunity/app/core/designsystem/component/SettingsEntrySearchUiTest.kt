package top.deepcommunity.app.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.ui.navigation.Screen

@RunWith(AndroidJUnit4::class)
class SettingsEntrySearchUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun newNativeFeatureIsSearchableFromRealSettingsListAndOpensRoute() {
        var route: String? = null
        compose.setContent {
            DeepCommunityTheme {
                SettingsList(Modifier.fillMaxSize(), rememberLazyListState(), null,
                    onOpenColors = {}, onOpenDiscover = {}, onNavigateRoute = { route = it }, onCheckUpdates = {})
            }
        }
        val field = compose.onNodeWithContentDescription("搜索设置与社区功能")
        field.performTextInput("明信片")
        field.performImeAction()
        compose.onNodeWithText("D小妹旅行邮局").assertExists()
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        assertNotNull(bitmap)
        File(instrumentation.targetContext.filesDir, "settings-search.png").outputStream().use {
            bitmap!!.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap!!.recycle()
        compose.onNodeWithText("D小妹旅行邮局").performClick()
        compose.runOnIdle { assertEquals(Screen.TravelOffice.route, route) }
    }
}
