package top.deepcommunity.app

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.*
import top.deepcommunity.app.ui.farm.*

class NativeFarmModulesTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun readsCatalogsGeneratedByTheRealBackendServiceFunctions() {
        val source = requireNotNull(javaClass.getResource("/farm-backend-fixture.json")).readText()
        val farm = json.decodeFromString<FarmSnapshot>(source)
        assertTrue(requireNotNull(farm.river).fish.size > 10)
        assertTrue(requireNotNull(farm.estate).catalog.size > 20)
        val orchard = requireNotNull(farm.orchard)
        assertTrue(orchard.plots.size >= 4)
        assertEquals("orchard_apple", orchard.plots.first()?.species)
        assertTrue(orchard.plots.first()?.feeding?.token.orEmpty().isNotBlank())
    }

    @Test fun upgradedFarmReadsOneSnapshotAndRetainsFeedAndOrderGuards() {
        val farm = json.decodeFromString<FarmSnapshot>("""{
          "state":{"garden_coins":105,"estate_reserve":843021,"workshop_slots":[null,{"recipe_id":"wheat_bread","name":"小麦面包","finish_at":19100}],
            "stations":{"drying":[null,null,null]},"equipment":["drying_rack"],"order_round":1,
            "orders":[{"title":"简单","crop_id":"white_radish","amount":3,"reward":40}]},
          "world":{"day":6,"season":"春"},"server_time":19000,
          "orchard":{"catalog":{"orchard_apple":{"name":"苹果","harvest":"秋","price":280,"first_harvest_in":18}},
            "plots":[null,{"species":"orchard_apple","stage":"sapling","grow_days":2,"feeding":{"token":"tree:0","choices":["compost"]}}]},
          "river":{"fish":{"carp":{"name":"草鱼","seasons":"春夏","diet":"plant"},"minnow":{"name":"白条鱼","seasons":"春夏秋","diet":"mixed"},"tilapia":{"name":"罗非鱼","seasons":"夏","diet":"plant"}},
            "baits":{"bait_ordinary":{"name":"普通饵料","diet":null,"price":8},"bait_grass":{"name":"青草团","diet":"plant","price":12}},
            "cast":{"id":"fixture","ready":19003,"expires":19023}},
          "preferences":{"visitor_mode":"help","weather_notices":false},
          "shop":{"land":{"kind":"land","coins":95},"fireworks":{"kind":"fireworks","coins":0}},
          "estate":{"catalog":{"museum_seed":{"kind":"exhibit","price":50000,"name":"第一袋种子"}}}
        }""")
        assertEquals(843021L, farm.state.estateReserve)
        assertEquals(3, farm.state.nativeWorkSlots("drying").size)
        assertTrue(farm.state.nativeWorkSlots("mill").isEmpty())
        assertEquals("wheat_bread", farm.state.workshopSlots[1]?.recipeId)
        assertEquals("white_radish", farm.state.orders.single().cropId)
        val orchard = requireNotNull(farm.orchard)
        assertNull(orchard.plots.first())
        val tree = requireNotNull(orchard.plots[1])
        val stock = mapOf("compost" to 1, "fertilizer_yield" to 1)
        val order = requireNotNull(tree.feedingOrder(1, "compost", stock, false))
        assertTrue(json.encodeToString(order).contains("\"feed_token\":\"tree:0\""))
        assertNull(tree.feedingOrder(1, "fertilizer_yield", stock, false))
        assertNull(tree.feedingOrder(1, "compost", stock, true))
        val river = requireNotNull(farm.river)
        assertEquals(19003L, river.cast?.ready)
        assertEquals(setOf("carp", "minnow"), river.catchable("春", "bait_ordinary"))
        assertEquals(setOf("carp"), river.catchable("春", "bait_grass"))
        assertEquals(19004L, farm.nowSeconds(farm.receivedAtNanos + 4_000_000_000L))
        assertEquals("help", farm.preferences?.visitorMode)
        assertEquals(95, farm.shop.getValue("land").purchase("land", 1, 105, 0)?.maxUnitPrice)
        assertNull(farm.shop.getValue("land").purchase("land", 2, 300, 0))
        assertNull(farm.shop.getValue("fireworks").purchase("fireworks", 1, 300, 0))
    }

    @Test fun rejectsOutdatedOrIneligibleInputsForNewFarmMutations() {
        val base = FarmSnapshot(FarmState(unlocked = 2, barn = FarmBarn(consumables = mapOf("compost" to 2, "insecticide" to 1))), FarmWeather(1),
            storage = listOf(
                FarmStorageLot("a", "harvested", "wheat_normal", 2, expiresAt = 108),
                FarmStorageLot("rare", "harvested", "wheat_gold", 9),
                FarmStorageLot("giant", "harvested", "wheat_normal", 9, giant = true),
                FarmStorageLot("held", "harvested", "wheat_normal", 4, reserved = "1:0:2"),
                FarmStorageLot("old", "harvested", "wheat_normal", 9, expiresAt = 98)),
            river = FarmRiverState(creel = listOf(
                RiverCatch("b", "carp", "normal", 30, 9), RiverCatch("a", "carp", "normal", 30, 9),
                RiverCatch("c", "carp", "gold", 33, 8))))
        assertEquals(2L, base.normalIngredientUnits("wheat", 100))
        assertEquals(6L, base.normalIngredientUnits("wheat", 100, "1:0:2"))
        val fish = FarmCoopRole("builder", "河湾鲜鱼", "fish", "fish_normal", goal = 4, limit = 2)
        assertEquals(listOf("a", "b"), base.coopDelivery(12, fish, 2, 100)?.fishIds)
        assertNull(base.coopDelivery(12, fish, 3, 100))
        assertNull(base.coopDelivery(12, fish.copy(total = 4), 1, 100))
        val plot = FarmPlot(0, crop = "wheat", compostUsed = true, treatmentWindows = mapOf("insecticide" to listOf(listOf(90L, 101L))))
        assertTrue(base.plotSupplies(plot, 100).isEmpty())
        assertEquals(listOf(PlotSupply("insecticide", "treat")), base.plotSupplies(plot, 102))
        assertTrue(base.plotSupplies(plot.copy(id = 9), 102).isEmpty())
        val empty = json.decodeFromString<NativeNeighborPage>("""{"neighbors":[],"offset":0,"has_more":false,"restriction":"今日次数用完"}""")
        assertEquals("今日次数用完", empty.restriction)
        assertTrue(empty.neighbors.isEmpty())
    }
}
