package top.deepcommunity.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.navigation.PREDICTIVE_BACK_DEFAULT
import top.deepcommunity.app.ui.navigation.captureCommittedBack
import top.deepcommunity.app.ui.navigation.supportsDestinationBackPreview
import top.deepcommunity.app.ui.navigation.PageMotionStyle
import top.deepcommunity.app.ui.navigation.pageTravel

class BackMotionPolicyTest {
    @Test fun newUsersOnlyGetCommittedNavigation() {
        assertFalse(PREDICTIVE_BACK_DEFAULT)
        assertTrue(captureCommittedBack(35, PREDICTIVE_BACK_DEFAULT, isCurrent = true, hasPrevious = true))
    }

    @Test fun activeAndroidFourteenDestinationCanOptIntoRealGesturePreview() {
        assertFalse(supportsDestinationBackPreview(33))
        assertTrue(supportsDestinationBackPreview(34))
        assertFalse(captureCommittedBack(33, false, isCurrent = true, hasPrevious = true))
        assertFalse(captureCommittedBack(35, true, isCurrent = true, hasPrevious = true))
    }

    @Test fun outgoingOrRootRoutesNeverTakeOverAndroidBack() {
        assertFalse(captureCommittedBack(35, false, isCurrent = true, hasPrevious = false))
        assertFalse(captureCommittedBack(35, false, isCurrent = false, hasPrevious = true))
    }

    @Test fun ordinaryPopStylesRemainAnimatedIndependentlyOfTheSwitch() {
        for (style in PageMotionStyle.entries) {
            val pop = pageTravel(style, returning = true)
            assertTrue(pop.durationMillis in 180..330)
            assertTrue(pop.frontFraction > 0f || (pop.fadeOnly && pop.dissolveOnPop))
        }
        assertTrue(pageTravel(PageMotionStyle.Web, returning = true).backFraction == 0f)
    }
}
