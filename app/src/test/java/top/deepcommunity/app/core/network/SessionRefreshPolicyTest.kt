package top.deepcommunity.app.core.network

import org.junit.Assert.*
import org.junit.Test

class SessionRefreshPolicyTest {
    @Test fun chatReadsCanFollowOnlyTheCurrentLoginsRotation() {
        val current = SessionStamp(9, "new")
        assertEquals(current, chatReadStamp("GET", "Bearer old", current, "old"))
        assertEquals(current, chatReadStamp("GET", "Bearer new", current, null))
        assertEquals(null, chatReadStamp("GET", "Bearer old", current, null))
        assertEquals(null, chatReadStamp("GET", "Bearer old", null, "old"))
        for (verb in listOf("POST", "DELETE", "PUT", "PATCH"))
            assertEquals(null, chatReadStamp(verb, "Bearer new", current, "old"))
    }

    private val original = SessionStamp(7, "fixture-a")

    @Test fun sameSessionMayRefreshOnce() {
        assertEquals(Retry401.REFRESH, retry401(RequestEpoch(7), "Bearer fixture-a", original, false))
        assertEquals(Retry401.STOP, retry401(RequestEpoch(7), "Bearer fixture-a", original, true))
    }

    @Test fun delayedRequestCannotUseTheNextLogin() {
        assertEquals(Retry401.STOP, retry401(RequestEpoch(6), "Bearer fixture-b", original, false))
        assertEquals(Retry401.STOP, retry401(null, "Bearer fixture-b", original, false))
        assertEquals(Retry401.STOP, retry401(RequestEpoch(7), null, original, false))
        assertEquals(Retry401.STOP, retry401(RequestEpoch(7), "Bearer fixture-a", null, false))
    }

    @Test fun overlappingRefreshOfTheSameLoginCanReuseItsNewToken() {
        assertEquals(Retry401.USE_ROTATED_TOKEN, retry401(RequestEpoch(7), "Bearer fixture-before", original, false))
        assertFalse(original.toString().contains("fixture"))
    }

    @Test fun connectivityAndServerFailuresDoNotSignTheUserOut() {
        listOf(408, 429, 500, 502, 503, 504).forEach { assertFalse(refreshDefinitivelyDenied(it)) }
        listOf(401, 403).forEach { assertTrue(refreshDefinitivelyDenied(it)) }
    }
}
