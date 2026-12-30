package top.deepcommunity.app.ui.farm

import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.FarmStorageLot

class ScopedProductSaleTest {
    @Test fun selectedProductsKeepAllEligibleLotsWithoutUnitOrLotLimit() {
        val rows = (1..1501).map { FarmStorageLot("a$it", "harvested", "carrot", 4, expiresAt = 1000) }
        val lots = rows + listOf(
            FarmStorageLot("cold", "harvested", "carrot", 90, expiresAt = 1000, cold = true),
            FarmStorageLot("expired", "harvested", "carrot", 7, expiresAt = 90),
            FarmStorageLot("reserved", "harvested", "carrot", 13, reserved = "recipe", expiresAt = 1000),
            FarmStorageLot("other", "processed", "pepper", 5, expiresAt = 1000),
        )
        val quote = scopedPreview(lots, FarmBarnFilter.Ambient, 100, setOf("carrot"))!!
        assertEquals("fresh", quote.scope)
        assertEquals(1, quote.items.size)
        assertEquals(6004L, quote.items.single().amount)
        val records = rows.map { "${it.id}:4:0:harvested:0" }.sorted().joinToString("\n")
        val digest = MessageDigest.getInstance("SHA-256").digest(records.toByteArray())
            .joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
        assertEquals(digest, quote.items.single().digest)
    }

    @Test fun selectionIsExactAndCannotSilentlyIncludeOtherProductsOrFallbackToAll() {
        val lots = listOf(
            FarmStorageLot("a", "harvested", "carrot", 3, expiresAt = 1000),
            FarmStorageLot("b", "processed", "pepper", 5, expiresAt = 1000),
        )
        assertEquals(setOf("carrot", "pepper"), scopedPreview(lots, FarmBarnFilter.Ambient, 100,
            setOf("carrot", "pepper"))!!.items.map { it.item_id }.toSet())
        assertNull(scopedPreview(lots, FarmBarnFilter.Ambient, 100, emptySet()))
        assertNull(scopedPreview(lots, FarmBarnFilter.Ambient, 100, setOf("carrot", "gone")))
        assertNull(scopedPreview(lots, FarmBarnFilter.All, 100, setOf("carrot")))
    }
}
