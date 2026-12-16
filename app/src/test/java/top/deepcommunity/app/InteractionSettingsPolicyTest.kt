package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.navigation.PREDICTIVE_BACK_DEFAULT
import top.deepcommunity.app.ui.navigation.captureCommittedBack
import top.deepcommunity.app.ui.toolbox.InteractionBackSwitch
import top.deepcommunity.app.ui.toolbox.interactionBackSwitch

class InteractionSettingsPolicyTest {
    @Test fun unsupportedPhonesKeepTheSwitchUnavailableRegardlessOfTheStoredChoice() {
        for (api in listOf(24, 32, 33)) {
            for (stored in listOf(true, false)) {
                assertEquals(InteractionBackSwitch(available = false, checked = false), interactionBackSwitch(api, stored))
            }
        }
    }

    @Test fun supportedPhonesReflectSavedChoiceAndKeepTheExistingDefault() {
        for (api in listOf(34, 35, 36)) {
            assertEquals(InteractionBackSwitch(available = true, checked = false), interactionBackSwitch(api, PREDICTIVE_BACK_DEFAULT))
            assertEquals(InteractionBackSwitch(available = true, checked = true), interactionBackSwitch(api, saved = true))
        }
    }

    @Test fun optingOutStillCommitsNormalBackAndDoesNotCaptureSystemBackAtTheRoot() {
        val api = 34
        val off = interactionBackSwitch(api, saved = false)
        val on = interactionBackSwitch(api, saved = true)
        assertTrue(captureCommittedBack(api, off.checked, isCurrent = true, hasPrevious = true))
        assertFalse(captureCommittedBack(api, on.checked, isCurrent = true, hasPrevious = true))
        assertFalse(captureCommittedBack(api, off.checked, isCurrent = true, hasPrevious = false))
    }
}
