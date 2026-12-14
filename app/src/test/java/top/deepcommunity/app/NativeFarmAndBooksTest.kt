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

    @Test fun buyingFromSowingPreviewUsesConfirmedServerPriceAndNoMultiPlotUpgrade() {
        val quote = FarmSowingQuote(missing = 1, unitPrice = 12, cost = 12)
        val order = requireNotNull(quote.buyRequest(5, "white_radish"))
        val wire = json.parseToJsonElement(json.encodeToString(order)).toString()
        assertTrue(wire.contains("\"max_unit_price\":12"))
        assertTrue(wire.contains("\"selected_plots\":[5]"))
        assertNull(quote.copy(missing = 0).buyRequest(5, "white_radish"))
        assertNull(quote.copy(blocked = "库存变化").buyRequest(5, "white_radish"))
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
