package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.common.messageIndex
import top.deepcommunity.app.core.notification.initialMessageIndex

/**
 * Presentation/endpoint hint from the selected conversation's route. It is not an
 * authorization token: group history still requires a fresh member-room proof.
 * Unknown/legacy routes retain the existing conversation detection path.
 */
internal data class ChatEntryHint(val group: Boolean, val title: String)

internal fun chatEntryHint(kind: String?, title: String?, hasMention: Boolean): ChatEntryHint {
    val group = hasMention || kind == "group"
    val cleanTitle = title.orEmpty().take(200)
        .filterNot { it.isISOControl() || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' }
        .trim().take(100)
    return ChatEntryHint(group, cleanTitle.ifBlank { if (group) "群聊" else "会话详情" })
}

/** Match the real list, including the separate earlier-history affordance. */
internal fun chatEntryTargetRow(messageCount: Int, unreadAtEntry: Int, historyVisible: Boolean,
                                mentionIndex: Int? = null): Int? {
    if (messageCount <= 0) return null
    val index = mentionIndex?.takeIf { it in 0 until messageCount }
        ?: initialMessageIndex(messageCount, unreadAtEntry)
        ?: return null
    return messageIndex(index.coerceIn(0, messageCount - 1), historyVisible)
}
