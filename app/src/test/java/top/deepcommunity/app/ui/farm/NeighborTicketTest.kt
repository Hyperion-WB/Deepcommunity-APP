package top.deepcommunity.app.ui.farm

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Response

class NeighborTicketTest {
    private val json = Json { encodeDefaults = true }
    private val action = NativeNeighborAction("steal", 7, true)
    private val token = "1745555555." + "a".repeat(32) + "." + "b".repeat(64)

    @Test fun oldServerAndInactiveGuardKeepOriginalWireShape() {
        for (code in listOf(404, 405)) {
            assertNull(neighborTicket(Response.error(code, "{}".toResponseBody())))
        }
        assertNull(neighborTicket(Response.success(NeighborTicket(null))))
        assertEquals("""{"action":"steal","plot_id":7,"basket":true}""", json.encodeToString(action))
    }

    @Test fun ticketIsBoundToOneRequestAndErrorsDoNotDowngrade() {
        val ticket = neighborTicket(Response.success(NeighborTicket(token)))
        assertTrue(json.encodeToString(action.copy(ticket = ticket)).contains(token))
        assertNull(action.ticket)
        assertTrue(runCatching { neighborTicket(Response.success(NeighborTicket("invalid"))) }.isFailure)
        for (code in listOf(401, 403, 409, 429, 503)) {
            val error = Response.error<NeighborTicket>(code, "{}".toResponseBody())
            assertFalse(requiresGardenChallenge(error))
            assertTrue(runCatching { neighborTicket(error) }.isFailure)
        }
    }
}
