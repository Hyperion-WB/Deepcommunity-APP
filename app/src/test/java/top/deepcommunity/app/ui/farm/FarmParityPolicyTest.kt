package top.deepcommunity.app.ui.farm

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.*

class FarmParityPolicyTest {
    @Test fun onePassStockMatchesOrdinaryUsableLotsAndExpires() {
        val lots = listOf(
            FarmStorageLot("1", "harvested", "apple_normal", 4, expiresAt = 110),
            FarmStorageLot("2", "harvested", "apple_normal", 2),
            FarmStorageLot("3", "harvested", "apple_gold", 50),
            FarmStorageLot("4", "harvested", "apple_normal", 80, giant = true),
            FarmStorageLot("5", "harvested", "apple_normal", 100, reserved = "day:1"),
            FarmStorageLot("6", "harvested", "apple_normal", 7, expiresAt = 100),
            FarmStorageLot("7", "processed", "jam", 3, freshness = 0.8),
            FarmStorageLot("8", "processed", "jam", 4, freshness = 0.0),
            FarmStorageLot("9", "processed", "jam", 0),
            FarmStorageLot("10", "seed", "apple_normal", 22)
        )
        assertEquals(mapOf("apple" to 6L, "jam" to 3L), lots.normalCraftStock(100))
        assertEquals(mapOf("apple" to 2L, "jam" to 3L), lots.normalCraftStock(110))
        val expiry = listOf(100L,110L)
        assertEquals(0,expiry.expiryGeneration(99))
        assertEquals(1,expiry.expiryGeneration(100))
        assertEquals(1,expiry.expiryGeneration(109))
        assertEquals(2,expiry.expiryGeneration(110))
    }

    @Test fun filtersCurrentStationRecipeAccordingToAllRequirementsAndFruitQuery() {
        val jam = FarmName("苹果果酱", experience = 10, ingredients = mapOf("apple" to 3))
        val pie = FarmName("果派", experience = 12, ingredients = mapOf("jam" to 1))
        val bread = FarmName("面包", ingredients = mapOf("wheat" to 2))
        val recipes = mapOf("jam" to jam, "pie" to pie, "bread" to bread)
        assertTrue(jam.canCraftNow(10,true,mapOf("apple" to 3L)))
        assertFalse(jam.canCraftNow(9,true,mapOf("apple" to 3L)))
        assertFalse(jam.canCraftNow(10,false,mapOf("apple" to 3L)))
        assertFalse(jam.canCraftNow(10,true,mapOf("apple" to 2L)))
        assertTrue(jam.matchesCraftSearch("苹果",recipes,setOf("apple")))
        assertTrue(pie.matchesCraftSearch("水果加工",recipes,setOf("apple")))
        assertFalse(bread.matchesCraftSearch("水果加工",recipes,setOf("apple")))
        assertTrue(bread.matchesCraftSearch("  ",recipes,emptySet()))
    }

    private fun fixture(): FarmSnapshot {
        val tree = FarmTree("orchard_apple", stage="sapling", feeding=FarmTreeFeeding("tree:one", listOf("compost")))
        return FarmSnapshot(FarmState(coins=500,barn=FarmBarn(consumables=mapOf("compost" to 1))), FarmWeather(1),
            orchard=FarmOrchardState(mapOf("orchard_apple" to FarmTreeSpec("苹果", price=280)), listOf(tree,null)))
    }

    @Test fun confirmationRefusesRefreshedSnapshotAndWrongViewerEvenWithSameTree() {
        val farm = fixture()
        val remove = FarmOrchardRequest(0,"remove")
        assertTrue(farm.matchesOrchardConfirmation(farm,"owner","owner",remove))
        assertFalse(farm.copy().matchesOrchardConfirmation(farm,"owner","owner",remove))
        assertFalse(farm.matchesOrchardConfirmation(farm,"owner","other",remove))
        assertFalse(farm.matchesOrchardConfirmation(farm,null,null,remove))
        assertFalse(farm.validOrchardRequest(FarmOrchardRequest(1,"remove")))
        assertTrue(farm.validOrchardRequest(FarmOrchardRequest(1,"plant",species="orchard_apple")))
        assertFalse(farm.validOrchardRequest(FarmOrchardRequest(0,"plant",species="orchard_apple")))
        assertFalse(farm.copy(state=farm.state.copy(coins=0)).validOrchardRequest(FarmOrchardRequest(1,"plant",species="orchard_apple")))
        val feed=FarmOrchardRequest(0,"fertilize",itemId="compost",feedToken="tree:one")
        assertTrue(farm.validOrchardRequest(feed))
        assertFalse(farm.validOrchardRequest(feed.copy(feedToken="stale")))
        assertFalse(farm.copy(jail=FarmJail(FarmJailCase("x"))).validOrchardRequest(feed))
    }

    @Test fun ambiguousFarmResponsesRequireFreshLedgerBeforeAnotherAction() {
        assertTrue(isFarmDefinitiveRejection(400))
        assertTrue(isFarmDefinitiveRejection(409))
        assertTrue(isFarmDefinitiveRejection(422))
        assertFalse(isFarmDefinitiveRejection(408))
        assertFalse(isFarmDefinitiveRejection(429))
        assertFalse(isFarmDefinitiveRejection(500))
        assertFalse(isFarmDefinitiveRejection(503))
    }
}
