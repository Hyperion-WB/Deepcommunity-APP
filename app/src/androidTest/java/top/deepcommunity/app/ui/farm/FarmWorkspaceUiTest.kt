package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.ModalGlassEmphasis
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.data.model.FarmSnapshot
import top.deepcommunity.app.data.model.FarmState
import top.deepcommunity.app.data.model.FarmWeather

@RunWith(AndroidJUnit4::class)
class FarmWorkspaceUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun mapSheetHeaderAndViewportDoNotMoveWhenScrollingToLastLocation() {
        var selected: FarmModule? = null
        compose.setContent {
            DeepCommunityTheme {
                FarmGameScaffold(false, {}, "社区菜园", null, {}, {}) {
                    GlassBottomSheet(onDismissRequest = {}, emphasis = ModalGlassEmphasis.Reading) {
                        FarmWorkspaceMap(false, {}) { selected = it }
                    }
                }
            }
        }
        val header = compose.onNodeWithText("农场地图").assertIsDisplayed()
        val list = compose.onNodeWithTag("farm-location-list").assertIsDisplayed()
        val before = header.fetchSemanticsNode().boundsInRoot
        val viewport = list.fetchSemanticsNode().boundsInRoot
        list.performScrollToNode(hasText("菜园设置"))
        compose.waitForIdle()
        val after = header.fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(before.top - after.top) <= 1f)
        assertEquals(viewport.height, list.fetchSemanticsNode().boundsInRoot.height, 1f)
        compose.onNodeWithText("菜园设置").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(FarmModule.Preferences, selected) }
    }

    @Test fun emptyFarmStillShowsToolsAndDisablesUnavailableMutations() {
        val farm = FarmSnapshot(FarmState(), FarmWeather(1))
        var water = 0
        var debug = 0
        compose.setContent {
            DeepCommunityTheme {
                Column(Modifier.width(320.dp)) {
                    FarmQuickToolsPanel(farm, 0L, true, {}, { water++ }, { debug++ }, {})
                }
            }
        }
        compose.onNodeWithText("一键浇水").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("一键除虫").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("料理与体力").assertIsDisplayed()
        compose.onNodeWithText("找爷爷").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, water); assertEquals(0, debug) }
    }
}
