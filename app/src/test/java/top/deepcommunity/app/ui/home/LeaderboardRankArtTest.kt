package top.deepcommunity.app.ui.home

import org.junit.Assert.*
import org.junit.Test

class LeaderboardRankArtTest {
    @Test fun allThreeBoardsHaveIndependentTopFiveAssetPaths() {
        val keys = listOf("total", "early", "active")
        val assets = (0..2).flatMap { board ->
            (1..5).map { rank ->
                val url = rankArtPath(board, rank)
                assertEquals("file:///android_asset/rank-art/${keys[board]}-$rank.webp", url)
                url
            }
        }
        assertEquals(15, assets.distinct().size)
        assertNull(rankArtPath(0, 6))
        assertNull(rankArtPath(0, 0))
        assertNull(rankArtPath(-1, 1))
        assertNull(rankArtPath(3, 1))
    }
}
