package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme

@RunWith(AndroidJUnit4::class)
class PawnNativeChromeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun narrowGameDockKeepsEveryCriticalControlReachable() {
        val pane = mutableStateOf("counter")
        var map = false
        var saved = false
        var handbook = false
        compose.setContent {
            DeepCommunityTheme {
                Box(Modifier.width(320.dp).height(500.dp)) {
                    PawnGameTheme {
                        PawnGameShell("港务第七街", pane.value, shop = true, busy = false, controlsReady = true,
                            onBack = {}, onTravel = { map = true }, onHandbook = { handbook = true },
                            onStorage = { saved = true }, canOpenStorage = true, onPane = { pane.value = it }) {
                            Text("柜台场景")
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("边境当铺").assertIsDisplayed()
        compose.onNodeWithText("柜台场景").assertIsDisplayed()
        for ((label, id) in listOf("柜台" to "counter", "货架" to "shelf", "街区" to "market", "账簿" to "books")) {
            compose.onNodeWithText(label).assertIsDisplayed().performClick().assertIsSelected()
            compose.runOnIdle { assertEquals(id, pane.value) }
        }
        compose.onNodeWithText("地图").assertIsDisplayed().performClick()
        compose.onNodeWithText("云存档").assertIsDisplayed().performClick()
        compose.onNodeWithText("手册").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(map && saved && handbook) }
    }

    @Test fun readyEngineCanChooseAnotherStationWithoutAnOpenProjection() {
        var map = false
        compose.setContent {
            DeepCommunityTheme {
                Box(Modifier.width(320.dp).height(500.dp)) {
                    PawnGameTheme {
                        PawnGameShell("港务第七街", "counter", shop = true, busy = false,
                            controlsReady = false, travelReady = true,
                            onBack = {}, onTravel = { map = true }, onHandbook = {},
                            onStorage = {}, canOpenStorage = true, onPane = {}) {
                            Text("账簿暂未打开")
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("账簿暂未打开").assertIsDisplayed()
        compose.onNodeWithText("地图").assertIsDisplayed().assertIsEnabled().performClick()
        compose.onNodeWithText("货架").assertDoesNotExist()
        compose.runOnIdle { assertTrue(map) }
    }

    @Test fun mapStationIsEnabledButPaneStaysDisabledUntilProjectionExists() {
        var station = ""
        compose.setContent {
            DeepCommunityTheme {
                PawnGameTheme {
                    PawnTravelDialog("shop", "counter", busy = false,
                        travelReady = true, panesReady = false,
                        onMode = { station = it }, onPane = { station = it }, onClose = {})
                }
            }
        }
        compose.onNodeWithText("柜台主线").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals("story", station) }
        compose.onNodeWithText("货架").performScrollTo().assertIsNotEnabled()
    }

    @Test fun mapIncludesEveryOriginalStationAndWorkArea() {
        var opened = ""
        compose.setContent {
            DeepCommunityTheme {
                PawnGameTheme {
                    PawnTravelDialog("shop", "counter", busy = false,
                        onMode = { opened = it }, onPane = { opened = it }, onClose = {})
                }
            }
        }
        for ((label,id) in listOf("柜台主线" to "story", "街坊寄卖" to "guest", "老鲲杂货摊" to "stall",
            "夜值新章" to "night-story", "偶遇来客" to "night-roam", "本周同案" to "weekly",
            "经营路线" to "route", "回访簿" to "returning", "续章" to "sequel",
            "港口经营" to "network", "事业" to "career", "账簿" to "books")) {
            compose.onNodeWithText(label).performScrollTo().performClick()
            compose.runOnIdle { assertEquals(id, opened) }
        }
    }
}
