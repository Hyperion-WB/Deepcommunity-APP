package top.deepcommunity.app.ui.home

/** Coordinates only. A new response may reorder or remove a card, so never use
 * an old index to stand in for a missing post, nor fetch pages just to find it. */
internal class FeedViewportHistory<K>(private val limit: Int = 5) {
    private val marks = LinkedHashMap<K, Pair<String, Int>>(8, .75f, true)

    fun record(key: K, id: String, offset: Int) {
        if (id.isBlank() || offset < 0) return
        marks[key] = id to offset
        while (marks.size > limit.coerceAtLeast(1)) marks.remove(marks.keys.first())
    }

    fun resolve(key: K, indexOf: (String) -> Int): Pair<Int, Int> {
        val mark = marks[key] ?: return 0 to 0
        val index = indexOf(mark.first)
        return if (index >= 0) index to mark.second else 0 to 0
    }

    fun clear() = marks.clear()
}

internal fun needsSearchSubmission(same: Boolean, inFlight: Boolean, page: Int, failed: Boolean): Boolean =
    !same || (!inFlight && (failed || page == 0))
