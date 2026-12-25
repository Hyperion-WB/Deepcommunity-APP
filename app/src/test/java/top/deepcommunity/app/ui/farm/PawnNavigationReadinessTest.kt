package top.deepcommunity.app.ui.farm

import org.junit.Assert.assertEquals
import org.junit.Test

class PawnNavigationReadinessTest {
    @Test fun missingProjectionStillAllowsSafeStationTravel() {
        assertEquals(PawnNavigationReadiness(true, false, false),
            pawnNavigationReadiness(authenticated = true, engineReady = true,
                projectionReady = false, busy = false))
    }

    @Test fun busyEngineKeepsReadyPaneDockVisibleButBlocksActions() {
        assertEquals(PawnNavigationReadiness(false, true, false),
            pawnNavigationReadiness(authenticated = true, engineReady = true,
                projectionReady = true, busy = true))
        assertEquals(PawnNavigationReadiness(false, false, false),
            pawnNavigationReadiness(authenticated = true, engineReady = true,
                projectionReady = false, busy = true))
    }

    @Test fun noAccountOrEngineCannotOpenTravelOrPaneActions() {
        assertEquals(PawnNavigationReadiness(false, false, false),
            pawnNavigationReadiness(authenticated = false, engineReady = true,
                projectionReady = true, busy = false))
        assertEquals(PawnNavigationReadiness(false, false, false),
            pawnNavigationReadiness(authenticated = true, engineReady = false,
                projectionReady = false, busy = false))
        assertEquals(PawnNavigationReadiness(true, true, true),
            pawnNavigationReadiness(authenticated = true, engineReady = true,
                projectionReady = true, busy = false))
    }
}
