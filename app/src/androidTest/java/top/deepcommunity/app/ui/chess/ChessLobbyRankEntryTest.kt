package top.deepcommunity.app.ui.chess

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme

/** Actual lobby layout with deterministic test rows; no network or fake VM. */
@RunWith(AndroidJUnit4::class)
class ChessLobbyRankEntryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun rankActionPrecedesLongHistoryAndHistoryIsLazy() {
        var openedRank = false
        compose.setContent {
            DeepCommunityTheme {
                Box(Modifier.width(320.dp).height(360.dp)) {
                    ChessLobbyListLayout(
                        state = rememberLazyListState(),
                        modifier = Modifier.fillMaxSize(),
                        rankEntry = {
                            Button(onClick = { openedRank = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("查看本赛季排行榜")
                            }
                        },
                        beforeRank = {
                            item(key = "kind") { Box(Modifier.height(46.dp)) { Text("棋种") } }
                            item(key = "hero") { Box(Modifier.height(134.dp)) { Text("棋馆") } }
                            item(key = "match") { Box(Modifier.height(48.dp)) { Text("开始匹配") } }
                        },
                        afterRank = {
                            items(count = 80, key = { "test-match:$it" }) { index ->
                                Box(Modifier.fillMaxWidth().height(56.dp)) { Text("棋局 $index") }
                            }
                        },
                    )
                }
            }
        }
        compose.onNodeWithText("查看本赛季排行榜").assertIsDisplayed()
        compose.onNodeWithText("棋局 79").assertDoesNotExist()
        compose.onNodeWithTag("chess-lobby-list").performScrollToIndex(83)
        compose.onNodeWithText("棋局 79").assertIsDisplayed()
        compose.onNodeWithTag("chess-lobby-list").performScrollToIndex(3)
        compose.onNodeWithText("查看本赛季排行榜").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(openedRank) }
    }
}
