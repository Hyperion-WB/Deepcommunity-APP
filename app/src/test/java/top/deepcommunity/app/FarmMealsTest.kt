package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.*
import top.deepcommunity.app.ui.farm.MealEffect
import top.deepcommunity.app.ui.farm.mealChoices

class FarmMealsTest {
    @Test fun onlyFreshUnreservedFoodAndExactEdition() {
        val lot = FarmStorageLot("1", "processed", "radish_pickle_deluxe", 1, expiresAt = 2_400, freshness = .5)
        val farm = FarmSnapshot(FarmState(), FarmWeather(1), stamina = 8, serverTime = 1_000, storage = listOf(
            lot, lot.copy(id = "2", count = 2), lot.copy(id = "3", expiresAt = 1_000), lot.copy(id = "4", reserved = "order"),
            lot.copy(id = "5", freshness = 0.0), lot.copy(id = "6", item = "unknown"),
            lot.copy(id = "7", kind = "harvested")))
        val row = farm.mealChoices(1_000).single()
        assertEquals("radish_pickle_deluxe", row.id)
        assertEquals(3L, row.units)
        assertEquals(MealEffect.Stamina, row.effect)
        assertNull(row.blocked)
    }

    @Test fun noWasteAtFullStaminaOrWithoutGrowingCrop() {
        val farm = FarmSnapshot(FarmState(), FarmWeather(1), stamina = 23, serverTime = 1_000, storage = listOf(
            FarmStorageLot("1", "processed", "radish_pickle", 1), FarmStorageLot("2", "processed", "energy_cup", 1)))
        assertNotNull(farm.mealChoices(1_150).first { it.effect == MealEffect.Stamina }.blocked)
        assertNotNull(farm.mealChoices(1_150).first { it.effect == MealEffect.Advance }.blocked)
        val planted = farm.copy(state = FarmState(plots = listOf(FarmPlot(0, crop = "radish", progress = 20))))
        assertNull(planted.mealChoices(1_149).first { it.effect == MealEffect.Stamina }.blocked)
        assertNull(planted.mealChoices(1_149).first { it.effect == MealEffect.Advance }.blocked)
    }
}
