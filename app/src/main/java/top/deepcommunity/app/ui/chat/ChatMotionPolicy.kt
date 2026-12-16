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
): Boolean {
    if (scrolling) return false
    if (atPhysicalEnd) return true
    if (oldTailKey == null) return layoutEmpty
    // A new layout may already report scrollable content below the old end.
    // Follow only if the exact old tail was still fully visible.
    return renderedOldTailEnd != null && renderedOldTailEnd <= viewportContentEnd + 1
}

internal data class ChatTimelineEdge(val renderedCount: Int, val tailKey: String?)

internal fun ChatUiState.timelineEdge(): ChatTimelineEdge {
    val confirmedOwnIds = if (queuedMessages.isEmpty()) emptySet() else messages.asSequence()
        .filter { it.senderId == currentUserId }.mapNotNull { it.clientMsgId }.toHashSet()
    val queued = queuedMessages.filterNot { it.clientId in confirmedOwnIds }
    val count = messages.size + queued.size +
        if (isLoadingOlder || (hasMoreHistory && messages.isNotEmpty())) 1 else 0
    val key = queued.lastOrNull()?.let { pendingTimelineKey(it.clientId) }
        ?: messages.lastOrNull()?.let { chatTimelineKey(it, currentUserId) }
    return ChatTimelineEdge(count, key)
}
