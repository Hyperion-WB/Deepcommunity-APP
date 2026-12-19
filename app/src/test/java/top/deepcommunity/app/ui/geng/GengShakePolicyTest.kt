package top.deepcommunity.app.ui.geng

import org.junit.Assert.assertEquals
import org.junit.Test

class GengShakePolicyTest {
    @Test fun shakeNeedsPermissionAndVisibleReadyAccount() {
        assertEquals(GengShakeResult.Ignore, decideGengShake(false, true, true, 9_000, null, 1, true))
        assertEquals(GengShakeResult.Ignore, decideGengShake(true, false, true, 9_000, null, 1, true))
        assertEquals(GengShakeResult.Ignore, decideGengShake(true, true, false, 9_000, null, 1, true))
        assertEquals(GengShakeResult.Ignore, decideGengShake(true, true, true, 9_000, null, null, false))
    }
    @Test fun acceptedGestureProducesExactlyOneEligibleAction() {
        assertEquals(GengShakeResult.RecruitOnce, decideGengShake(true, true, true, 900, null, 10, true))
        assertEquals(GengShakeResult.Ignore, decideGengShake(true, true, true, 3_899, 900, 10, true))
        assertEquals(GengShakeResult.RecruitOnce, decideGengShake(true, true, true, 3_900, 900, 10, true))
    }
    @Test fun onlyKnownLackOfBubblesInterrupts() {
        assertEquals(GengShakeResult.NotEnoughBubbles, decideGengShake(true, true, true, 9_000, null, 0, false))
        assertEquals(GengShakeResult.Ignore, decideGengShake(true, true, true, 9_000, null, 2, false))
    }
}
