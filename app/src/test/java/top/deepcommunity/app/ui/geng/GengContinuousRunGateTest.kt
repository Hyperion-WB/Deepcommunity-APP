package top.deepcommunity.app.ui.geng

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class GengContinuousRunGateTest {
    @Test fun pauseDuringPlaybackPermanentlyRevokesDelayedContinuationEvenAfterResume() {
        val gate = GengContinuousRunGate()
        val first = requireNotNull(gate.begin(active = true, resumed = true))
        assertTrue(gate.permits(first, active = true, resumed = true, ready = true))
        // The live lifecycle check protects even before the observer clears UI state.
        assertFalse(gate.permits(first, active = true, resumed = false, ready = true))
        // ON_PAUSE revokes the lease. ON_RESUME only updates visibility.
        gate.stop()
        assertFalse(gate.permits(first, active = true, resumed = true, ready = true))
        val fresh = requireNotNull(gate.begin(active = true, resumed = true))
        assertNotEquals(first, fresh)
        assertFalse(gate.permits(first, active = true, resumed = true, ready = true))
        assertTrue(gate.permits(fresh, active = true, resumed = true, ready = true))
    }

    @Test fun backgroundAndInactivePageCannotStartAndRapidTapsCannotReplaceLease() {
        val gate = GengContinuousRunGate()
        assertNull(gate.begin(active = true, resumed = false))
        assertNull(gate.begin(active = false, resumed = true))
        val ticket = requireNotNull(gate.begin(active = true, resumed = true))
        assertNull(gate.begin(active = true, resumed = true))
        assertFalse(gate.permits(ticket, active = false, resumed = true, ready = true))
        assertFalse(gate.permits(ticket, active = true, resumed = true, ready = false))
        gate.stop()
        assertFalse(gate.permits(ticket, active = true, resumed = true, ready = true))
    }

    @Test fun revokingUiLeaseDuringSubmittedMutationDoesNotCancelItsSettlement() = runBlocking {
        val gate = GengContinuousRunGate()
        val ticket = requireNotNull(gate.begin(true, true))
        val serverResponse = CompletableDeferred<String>()
        val writeJob = async { serverResponse.await() }
        // UI goes to background; the persisted VM write remains independent.
        gate.stop()
        assertFalse(gate.permits(ticket, true, false, true))
        serverResponse.complete("original request settled")
        assertEquals("original request settled", writeJob.await())
        assertFalse(gate.permits(ticket, true, true, true))
    }

    @Test fun nextMutationRequiresExactFreshAccountRevisionAndNoPendingWrite() {
        val snapshot = Json { ignoreUnknownKeys = true }.decodeFromString(GengSnapshot.serializer(), """
            {"revision":12,"view":{"revision":12,"wallet":{"tickets":5},"pity":{"draws":10,"single":true,"ten":false}}}
        """.trimIndent())
        val ready = GengBrawlUiState(accountId = "owner", snapshot = snapshot)
        assertTrue(ready.readyForContinuousBattle("owner", 12))
        assertFalse(ready.readyForContinuousBattle(null, 12))
        assertFalse(ready.readyForContinuousBattle("other", 12))
        assertFalse(ready.readyForContinuousBattle("owner", 11))
        assertFalse(ready.copy(snapshot = null).readyForContinuousBattle("owner", 12))
        assertFalse(ready.copy(pending = true).readyForContinuousBattle("owner", 12))
        assertFalse(ready.copy(busy = true).readyForContinuousBattle("owner", 12))
        assertFalse(ready.copy(loading = true).readyForContinuousBattle("owner", 12))
        assertFalse(ready.copy(requiresSignIn = true).readyForContinuousBattle("owner", 12))
        assertFalse(ready.copy(error = "待核对").readyForContinuousBattle("owner", 12))
    }
}
