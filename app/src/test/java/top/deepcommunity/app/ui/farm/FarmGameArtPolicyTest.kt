package top.deepcommunity.app.ui.farm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.data.model.FarmAction
import top.deepcommunity.app.data.model.FarmPlot

class FarmGameArtPolicyTest {
    @Test fun plannedArtReadsRealCropProgressAndDoesNotInventHarvest() {
        assertEquals(FarmPlantArtStage.Empty, farmPlantArtStage(FarmPlot(0, progress = 100)))
        val plot = FarmPlot(0, crop = "seed", soil = "tilled")
        assertEquals(FarmPlantArtStage.Seed, farmPlantArtStage(plot))
        assertEquals(FarmPlantArtStage.Sprout, farmPlantArtStage(plot.copy(progress = 16)))
        assertEquals(FarmPlantArtStage.Growing, farmPlantArtStage(plot.copy(progress = 54)))
        assertEquals(FarmPlantArtStage.Ripe, farmPlantArtStage(plot.copy(progress = 100)))
        assertEquals(FarmPlantArtStage.Unwell, farmPlantArtStage(plot.copy(progress = 100, withered = true)))
        assertEquals(FarmPlantArtStage.Unwell, farmPlantArtStage(plot.copy(progress = 100, variant = "evil")))
        assertEquals(FarmPlantArtStage.Unwell, farmPlantArtStage(plot.copy(progress = 100, rotten = true)))
    }

    @Test fun matureTeaArtDoesNotGrantHarvestWithoutActualTool() {
        val tea = FarmPlot(22, tea = true, crop = "tea", progress = 100)
        assertEquals(FarmPlantArtStage.Ripe, farmPlantArtStage(tea))
        assertTrue(FarmAction.Harvest !in tea.actions(false, false))
        assertTrue(FarmAction.Harvest in tea.actions(false, true))
    }

    @Test fun narrowAndScalableTextKeepsResponsiveBoard() {
        assertEquals(1, farmBoardColumns(200f, 1f))
        assertEquals(2, farmBoardColumns(320f, 1f))
        assertEquals(3, farmBoardColumns(390f, 1f))
        assertEquals(4, farmBoardColumns(480f, 1f))
        assertEquals(5, farmBoardColumns(700f, 1f))
        assertEquals(2, farmBoardColumns(700f, 1.4f))
        assertEquals(1, farmBoardColumns(700f, 1.7f))
        assertEquals(2, farmResourceColumns(320f, 1f))
        assertEquals(4, farmResourceColumns(480f, 1f))
        assertEquals(2, farmResourceColumns(480f, 1.3f))
        assertEquals(1, farmResourceColumns(480f, 1.7f))
    }
}
