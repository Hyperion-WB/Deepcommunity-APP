package top.deepcommunity.app.ui.home

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

internal data class FeedFrame(val x: Float, val y: Float, val width: Float, val height: Float)
internal data class FeedTransform(val x: Float, val y: Float, val sx: Float, val sy: Float)

/** One visible wave. No animation or new list identity for ordinary scrolling. */
internal object FeedReflow {
    const val STEP_MS = 34
    const val MAX_RANK = 4
    const val CARD_MS = 248
    const val TOTAL_MS = CARD_MS + STEP_MS * MAX_RANK

    fun localProgress(ms: Float, rank: Int): Float =
        ((ms - rank.coerceIn(0, MAX_RANK) * STEP_MS) / CARD_MS).coerceIn(0f, 1f)

    // Critically damped spring response (zero bounce). Normalization
    // makes the exact text/card bounds line up at the end of the wave.
    fun dampedProgress(fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f)
        if (f == 0f || f == 1f) return f
        val t = 6f * f
        return ((1f - (1f + t) * exp(-t)) / (1f - 7f * exp(-6f))).coerceIn(0f, 1f)
    }

    fun anchorOffset(offset: Int, barHeight: Int, toCompact: Boolean): Int =
        if (toCompact) min(max(0, offset), barHeight) else max(0, offset)

    fun transform(from: FeedFrame, to: FeedFrame, progress: Float): FeedTransform =
        FeedTransform(
            (from.x - to.x) * (1f - progress),
            (from.y - to.y) * (1f - progress),
            lerp(from.width / to.width.coerceAtLeast(1f), 1f, progress),
            lerp(from.height / to.height.coerceAtLeast(1f), 1f, progress)
        )

    /** Positions relative to the measured outer card, including card padding. */
    fun photo(cardWidth: Float, compact: Boolean, rtl: Boolean, dp: Float): FeedFrame {
        val inset = 12f * dp
        val innerWidth = (cardWidth - 2f * inset).coerceAtLeast(1f)
        val pictureWidth = if (compact) innerWidth else minOf(98f * dp, innerWidth * 0.33f)
        return FeedFrame(
            if (compact || rtl) inset else cardWidth - inset - pictureWidth,
            inset, pictureWidth, if (compact) CompactFeedPolicy.MEDIA_DP * dp else 78f * dp
        )
    }

    /** Cancel the parent's temporary scale for the independent image trajectory. */
    fun photoTransform(from: FeedFrame, to: FeedFrame, parent: FeedTransform, p: Float): FeedTransform =
        FeedTransform(
            lerp(from.x, to.x, p) / parent.sx - to.x,
            lerp(from.y, to.y, p) / parent.sy - to.y,
            lerp(from.width, to.width, p) / (parent.sx * to.width.coerceAtLeast(1f)),
            lerp(from.height, to.height, p) / (parent.sy * to.height.coerceAtLeast(1f))
        )

    private fun lerp(a: Float, b: Float, p: Float) = a + (b - a) * p
}
