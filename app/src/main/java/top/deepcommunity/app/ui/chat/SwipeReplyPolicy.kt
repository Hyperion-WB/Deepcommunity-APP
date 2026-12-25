package top.deepcommunity.app.ui.chat

import kotlin.math.abs
import kotlin.math.max

internal data class SwipeReplyDrag(
    val distance: Float = 0f,
    val signaled: Boolean = false,
    private val carriedShift: Float = 0f,
    private val carriedProgress: Float = 0f,
    private val travel: Float = 0f,
) {
    fun progress(threshold: Float): Float = (distance / max(1f, threshold)).coerceIn(0f, 1f)

    fun advance(deltaTowardReply: Float, threshold: Float): SwipeReplyDrag {
        val limit = max(1f, threshold)
        val next = (distance + deltaTowardReply).coerceIn(0f, limit * 2f)
        return copy(distance = next, signaled = signaled || next >= limit,
            travel = (travel + abs(deltaTowardReply)).coerceAtMost(limit))
    }

    fun canReply(threshold: Float): Boolean = distance >= max(1f, threshold)

    fun shift(threshold: Float): Float {
        val limit = max(1f, threshold)
        return distance.coerceAtMost(limit) + (distance - limit).coerceAtLeast(0f) * .24f
    }
    // A second finger drag may catch a bubble already returning to its place.
    // Preserve its visible position but never count the old gesture as new input.
    fun visualProgress(threshold: Float): Float =
        maxOf(progress(threshold), carriedProgress * (1f - progressTravel(threshold)))

    fun visualShift(threshold: Float): Float =
        (shift(threshold) + carriedShift * (1f - progressTravel(threshold)))
            .coerceAtMost(max(1f, threshold) * 1.24f)

    private fun progressTravel(threshold: Float) = (travel / max(1f, threshold)).coerceIn(0f, 1f)

    companion object {
        fun regrab(shift: Float, progress: Float): SwipeReplyDrag =
            SwipeReplyDrag(carriedShift = shift.coerceAtLeast(0f),
                carriedProgress = progress.coerceIn(0f, 1f))
    }
}
