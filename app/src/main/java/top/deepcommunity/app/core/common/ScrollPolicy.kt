package top.deepcommunity.app.core.common

/** Distance, not the number of pixels in a single frame, drives the floating bar. */
internal class ScrollPolicy(private val threshold: Float) {
    private var distance = 0f

    fun afterScroll(consumedY: Float, unconsumedY: Float, visible: Boolean): Boolean {
        if (unconsumedY != 0f) {
            distance = 0f
            return true
        }
        if (consumedY == 0f) return visible
        if (distance * consumedY < 0f) distance = 0f
        distance = (distance + consumedY).coerceIn(-threshold, threshold)
        return when {
            distance <= -threshold -> false
            distance >= threshold / 2 -> true
            else -> visible
        }
    }
}

/** Pagination can overlap when new content arrives between page requests. */
internal fun <T> mergeUnique(
    existing: List<T>,
    page: List<T>,
    key: (T) -> String
): List<T> {
    val ids = existing.mapTo(HashSet(existing.size + page.size), key)
    return existing + page.filter { ids.add(key(it)) }
}

internal fun messageIndex(index: Int, hasHistory: Boolean): Int =
    index + if (hasHistory) 1 else 0
