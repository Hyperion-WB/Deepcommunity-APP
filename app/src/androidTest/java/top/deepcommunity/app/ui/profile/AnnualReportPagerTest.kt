package top.deepcommunity.app.ui.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import top.deepcommunity.app.data.model.AnnualScenes
import top.deepcommunity.app.data.model.AnnualCalendarDay

class AnnualReportPagerTest {
    @get:Rule val compose=createComposeRule()

    @Test fun allEightScenesNavigateWithoutRecreatingReportOnShortViewport() {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(350.dp).height(320.dp)) {
                    AnnualPages(AnnualScenes(year=2026,displayName="测试用户", months=listOf(3),
                        calendar=listOf(AnnualCalendarDay("2026-12-27",3,true))),false)
                }
            }
        }
        compose.onNodeWithText("1 / 8").assertExists()
        for(page in 2..8) {
            compose.onNodeWithText("下一幕").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("$page / 8").assertExists()
        }
        compose.onNodeWithText("上一幕").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("7 / 8").assertExists()
    }
}
