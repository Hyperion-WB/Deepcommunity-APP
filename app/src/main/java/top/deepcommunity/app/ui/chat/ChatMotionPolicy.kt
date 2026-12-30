package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.data.model.ChatMessageDto

internal fun pendingTimelineKey(clientId: String): String = "local:" + clientId
internal fun chatTimelineKey(row: ChatMessageDto, account: String?): String =
    if (account != null && row.senderId == account && !row.clientMsgId.isNullOrBlank())
        pendingTimelineKey(row.clientMsgId)
    else "server:" + row.id

internal fun Set<String>.takeLastChatArrivals(): Set<String> = toList().takeLast(8).toSet()


/** A passive refresh can wait; actionable failures always remain discoverable. */
internal fun chatOverlayStatus(status: ChatRealtimeSync, showingUnread: Boolean): ChatRealtimeSync =
    if (showingUnread && status == ChatRealtimeSync.Syncing) ChatRealtimeSync.Idle else status

internal fun showChatReturnToLatest(lastVisible: Int, total: Int, canScrollForward: Boolean): Boolean =
    lastVisible in 0 until total && canScrollForward


internal fun shouldFollowChatArrival(
    scrolling: Boolean,
    atPhysicalEnd: Boolean,
    oldTailKey: String?,
    renderedOldTailEnd: Int?,
    viewportContentEnd: Int,
    layoutEmpty: Boolean,
    overlayBlocked: Boolean = false,
): Boolean {
    if (scrolling || overlayBlocked) return false
    if (atPhysicalEnd) return true
    if (oldTailKey == null) return layoutEmpty
    // A new layout may already report scrollable content below the old end.
    // Follow only if the exact old tail was still fully visible.
    return renderedOldTailEnd != null && renderedOldTailEnd <= viewportContentEnd + 1
}

internal data class ChatTimelineEdge(val renderedCount: Int, val tailKey: String?)

/** LazyListState can temporarily report no forward scroll during a modal/IME
 * remeasure. Only the measured generation and its actual tail prove the end. */
internal fun isMeasuredChatTail(
    edge: ChatTimelineEdge,
    measuredCount: Int,
    lastVisibleKey: String?,
    canScrollForward: Boolean,
): Boolean = !canScrollForward && measuredCount == edge.renderedCount &&
    if (measuredCount == 0) edge.tailKey == null
    else edge.tailKey != null && lastVisibleKey == edge.tailKey

/**
 * One immutable generation for the lazy DSL. A receipt can arrive while a
 * previous generation is being measured. Never read the confirmed list and
 * pending list from different generations (they share the local stable key).
 */
internal class ChatRenderTimeline(
    messages: List<ChatMessageDto>,
    private val pending: List<ChatQueuedMessage>,
    private val account: String?,
    val historyHeader: Boolean,
    private val viewingHistory: Boolean,
) {
    private val sourceMessages = messages
    val messages = messages.distinctBy { it.id }
    // A legacy client may have used its local id twice. Keep both distinct
    // server messages visible; only the first owns the local hand-off key.
    private val confirmedIds = HashSet<String>()
    private val aliasConflicts = HashSet<String>()
    init {
        if (account != null) for (message in this.messages) {
            val id = message.clientMsgId
            if (message.senderId == account && !id.isNullOrBlank() && !confirmedIds.add(id))
                aliasConflicts.add(message.id)
        }
    }
    val queued: List<ChatQueuedMessage> = if (viewingHistory || pending.isEmpty()) emptyList()
        else pending.filterNot { it.clientId in confirmedIds }.distinctBy { it.clientId }

    fun messageKey(row: ChatMessageDto): String = if (row.id in aliasConflicts)
        "server:" + row.id else chatTimelineKey(row, account)

    /** Resolve the same stable lazy-row key after an append/prepend or receipt handoff. */
    fun rowIndex(key: String): Int? {
        if (key == "history") return 0.takeIf { historyHeader }
        val header = if (historyHeader) 1 else 0
        val index = messages.indexOfFirst { messageKey(it) == key }
        if (index >= 0) return header + index
        val local = queued.indexOfFirst { pendingTimelineKey(it.clientId) == key }
        return if (local >= 0) header + messages.size + local else null
    }

    /** The keyboard can resize the viewport every display frame. Reuse the projection
     * only for the very same authoritative inputs, never an old receipt/history tail. */
    fun edgeFor(state: ChatUiState): ChatTimelineEdge =
        if (sourceMessages === state.messages && pending === state.queuedMessages &&
            account == state.currentUserId && viewingHistory == state.viewingMentionHistory &&
            historyHeader == (state.isLoadingOlder || (state.hasMoreHistory && sourceMessages.isNotEmpty()))) edge
        else state.timelineEdge()

    val edge = ChatTimelineEdge(this.messages.size + queued.size + (if (historyHeader) 1 else 0),
        queued.lastOrNull()?.let { pendingTimelineKey(it.clientId) } ?: this.messages.lastOrNull()?.let(::messageKey))
}

internal fun ChatUiState.renderTimeline() = ChatRenderTimeline(messages, queuedMessages, currentUserId,
    isLoadingOlder || (hasMoreHistory && messages.isNotEmpty()), viewingMentionHistory)

/** Most read/IME events only need two scalars; don't allocate a full projection in those paths. */
internal fun ChatUiState.timelineEdge(): ChatTimelineEdge {
    if (!viewingMentionHistory && queuedMessages.isNotEmpty()) return renderTimeline().edge
    val last = messages.lastOrNull()
    val key = last?.let { row ->
        val clientId = row.clientMsgId
        val duplicateOwnAlias = currentUserId != null && row.senderId == currentUserId && !clientId.isNullOrBlank() &&
            messages.any { it.id != row.id && it.senderId == currentUserId && it.clientMsgId == clientId }
        if (duplicateOwnAlias) "server:" + row.id else chatTimelineKey(row, currentUserId)
    }
    return ChatTimelineEdge(messages.size + (if (isLoadingOlder || (hasMoreHistory && last != null)) 1 else 0), key)
}
