package top.deepcommunity.app.ui.chat

import org.junit.Assert.*
import org.junit.Test

class GroupProofRetryPolicyTest {
    @Test fun onlyBoundedTransientReadFailuresAreEligible() {
        for (status in listOf(null, 408, 425, 502, 503, 504))
            assertTrue(retryTransientGroupProof(status))
        for (status in listOf(200, 400, 401, 403, 404, 409, 422, 429, 500))
            assertFalse(retryTransientGroupProof(status))
    }
}
