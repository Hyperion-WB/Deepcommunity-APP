package top.deepcommunity.app.ui.geng

import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme

@RunWith(AndroidJUnit4::class)
class GengNarrowEntryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun compactWalletAndAllGameDestinationsRemainInteractive() {
        val tab = mutableStateOf("campaign")
        val view = GengView(1, GengWallet(5, coins = 123456, experience = 9876, gems = 2), GengPity(0, true, false))
        compose.setContent {
            DeepCommunityTheme {
                Column(Modifier.width(320.dp)) {
                    GengWalletBar(view)
                    GengNavigation(tab.value) { tab.value = it }
                }
            }
        }
        compose.onNodeWithTag("geng-wallet").assertIsDisplayed()
        compose.onNodeWithText("123456").assertIsDisplayed()
        for (name in listOf("campaign", "team", "recruit", "operations", "community")) {
            compose.onNodeWithTag("geng-nav-$name").assertIsDisplayed().performClick().assertIsSelected()
            compose.runOnIdle { assertEquals(name, tab.value) }
        }
    }

    @Test fun titleTabsGuideAndPackagedArtRenderAtTheSameTime() {
        var openedGuide = false
        val showBoard = mutableStateOf(false)
        val battle = mutableStateOf<kotlinx.serialization.json.JsonObject?>(null)
        val view = GengView(1, GengWallet(5), GengPity(0, true, false))
        Log.i("GengSmoke", "setContent:start")
        compose.setContent {
            DeepCommunityTheme {
                GengGameScaffold("campaign", null, {}, { openedGuide = true }, {}) {
                    if (showBoard.value) Column(Modifier.verticalScroll(rememberScrollState())) {
                        GengBattleboard(view, battle.value, animate = false, fast = false)
                    } else GengGameEntry(GengBrawlUiState(sessionResolved = true, requiresSignIn = true), {}, {})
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
        val navigation = compose.onNodeWithTag("geng-tabs").fetchSemanticsNode().boundsInRoot
        assertTrue("Game navigation stays below the playable content", navigation.top >= content.bottom - 1f)
        assertTrue(art.width >= content.width * .75f)
        assertTrue(art.height > 50f)
        compose.onNodeWithTag("geng-guide").assertIsDisplayed().performClick()
        Log.i("GengSmoke", "guide tap delivered")
        compose.runOnIdle { assertTrue(openedGuide); showBoard.value = true }
        compose.waitForIdle()
        val initial = compose.onNodeWithTag("geng-battle-arena").fetchSemanticsNode().size
        compose.runOnIdle {
            battle.value = Json.parseToJsonElement("""{
                "frames":[{"round":1,"player":[{"id":"h01","name":"队友","hp":45,"maxHp":100,"shield":25},null],
                "foe":[{"id":"f1","name":"纸箱门卫","hp":0,"maxHp":99},null],"cue":[1,-1,3,45]}],
                "rounds":1,"message":"战斗结束","enemyName":"纸箱门卫"
            }""").jsonObject
        }
        compose.waitForIdle()
        val settled = compose.onNodeWithTag("geng-battle-arena").fetchSemanticsNode().size
        assertEquals(initial.height, settled.height)
        assertEquals(initial.width, settled.width)
    }
}
