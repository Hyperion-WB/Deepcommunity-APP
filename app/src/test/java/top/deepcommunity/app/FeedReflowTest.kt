package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.home.FeedFrame
import top.deepcommunity.app.ui.home.FeedReflow

class FeedReflowTest {
    @Test fun waveDelayIsBoundedAndEndsForEveryCard() {
        for (rank in 0..25) {
            val start = rank.coerceAtMost(FeedReflow.MAX_RANK) * FeedReflow.STEP_MS
            assertEquals(0f, FeedReflow.localProgress(start.toFloat(), rank), 0f)
            assertTrue(FeedReflow.localProgress(start + 12f, rank) > 0f)
            assertEquals(1f, FeedReflow.localProgress(FeedReflow.TOTAL_MS.toFloat(), rank), 0f)
        }
    }

    @Test fun scrollAnchorCapsOnlyWhenCardsBecomeShorter() {
        assertEquals(40, FeedReflow.anchorOffset(40, 46, toCompact = true))
        assertEquals(46, FeedReflow.anchorOffset(180, 46, toCompact = true))
        assertEquals(180, FeedReflow.anchorOffset(180, 46, toCompact = false))
        assertEquals(0, FeedReflow.anchorOffset(-3, 46, toCompact = false))
    }

    @Test fun samePostInterpolatesBetweenExactBoundsInBothDirections() {
        val list = FeedFrame(0f, -53f, 400f, 181f)
        val tile = FeedFrame(214f, 148f, 188f, 218f)
        for ((from, to) in listOf(list to tile, tile to list)) {
            val first = FeedReflow.transform(from, to, 0f)
            assertEquals(from.x, to.x + first.x, 1e-4f)
            assertEquals(from.y, to.y + first.y, 1e-4f)
            assertEquals(from.width, to.width * first.sx, 1e-4f)
            assertEquals(from.height, to.height * first.sy, 1e-4f)
            val last = FeedReflow.transform(from, to, 1f)
            assertEquals(0f, last.x, 0f)
            assertEquals(0f, last.y, 0f)
            assertEquals(1f, last.sx, 0f)
            assertEquals(1f, last.sy, 0f)
        }
    }

    @Test fun onePhotoTracksTopBannerAndRightOrLeftThumbnailWithoutDoubleScaling() {
        for (rtl in listOf(false, true)) for (reversed in listOf(false, true)) {
            val from = if (reversed) FeedFrame(196f, 40f, 175f, 228f) else FeedFrame(0f, 116f, 380f, 176f)
            val to = if (reversed) FeedFrame(0f, 116f, 380f, 176f) else FeedFrame(196f, 40f, 175f, 228f)
            val a = FeedReflow.photo(from.width, reversed, rtl, 1.2f)
            val b = FeedReflow.photo(to.width, !reversed, rtl, 1.2f)
            for (stage in 0..16) {
                val p = stage / 16f
                fun mix(x: Float, y: Float) = x + (y - x) * p
                val card = FeedReflow.transform(from, to, p)
                val image = FeedReflow.photoTransform(a, b, card, p)
                assertEquals(mix(from.x + a.x, to.x + b.x), to.x + card.x + (b.x + image.x) * card.sx, 0.0002f)
                assertEquals(mix(from.y + a.y, to.y + b.y), to.y + card.y + (b.y + image.y) * card.sy, 0.0002f)
                assertEquals(mix(a.width, b.width), b.width * image.sx * card.sx, 0.0002f)
                assertEquals(mix(a.height, b.height), b.height * image.sy * card.sy, 0.0002f)
            }
        }
    }

    @Test fun criticalSpringApproachesRestWithoutOvershoot() {
        var previous = 0f
        for (step in 0..100) {
            val value = FeedReflow.dampedProgress(step / 100f)
            assertTrue(value in previous..1f)
            previous = value
        }
        assertEquals(1f, previous, 0f)
    }
}
