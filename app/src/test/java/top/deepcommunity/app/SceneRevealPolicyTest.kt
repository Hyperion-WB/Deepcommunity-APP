package top.deepcommunity.app

import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.ui.navigation.PageMotionStyle
import top.deepcommunity.app.ui.navigation.pageTravel

class SceneRevealPolicyTest {
    @Test fun topLevelRevealIsVisibleButDoesNotBlankTheViewport() {
        assertTrue(DeepMotion.tabArrivalAlpha in .28f.. .46f)
        assertTrue(DeepMotion.tabTravelMillis in 250..310)
    }

    @Test fun secondaryPageRevealLeavesOldPageOpaqueAndKeepsNativeWebQuiet() {
        val chat = pageTravel(PageMotionStyle.Conversation, false)
        val standard = pageTravel(PageMotionStyle.Standard, false)
        val web = pageTravel(PageMotionStyle.Web, false)
        assertTrue(chat.arrivalAlpha in .34f.. .55f)
        assertTrue(standard.arrivalAlpha in .34f.. .55f)
        assertTrue(chat.frontFraction < standard.frontFraction)
        assertTrue(web.arrivalAlpha >= .90f)
        assertTrue(web.backFraction == 0f)
    }
}
