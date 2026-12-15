package top.deepcommunity.app.ui.post

internal data class ArticleRailFit(val inlineSlots: Int, val actionsDp: Float)

/** Protect the write button and 48dp action cells. Use an overflow entry,
 * never reduce the hit targets to cram long labels into the rail. */
internal fun articleRailFit(widthDp: Float, fontScale: Float): ArticleRailFit {
    val room = (widthDp - 56f).coerceAtLeast(0f)
    val slots = when {
        room >= 192f && fontScale < 1.30f -> 4
        room >= 144f -> 3
        else -> 2
    }
    val ideal = if (slots == 4) widthDp * .61f else slots * 48f
    val actionWidth = minOf(room, ideal.coerceIn(slots * 48f, 256f))
    return ArticleRailFit(slots, actionWidth)
}
