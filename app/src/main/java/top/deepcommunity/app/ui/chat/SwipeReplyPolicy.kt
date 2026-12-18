package top.deepcommunity.app.ui.chat

import kotlin.math.max

internal data class SwipeReplyDrag(val distance: Float = 0f, val signaled: Boolean = false) {
    fun progress(threshold: Float): Float = (distance / max(1f, threshold)).coerceIn(0f, 1f)

    fun advance(deltaTowardReply: Float, threshold: Float): SwipeReplyDrag {
        val limit = max(1f, threshold)
        val next = (distance + deltaTowardReply).coerceIn(0f, limit * 2f)
        return SwipeReplyDrag(next, signaled || next >= limit)
    }

    fun canReply(threshold: Float): Boolean = distance >= max(1f, threshold)

    fun shift(threshold: Float): Float {
        val limit = max(1f, threshold)
        return distance.coerceAtMost(limit) + (distance - limit).coerceAtLeast(0f) * .24f
    }
}
