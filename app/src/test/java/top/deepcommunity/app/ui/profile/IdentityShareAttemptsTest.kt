package top.deepcommunity.app.ui.profile

import org.junit.Assert.*
import org.junit.Test

class IdentityShareAttemptsTest {
    @Test fun differentPendingTargetsDoNotForgetOldReceipt() {
        val attempts = IdentityShareAttempts(limit = 2)
        val first = attempts.idFor("group-a")
        val second = attempts.idFor("group-b")
        assertNotEquals(first, second)
        assertEquals(first, attempts.idFor("group-a"))
        assertNull(attempts.idFor("draft"))
        attempts.complete("group-b")
        assertNotNull(attempts.idFor("draft"))
        assertEquals(first, attempts.idFor("group-a"))
        attempts.clear()
        assertNotEquals(first, attempts.idFor("group-a"))
    }

    @Test fun uncertainResponsesCanRetrySameKey() {
        listOf(408, 429, 500, 503).forEach { assertFalse(identityShareDefinitelyRejected(it)) }
        listOf(400, 401, 403, 404, 409, 422).forEach { assertTrue(identityShareDefinitelyRejected(it)) }
    }
}
