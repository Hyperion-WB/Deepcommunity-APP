package top.deepcommunity.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.composerCanSend
import top.deepcommunity.app.core.common.keepCommentVisible
import top.deepcommunity.app.core.designsystem.component.DockTravel

class ComposerPolicyTest {
    @Test fun onlyReadyPayloadsCanSend() {
        assertFalse(composerCanSend(" \n", false, false, false))
        assertTrue(composerCanSend("早安", false, false, false))
        assertTrue(composerCanSend("", true, false, false))
        assertFalse(composerCanSend("早安", true, true, false))
        assertFalse(composerCanSend("早安", true, false, true))
    }

    @Test fun onlyEmptyIdleMiddleOfArticleCanHide() {
        fun pinned(edge: Boolean = false, ime: Boolean = false, text: String = "",
            reply: Boolean = false, attached: Boolean = false, menu: Boolean = false,
            upload: Boolean = false, sending: Boolean = false) =
            keepCommentVisible(edge, ime, text, reply, attached, menu, upload, sending)
        assertFalse(pinned())
        assertTrue(pinned(edge = true))
        assertTrue(pinned(ime = true))
        assertTrue(pinned(text = " "))
        assertTrue(pinned(reply = true))
        assertTrue(pinned(attached = true))
        assertTrue(pinned(menu = true))
        assertTrue(pinned(upload = true))
        assertTrue(pinned(sending = true))
    }

    @Test fun onlyConsumedFingerTravelCanHideAndEndRevealsWithoutReversal() {
        val travel = DockTravel()
        travel.update(-100f, 0L, false) // programmatic correction
        travel.update(0f, 10L, true) // unconsumed overscroll
        travel.update(-8f, 20L, true)
        assertFalse(travel.hidden)
        travel.update(-30f, 40L, true)
        assertTrue(travel.hidden)
        travel.update(16f, 60L, true)
        assertFalse(travel.hidden)
        travel.update(-42f, 80L, true)
        assertTrue(travel.hidden)
        travel.update(0f, 90L, false, pinned = true)
        assertFalse(travel.hidden)
    }
}
