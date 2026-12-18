package top.deepcommunity.app.ui.chat

internal enum class ConversationFilter(val label: String) {
    All("全部"), Unread("未读"), Mentions("@我")
}

internal fun <T> filterUnreadConversations(
    conversations: List<T>, unreadOnly: Boolean, unreadCount: (T) -> Int,
): List<T> = if (unreadOnly) conversations.filter { unreadCount(it) > 0 } else conversations
