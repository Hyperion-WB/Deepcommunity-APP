package top.deepcommunity.app.ui.geng

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GengGameDesignTest {
    @Test fun gameShellKeepsFiveExistingRoutesInStableOrder() {
        assertEquals(listOf("campaign", "team", "recruit", "operations", "community"), gengDestinations.map { it.key })
        assertEquals(5, gengDestinations.map { it.icon }.toSet().size)
        assertTrue(gengDestinations.all { it.title.isNotBlank() && it.chapter.isNotBlank() })
    }

    @Test fun progressCannotOverrunOrDivideByZero() {
        assertEquals(0f, gengProgress(99, 0), 0f)
        assertEquals(0f, gengProgress(-1, 50), 0f)
        assertEquals(.5f, gengProgress(25, 50), .0001f)
        assertEquals(1f, gengProgress(Int.MAX_VALUE, 60), 0f)
        assertEquals(0f, gengProgress(5, -1), 0f)
    }

    @Test fun rarityColorsHaveStableDistinctKeysAndNeutralFallback() {
        assertEquals(4, listOf("SP", "SSR", "SR", "R").map(::gengRarityAccent).toSet().size)
        assertEquals(gengRarityAccent("SSR"), gengRarityAccent("ssr"))
        assertEquals(Color(0xFFC5C3AC), gengRarityAccent(""))
    }
}
