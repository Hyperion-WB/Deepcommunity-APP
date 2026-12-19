package top.deepcommunity.app.ui.geng

import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme

@RunWith(AndroidJUnit4::class)
class GengNarrowEntryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun titleTabsGuideAndPackagedArtRenderAtTheSameTime() {
        var openedGuide = false
        Log.i("GengSmoke", "setContent:start")
        compose.setContent {
            DeepCommunityTheme {
                GengGameScaffold("campaign", null, {}, { openedGuide = true }, {}) {
                    GengGameEntry(GengBrawlUiState(sessionResolved = true, requiresSignIn = true), {}, {})
                }
            }
        }
        Log.i("GengSmoke", "setContent:done; awaiting packaged art")
        compose.waitUntil(timeoutMillis = 8000) {
            compose.onAllNodesWithTag("geng-entry-art", useUnmergedTree = true)
                .fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1
        }
        Log.i("GengSmoke", "art loaded; checking layout")
        compose.onNodeWithText("摸鱼大作战").assertIsDisplayed()
        compose.onNodeWithTag("geng-tabs").assertIsDisplayed()
        val art = compose.onNodeWithTag("geng-entry-art", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val content = compose.onNodeWithTag("geng-content").fetchSemanticsNode().boundsInRoot
        assertTrue(art.width >= content.width * .75f)
        assertTrue(art.height > 50f)
        compose.onNodeWithTag("geng-guide").assertIsDisplayed().performClick()
        Log.i("GengSmoke", "guide tap delivered")
        compose.runOnIdle { assertTrue(openedGuide) }
    }
}
