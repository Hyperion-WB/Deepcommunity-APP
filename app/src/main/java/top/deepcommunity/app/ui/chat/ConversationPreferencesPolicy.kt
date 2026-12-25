package top.deepcommunity.app.ui.chat

internal enum class ConversationKind { DIRECT, GROUP }

internal data class ConversationKey(val kind: ConversationKind, val id: String)

internal data class ConversationMutes(val groups: List<String>, val convs: List<String>) {
    fun contains(key: ConversationKey): Boolean = key.id in ids(key.kind)

    fun change(key: ConversationKey, mute: Boolean): ConversationMutes? {
        val before = ids(key.kind)
        if ((key.id in before) == mute) return this
        // The website PUT replaces both lists. Don't evict unrelated entries or
        // silently trim the other kind just to fit the server's limit.
        if (mute && before.size >= 100) return null
        val after = if (mute) before + key.id else before.filterNot { it == key.id }
        return if (key.kind == ConversationKind.GROUP) copy(groups = after) else copy(convs = after)
    }

    private fun ids(kind: ConversationKind) = if (kind == ConversationKind.GROUP) groups else convs
}

/** Pin order is stable within the pinned and unpinned sections. */
internal fun <T> pinConversations(rows: List<T>, pinned: Set<String>, id: (T) -> String): List<T> =
    if (pinned.isEmpty()) rows else rows.sortedBy { id(it) !in pinned }

/** A tiny accidental drag or a rightward pager gesture never opens the row menu. */
internal fun conversationActionSwipe(distance: Float, threshold: Float): Boolean =
    threshold > 0f && distance.isFinite() && distance <= -threshold
