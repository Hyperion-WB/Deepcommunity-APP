package top.deepcommunity.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.navigation.PageMotionStyle
import top.deepcommunity.app.ui.navigation.pageTravel

class NavigationTravelTest {
    @Test fun partialForegroundSlideAlwaysDissolvesOnReturn() {
        PageMotionStyle.entries.forEach { style ->
            val returning = pageTravel(style, true)
            assertTrue(returning.frontFraction >= 1f || returning.dissolveOnPop)
        }
    }

    @Test fun chatReturnsWithShorterSlideAndItsListRemainsBehind() {
        val chat = pageTravel(PageMotionStyle.Conversation, true)
        val normal = pageTravel(PageMotionStyle.Standard, true)
        assertTrue(chat.frontFraction < normal.frontFraction)
        assertTrue(chat.backFraction < normal.backFraction)
        assertTrue(chat.durationMillis in 210..285)
    }

    @Test fun fullHeightEditorKeepsItsVerticalExitWithoutDissolve() {
        val compose = pageTravel(PageMotionStyle.Composer, true)
        assertTrue(compose.frontFraction == 1f && compose.backFraction == 0f)
        assertFalse(compose.dissolveOnPop)
    }
}
