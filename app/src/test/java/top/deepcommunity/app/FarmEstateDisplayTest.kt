package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.farm.*

class FarmEstateDisplayTest {
    private fun item(id: String, group: String, effect: String = group) =
        FarmEstateItem(id, "museum", 50000, buffs = listOf(FarmEstateBuff(effect, group, effect, 2)))
    private val catalog = mapOf("one" to item("one","growth"), "two" to item("two","growth"),
        "water" to item("water","water"), "fountain" to item("fountain","water","auto_water"),
        "pest" to item("pest","pest"), "fresh" to item("fresh","freshness"))
    @Test fun sameCategoryReplacesAndFourthCategoryIsNotAdded() {
        fun add(rows: List<FarmEstateChoice>, id: String) = chooseEstateDisplay(rows,id,catalog.getValue(id).buffs.single(),catalog,3)
        var rows = add(emptyList(),"one")
        rows = add(rows,"water")
        rows = add(rows,"pest")
        assertEquals(3, rows.size)
        assertEquals(rows, add(rows,"fresh"))
        rows = add(rows,"two")
        assertFalse(rows.any { it.itemId == "one" })
        assertTrue(rows.any { it.itemId == "two" })
        rows = add(rows,"fountain")
        assertFalse(rows.any { it.itemId == "water" })
        assertTrue(rows.any { it.effect == "auto_water" })
        assertEquals(2, add(rows,"fountain").size)
    }
}