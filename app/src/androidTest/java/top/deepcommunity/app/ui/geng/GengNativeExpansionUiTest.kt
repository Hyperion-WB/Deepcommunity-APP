package top.deepcommunity.app.ui.geng

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import java.io.File

@RunWith(AndroidJUnit4::class)
class GengNativeExpansionUiTest {
    @get:Rule val compose = createComposeRule()
    private fun screenshot(name: String) {
        compose.waitForIdle()
        val i = InstrumentationRegistry.getInstrumentation()
        val bmp = checkNotNull(i.uiAutomation.takeScreenshot())
        try {
            File(i.targetContext.filesDir, "$name.png").outputStream().use {
                check(bmp.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bmp.recycle() }
    }
    private val json = Json { ignoreUnknownKeys = true }
    private val base: GengView get() = json.decodeFromString("""
       {"revision":2,"wallet":{"tickets":15,"coins":9000},"pity":{"draws":4,"single":true,"ten":true},
       "owned":[{"id":"h01","name":"上阵甲","rarity":"SR"},{"id":"h02","name":"闲置乙","rarity":"R"}],
       "team":["h01",null,null,null,null],
       "camp":{"level":1,"activeHeroIds":[],"routes":[{"id":"2h","name":"郊野摸鱼","hours":2,"crew":1,"unlocked":true,"reward":{"coins":200}}],
         "slots":[{"slot":0,"unlocked":true,"job":null},{"slot":1,"unlocked":false,"job":null}]},
       "offlineAuto":{"active":false,"available":true,"counts":[10,20,30],"intervalSeconds":30,"maxCollect":8},
       "endgame":{"affix":{"name":"本周词缀","description":"护盾"},"ruins":{"unlocked":true,"attemptsLeft":1,"dailyLimit":2,
         "active":{"floor":2,"maxFloors":5,"canFight":false,"choices":[{"id":"front_guard","name":"前排守护","description":"生命提升"}],"perks":[]}}}}
    """.trimIndent())
    @Test fun idleExpeditionPickerDoesNotOfferActiveTeamAndEmitsExactLineup() {
        var captured: Pair<String,JsonObject>? = null
        compose.setContent { DeepCommunityTheme { GengGameTheme {
            Box(Modifier.width(320.dp)) { Column(Modifier.verticalScroll(rememberScrollState())) {
                GengCampPanel(base,true,{ t,p -> captured = t to p },{})
            } }
        } } }
        compose.onNodeWithText("上阵甲").assertDoesNotExist()
        compose.onNodeWithText("闲置乙").performScrollTo().assertIsDisplayed().performClick()
        screenshot("geng-expedition")
        compose.onNodeWithText("开始远征").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals("expedition_start",captured?.first)
            assertEquals(0,captured?.second.number("slot"))
            assertEquals("2h",captured?.second.value("route"))
            assertEquals(5,captured?.second.array("lineup")?.size)
            assertEquals("h02",captured?.second.labels("lineup")?.single())
        }
    }
    @Test fun ruinsUsesActualOfferedPerkAndNeverChallengesBeforeChoosing() {
        var captured: Pair<String,JsonObject>? = null
        compose.setContent { DeepCommunityTheme { GengGameTheme {
            Box(Modifier.width(320.dp)) { Column(Modifier.verticalScroll(rememberScrollState())) {
                GengExpansionChallenge("ruins",base,true,{ t,p -> captured = t to p })
            } }
        } } }
        compose.onNodeWithText("挑战当前层").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("前排守护").performScrollTo().assertIsDisplayed()
        screenshot("geng-endgame")
        compose.onNodeWithText("前排守护").performClick()
        compose.runOnIdle {
            assertEquals("ruins_choose",captured?.first)
            assertEquals("front_guard",captured?.second.value("id"))
        }
    }
    @Test fun offlinePlanRequiresConfirmationAndCollectsOnlyWhenDue() {
        var captured: Pair<String,JsonObject>? = null
        compose.setContent { DeepCommunityTheme { GengGameTheme {
            Box(Modifier.width(320.dp)) { Column(Modifier.verticalScroll(rememberScrollState())) {
                GengOfflinePanel(base,true,{ t,p -> captured = t to p },{})
            } }
        } } }
        compose.onNodeWithText("20 场").performClick()
        compose.onNodeWithText("开始离线推图").performScrollTo().performClick()
        compose.runOnIdle { assertNull(captured) }
        compose.onNodeWithText("确认").performClick()
        compose.runOnIdle {
            assertEquals("auto_start",captured?.first)
            assertEquals(20,captured?.second.number("count"))
        }
    }
}
