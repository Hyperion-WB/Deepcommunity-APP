package top.deepcommunity.app.ui.home

/** Request/cache identity: no stale filter content or previous-account data. */
internal data class HomeFeedCriteria(
    val feedType: String, val categoryId: Int?, val sort: String, val query: String
) {
    companion object {
        fun of(feedType: String, categoryId: Int?, sort: String, rawQuery: String): HomeFeedCriteria {
            val query = rawQuery.trim()
            return if (feedType == "following" && query.isEmpty()) {
                HomeFeedCriteria("following", null, if (sort == "recent_replies") sort else "", "")
            } else HomeFeedCriteria("recommend", categoryId, sort, query)
        }
    }
}

internal data class HomeFeedKey(val generation: Long, val criteria: HomeFeedCriteria)
internal data class HomeFeedSnapshot<T>(val rows: List<T>, val endReached: Boolean, val fetchedAt: Long, val nextCursor: String? = null) {
    fun fresh(now: Long): Boolean = now - fetchedAt in 0L until 30_000L
}

/** Keep only a handful of first pages and for at most two minutes. */
internal class HomeFeedCache<T>(private val limit: Int = 6) {
    private val pages = LinkedHashMap<HomeFeedKey, HomeFeedSnapshot<T>>(limit, .75f, true)

    fun get(key: HomeFeedKey, now: Long): HomeFeedSnapshot<T>? {
        val value = pages[key] ?: return null
        if (now - value.fetchedAt !in 0L until 120_000L) {
            pages.remove(key)
            return null
        }
        return value
    }

    fun put(key: HomeFeedKey, value: HomeFeedSnapshot<T>) {
        pages[key] = value
        while (pages.size > limit) pages.remove(pages.keys.first())
    }

    fun clear() = pages.clear()
}

internal class HomeFeedRequestOrder {
    private var sequence = 0L
    fun next(): Long = ++sequence
    fun isCurrent(ticket: Long): Boolean = ticket == sequence
}
