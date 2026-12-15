package top.deepcommunity.app.ui.notification

enum class InboxCategory(val title: String, val wire: String?) {
    ALL("全部", null), INTERACTION("互动", "interaction"), FOLLOW("关注", "follow"),
    SYSTEM("系统", "system"), CHAT("聊天", "chat"), FARM("菜园", "farm")
}

internal data class InboxPageKey(val category: InboxCategory, val page: Int)

internal data class InboxCachedPage<T>(val rows: List<T>, val hasMore: Boolean, val seenAt: Long)

/** Process-local only. Never infer a filtered page from the mixed All page. */
internal class InboxPageCache<T>(
    private val capacity: Int = 8,
    private val freshForMs: Long = 25_000L,
    private val keepForMs: Long = 180_000L
) {
    private val slots = LinkedHashMap<InboxPageKey, InboxCachedPage<T>>(capacity, .75f, true)

    fun put(key: InboxPageKey, value: InboxCachedPage<T>) {
        slots[key] = value
        if (slots.size > capacity) slots.remove(slots.entries.first().key)
    }

    fun find(key: InboxPageKey, now: Long): InboxCachedPage<T>? {
        val value = slots[key] ?: return null
        if (now - value.seenAt in 0..keepForMs) return value
        slots.remove(key)
        return null
    }

    fun fresh(value: InboxCachedPage<T>, now: Long): Boolean = now - value.seenAt in 0..freshForMs

    fun clear() = slots.clear()
}

/** Cancel is advisory for network I/O. Never let an older request commit or
 * clear the progress state for a newer selection, even if its response lands. */
internal class InboxRequestOrder {
    private var version = 0L
    fun next(): Long = ++version
    fun isCurrent(ticket: Long): Boolean = ticket == version
}
