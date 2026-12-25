package top.deepcommunity.app.ui.farm

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.*

class FarmQuickToolsPolicyTest {
    private fun farm(plots: List<FarmPlot>, unlocked: Int = 2, water: Int = 0, spray: Int = 0): FarmSnapshot =
        FarmSnapshot(FarmState(unlocked = unlocked, plots = plots,
            tools = mapOf("watering_can_level" to water, "sprayer_level" to spray)), FarmWeather(1))

    @Test fun toolsRemainVisibleWithReasonEvenWhenNoEligiblePlots() {
        val empty = farm(emptyList(), water = 3, spray = 3)
        val water = empty.quickCareAvailability(FarmQuickCare.Water)
        val debug = empty.quickCareAvailability(FarmQuickCare.Debug)
        assertFalse(water.available)
        assertFalse(debug.available)
        assertEquals("暂无缺水地块", water.detail)
        assertEquals("暂无虫害地块", debug.detail)
    }

    @Test fun toolLevelAndConfirmedOwnedPlotBothRequired() {
        val dry = FarmPlot(0, soil = "dry", crop = "carrot", progress = 12)
        val locked = dry.copy(id = 4)
        val ripe = dry.copy(id = 1, progress = 100)
        val low = farm(listOf(dry, locked, ripe), water = 2).quickCareAvailability(FarmQuickCare.Water)
        assertFalse(low.available)
        assertEquals(1, low.count)
        assertTrue(low.detail.contains("Lv.3"))
        val high = farm(listOf(dry, locked, ripe, dry), water = 3).quickCareAvailability(FarmQuickCare.Water)
        assertTrue(high.available)
        assertEquals(1, high.count)
        assertTrue(high.detail.contains("1 块"))
    }

    @Test fun pestsAndToolPolicyExcludeWitheredOrLockedPlots() {
        val bug = FarmPlot(0, crop = "carrot", bugs = true, progress = 100)
        val withered = bug.copy(id = 1, withered = true)
        val locked = bug.copy(id = 4)
        assertEquals(1, farm(listOf(bug, withered, locked), spray = 3).quickCareAvailability(FarmQuickCare.Debug).count)
        assertFalse(farm(listOf(bug), spray = 2).quickCareAvailability(FarmQuickCare.Debug).available)
        assertNull(FarmQuickCare.fromWire("unknown"))
        assertEquals(FarmQuickCare.Debug, FarmQuickCare.fromWire("debug"))
    }

    @Test fun stableSheetHeightIsBoundedAtSmallAndLargeDisplays() {
        assertEquals(224f, farmMapBodyHeight(320), .01f)
        assertEquals(504f, farmMapBodyHeight(720), .01f)
        assertEquals(580f, farmMapBodyHeight(1200), .01f)
        assertEquals(120f, farmMapBodyHeight(100), .01f)
    }
}
