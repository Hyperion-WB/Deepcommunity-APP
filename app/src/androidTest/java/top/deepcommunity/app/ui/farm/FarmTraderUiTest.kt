package top.deepcommunity.app.ui.farm

import androidx.compose.foundation.layout.Column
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
import top.deepcommunity.app.data.model.FarmSnapshot
import top.deepcommunity.app.data.model.FarmState
import top.deepcommunity.app.data.model.FarmWeather

@RunWith(AndroidJUnit4::class)
class FarmTraderUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun compactSummaryRecognizesArrivalAndUsesNativeEntry() {
        val day=20814
        val now=day.toLong()*86400L-28800L+10
        val farm=FarmSnapshot(FarmState(coins=200),FarmWeather(day),serverTime=now,
            wanderingTrader=FarmTraderView(day,true,day+5,remaining=2))
        var opened=0
        compose.setContent {
            DeepCommunityTheme {
                FarmGameScaffold(false, {}, "社区菜园", null, {}, {}) {
                    Column(Modifier.width(320.dp)) {
                        FarmTraderSummary(farm,now,true){opened++}
                    }
                }
            }
        }
        compose.onNodeWithText("蓝袍流浪商人到访了").assertIsDisplayed()
        compose.onNodeWithText("查看").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1,opened) }
    }
}
