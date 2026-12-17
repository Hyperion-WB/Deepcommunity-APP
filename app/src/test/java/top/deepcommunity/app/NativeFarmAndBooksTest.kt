package top.deepcommunity.app

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.*

class NativeFarmAndBooksTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun serverFarmFlagsDriveAvailableNativeActions() {
        val snap = json.decodeFromString<FarmSnapshot>("""{
          "state":{"garden_coins":401,"unlocked_plots":6,"has_greenhouse":true,"greenhouse_plots":4,
          "plots":[{"plot_id":2,"soil_state":"tilled"},{"plot_id":7},{"plot_id":19,"is_greenhouse":true},
          {"plot_id":22,"is_tea_field":true,"crop_id":"tea","progress":100}]},
          "world":{"day":54,"season":"秋","weather":"晴"}
        }""")
        val (tilled, locked, greenhouse, tea) = snap.state.plots
        assertEquals(401, snap.state.coins)
        assertEquals(listOf(FarmAction.Plant), tilled.actions(false, false))
        assertFalse(snap.state.unlocked(locked))
        assertTrue(snap.state.unlocked(greenhouse))
        assertTrue(tea.actions(false, false).isEmpty())
        assertEquals(listOf(FarmAction.Harvest), tea.actions(false, true))
    }

    @Test fun singlePlotPurchaseUsesConfirmedServerPrice() {
        val quote = FarmSowingQuote(missing = 1, unitPrice = 12, cost = 12)
        val order = requireNotNull(quote.buyRequest(5, "white_radish"))
        val wire = json.parseToJsonElement(json.encodeToString(order)).toString()
        assertTrue(wire.contains("\"max_unit_price\":12"))
        assertTrue(wire.contains("\"selected_plots\":[5]"))
        assertNull(quote.copy(missing = 0).buyRequest(5, "white_radish"))
        assertNull(quote.copy(blocked = "库存变化").buyRequest(5, "white_radish"))
    }

    @Test fun batchSowingOnlyOffersUnlockedTilledPlotsAndOrdersExactSeedGap() {
        val farm = FarmSnapshot(world = FarmWeather(1), state = FarmState(unlocked = 4, plots = listOf(
            FarmPlot(0, soil = "tilled"), FarmPlot(1, soil = "tilled", crop = "white_radish"),
            FarmPlot(2, soil = "tilled"), FarmPlot(3), FarmPlot(4, soil = "tilled"),
            FarmPlot(22, tea = true, soil = "tilled"))))
        assertEquals(listOf(0, 2), farm.sowingPlots(FarmZone.Outdoor).map(FarmPlot::id))
        assertEquals(listOf(22), farm.sowingPlots(FarmZone.Tea).map(FarmPlot::id))
        assertTrue(farm.copy(jail = FarmJail(FarmJailCase())).sowingPlots(FarmZone.Outdoor).isEmpty())
        val price = FarmSowingQuote(needed = 2, stock = 1, missing = 1, unitPrice = 12, cost = 12)
        assertEquals(FarmBuyRequest("white_radish", listOf(0, 2), 1, 12), price.buyRequest(listOf(2, 0, 2), "white_radish"))
        assertNull(price.buyRequest(listOf(2), "white_radish"))
        assertNull(price.copy(cost = 14).buyRequest(listOf(0, 2), "white_radish"))
        assertNull(price.copy(missing = 3, cost = 36).buyRequest(listOf(0, 2), "white_radish"))
        val wire = Json { encodeDefaults = true }.encodeToString(FarmPlotSelection(listOf(0, 2), "white_radish"))
        assertEquals(json.parseToJsonElement("""{"plot_ids":[0,2],"crop_id":"white_radish","action":"plant"}"""), json.parseToJsonElement(wire))
    }

    @Test fun warehouseSellsOnlyExactFreshUnreservedWholeLots() {
        val lots = json.decodeFromString<List<FarmStorageLot>>("""[
            {"id":"a","kind":"harvested","item":"apple_normal","count":3,"freshness":0.5},
            {"id":"b","kind":"processed","item":"wheat_flour","count":2,"preserved":true},
            {"id":"c","kind":"harvested","item":"apple_normal","count":4,"reserved":"21:0:0"},
            {"id":"d","kind":"processed","item":"wheat_flour","count":4,"bound":true},
            {"id":"e","kind":"harvested","item":"apple_normal","count":6,"freshness":0.0}]""")
        val selection = lots.saleLines(lots.mapTo(hashSetOf(), FarmStorageLot::id))
        assertEquals(listOf(FarmSaleLine("a", 3), FarmSaleLine("b", 2)), selection)
        assertTrue(lots.keepsSaleSelection(selection))
        assertFalse(lots.drop(1).keepsSaleSelection(selection))
        assertFalse((listOf(lots.first().copy(count = 2)) + lots.drop(1)).keepsSaleSelection(selection))
        val wire = json.encodeToString(FarmSaleRequest(selection, 70))
        assertEquals(json.parseToJsonElement("""{"lots":[{"lot_id":"a","amount":3},{"lot_id":"b","amount":2}],"min_total":70}"""), json.parseToJsonElement(wire))
    }

    @Test fun boundedBookCatalogDoesNotLoseBookmarksOrSavedChapter() {
        val meta = json.decodeFromString<BookDetailDto>("""{"id":"book","chapter_count":1200,"following":true,"position":{"post_id":"chapter1105","number":1105,"paragraph":5},"chapters":[{"id":"first","title":"开篇","number":1}],"bookmark_ids":["first"]}""")
        assertEquals(1200, meta.chapterCount)
        assertTrue(meta.following)
        assertEquals("chapter1105", meta.position?.postId)
        assertEquals(listOf("first"), meta.bookmarkIds)
        val page = json.decodeFromString<BookChapterPage>("""{"page":28,"total":1200,"chapters":[{"id":"chapter1105","number":1105}],"bookmark_ids":[]}""")
        assertEquals(1105, page.chapters.single().number)
        assertEquals(28, page.page)
    }
}
