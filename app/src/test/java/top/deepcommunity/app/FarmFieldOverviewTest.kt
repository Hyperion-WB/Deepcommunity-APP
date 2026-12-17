package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.FarmPlot
import top.deepcommunity.app.ui.farm.FarmFieldFilter
import top.deepcommunity.app.ui.farm.FarmMaturity
import top.deepcommunity.app.ui.farm.fieldStatus
import top.deepcommunity.app.ui.farm.fieldWarnings

class FarmFieldOverviewTest {
    @Test fun readyFiltersMatchToolsAndCropState() {
        val tea = FarmPlot(22, tea = true, crop = "tea", progress = 100)
        assertFalse(FarmFieldFilter.Ready.accepts(tea, false))
        assertTrue(FarmFieldFilter.Ready.accepts(tea, true))
        assertFalse(FarmFieldFilter.Ready.accepts(tea.copy(rotten = true), true))
        assertTrue(FarmFieldFilter.Sowing.accepts(FarmPlot(1, soil = "tilled"), false))
        assertFalse(FarmFieldFilter.Sowing.accepts(FarmPlot(1), false))
        assertTrue(FarmFieldFilter.Care.accepts(tea.copy(withered = true), true))
        assertEquals("已成熟 · 需要茶剪", tea.fieldStatus(false))
    }

    @Test fun maturityUsesOnlyServerForecastForGrowingPlots() {
        val plot = FarmPlot(1, crop = "radish", progress = 75, readyAt = 1_200)
        val crops = listOf(plot, plot.copy(id = 2, readyAt = 1_225), plot.copy(id = 3, readyAt = 1_260),
            plot.copy(id = 4, readyAt = 1_100, withered = true), plot.copy(id = 5, readyAt = 1_140, progress = 100))
        assertEquals(FarmMaturity(1_200, 2), FarmMaturity.from(crops, 900))
        assertEquals(FarmMaturity(1_200, 1), FarmMaturity.from(crops, 1_211))
        assertNull(FarmMaturity.from(listOf(plot.copy(readyAt = null)), 900))
        assertTrue(FarmFieldFilter.Care.accepts(plot.copy(bugs = true), false))
        assertEquals(listOf("缺水", "有虫", "反季"), plot.copy(soil = "dry", bugs = true, offSeason = true).fieldWarnings())
    }
}
