package top.deepcommunity.app.core.common

/** Monotonic, only successful reads mark freshness. No persistence across accounts. */
internal fun retainedReadFresh(now: Long, fetchedAt: Long?, ttlMs: Long = 30_000L): Boolean =
    fetchedAt != null && now - fetchedAt in 0L until ttlMs

/** Removal changes server offset pages. Revisit one overlapping page before requesting new rows. */
internal fun retainedPageAfterRemoval(page: Int, removedFromRows: Boolean): Int =
    if (removedFromRows) (page - 1).coerceAtLeast(0) else page

/** Short-lived, process-only result cache. Reject oversized snapshots rather than
 * caching a truncated list with a mismatched page cursor. */
internal class RetainedPageCache<K, V>(
    private val maxEntries: Int = 4,
    private val maxRows: Int = 80,
    private val ttlMs: Long = 30_000L
) {
    private data class Entry<V>(val value: V, val at: Long)
    private val entries = LinkedHashMap<K, Entry<V>>(maxEntries, .75f, true)

    fun get(key: K, now: Long): V? {
        val entry = entries[key] ?: return null
        if (!retainedReadFresh(now, entry.at, ttlMs)) {
            entries.remove(key)
            return null
        }
        return entry.value
    }

    fun put(key: K, value: V, rows: Int, now: Long) {
        if (rows > maxRows) {
            entries.remove(key)
            return
        }
        entries[key] = Entry(value, now)
        while (entries.size > maxEntries) entries.remove(entries.keys.first())
    }

    fun clear() = entries.clear()
}
