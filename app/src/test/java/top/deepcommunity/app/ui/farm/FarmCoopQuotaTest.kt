package top.deepcommunity.app.ui.farm

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.FarmSnapshot
import top.deepcommunity.app.data.model.FarmState
import top.deepcommunity.app.data.model.FarmStorageLot
import top.deepcommunity.app.data.model.FarmWeather

class FarmCoopQuotaTest {
    private fun snapshot() = FarmSnapshot(FarmState(), FarmWeather(1), storage = listOf(
        FarmStorageLot("ok", "processed", "wheat_bread", 60, expiresAt = 200L),
        FarmStorageLot("expired", "processed", "wheat_bread", 500, expiresAt = 10L),
        FarmStorageLot("bound", "processed", "wheat_bread", 500, bound = true)
    ))
    private val role = FarmCoopRole("maker", "厨房备餐", "processed", "wheat_bread",
        goal = 120, limit = 40, total = 10, mine = 0)
    @Test fun maximumUsesStorageAndBothCapsButNeverExceedsOneBatch() {
        val farm = snapshot()
        assertEquals(24, farm.coopMaxDelivery(role, 100))
        assertEquals(5, farm.coopMaxDelivery(role.copy(mine = 35), 100))
        assertEquals(2, farm.coopMaxDelivery(role.copy(total = 118), 100))
        assertEquals(0, farm.coopMaxDelivery(role.copy(total = 120), 100))
        assertNull(farm.coopDelivery(5, role, 25, 100))
        assertEquals(24, farm.coopDelivery(5, role, 24, 100)?.amount)
        assertEquals(0, farm.coopMaxDelivery(role, 201))
    }
}
