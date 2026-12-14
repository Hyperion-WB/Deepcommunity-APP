package top.deepcommunity.app.ui.home

import kotlin.math.max

/**
 * Both columns reserve the same media and copy slots. Copy height follows the
 * user's font setting, never the presence of a photo, badge or excerpt.
 */
internal object CompactFeedPolicy {
    const val MEDIA_DP = 92f
    const val GUTTER_DP = 9f
    const val PRESS_SCALE = 0.973f

    fun bodyHeightDp(fontScale: Float): Float {
        val s = if (fontScale.isFinite()) max(1f, fontScale) else 1f
        val author = max(30f, 20f * s)
        val badge = 17f * s
        val headline = 2f * 22f * s
        val excerpt = 2f * 18f * s
        val actions = max(40f, 20f * s + 8f)
        return author + badge + headline + excerpt + actions + 33f
    }

    fun sheen(scale: Float): Float =
        (0.095f * (1f - scale) / (1f - PRESS_SCALE)).coerceIn(0f, 0.095f)
}
