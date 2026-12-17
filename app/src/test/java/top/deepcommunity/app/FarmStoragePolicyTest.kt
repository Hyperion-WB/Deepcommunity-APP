package top.deepcommunity.app

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.FarmSaleLine
import top.deepcommunity.app.data.model.FarmSnapshot
import top.deepcommunity.app.data.model.FarmStorageLot
import top.deepcommunity.app.data.model.saleLines
import top.deepcommunity.app.ui.farm.*

class FarmStoragePolicyTest {
    private val clock = 1_880_000_000L
    private fun lot(id: String = "a", deadline: Long? = clock + 60, count: Int = 1) =
        FarmStorageLot(id, "harvested", "carrot_normal", count, expiresAt = deadline, freshness = .8)

    @Test fun expiryBoundaryUsesServerClockAndActualDeadline() {
        assertEquals(LotExpiry.Near, lot(deadline = clock + NEAR_EXPIRY_SECONDS).expiryAt(clock))
        assertEquals(LotExpiry.Fresh, lot(deadline = clock + NEAR_EXPIRY_SECONDS + 1).expiryAt(clock))
        assertEquals(LotExpiry.Lapsed, lot(deadline = clock).expiryAt(clock))
        assertEquals(LotExpiry.Unknown, lot(deadline = null).expiryAt(clock))
        assertEquals(LotExpiry.Lapsed, lot().copy(freshness = 0.0).expiryAt(clock))
        assertEquals("不足 1 分钟到期", farmExpiryText(clock + 20, clock))
        assertEquals("约 4 天 0 小时到期", farmExpiryText(clock + 4 * 86_400, clock))
        assertTrue(lot().copy(cold = true).matchesBarn(FarmBarnFilter.Cold, clock))
        assertFalse(lot().copy(cold = true).matchesBarn(FarmBarnFilter.Ambient, clock))
    }

    @Test fun removesOnlyExpiredOrChangedSelectionAndDoesNotIncreaseQuantity() {
        val original = listOf(lot("first"), lot("kept", clock + 120), lot("changed", clock + 150))
        val selected = original.saleLines(original.mapTo(hashSetOf(), FarmStorageLot::id), clock)
        assertEquals(3, selected.size)
        val changed = original.dropLast(1) + lot("changed", clock + 150, count = 2)
        assertEquals(listOf(FarmSaleLine("kept", 1)), changed.unchangedSaleLines(selected, clock + 60))
        assertFalse(lot(deadline = clock).matchesBarn(FarmBarnFilter.Near, clock))
        assertTrue(lot(deadline = clock).matchesBarn(FarmBarnFilter.Spoiled, clock))
    }

    @Test fun decodesSpoiledCountsAndRequiresExplicitPreviewOnWire() {
        val snapshot = Json.decodeFromString<FarmSnapshot>("""{
          "state":{"spoiled":{"harvested:carrot_normal":503,"processed:juice":0,"unknown:name":3}},
          "world":{"day":54,"season":"秋","weather":"晴"},"server_time":1880000000
        }""")
        val row = snapshot.state.spoiled.farmSpoiledItems().single()
        assertEquals("carrot_normal", row.item)
        assertNull(row.recycleLine(501, 503))
        assertNull(row.recycleLine(500, 499))
        val line = requireNotNull(row.recycleLine(500, 503))
        val preview = Json.parseToJsonElement(Json.encodeToString(FarmRecyclePreview(listOf(line), true))).jsonObject
        assertTrue(preview.getValue("preview").jsonPrimitive.boolean)
        val execution = Json.parseToJsonElement(Json.encodeToString(FarmRecycleRequest(listOf(line), 13))).jsonObject
        assertFalse("preview" in execution)
        assertEquals(13, execution.getValue("min_total").jsonPrimitive.int)
        assertFalse(FarmRecycleQuote(101, 100).canConfirm())
        assertFalse(FarmRecycleQuote(0, 100).canConfirm())
        assertTrue(FarmRecycleQuote(13, 100).canConfirm())
    }
}
