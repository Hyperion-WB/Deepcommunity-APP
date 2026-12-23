package top.deepcommunity.app.ui.notification

import top.deepcommunity.app.data.model.NotificationDto

private val commentActions = setOf("comment", "reply", "like_comment", "accepted_solution", "mention")
private val postActions = commentActions + setOf("like_post", "essence_post", "book_chapter")
private val chatActions = setOf("chat_message", "group_apply", "group_apply_approved", "group_invite", "group_owner_transferred")
private val gameMailId = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
private val navigationId = Regex("^[A-Za-z0-9_-]{1,120}$")

internal sealed interface InboxTarget {
    data class GengMail(val mailId: String?) : InboxTarget
    data class GameBattle(val id: String) : InboxTarget
    data class Chat(val id: String) : InboxTarget
    data class Post(val id: String, val commentId: String? = null) : InboxTarget
}

internal fun resolveInboxTarget(action: String, targetId: String?, commentId: String?): InboxTarget? {
    if (action == "geng_game_mail") {
        val mail = targetId?.takeIf(gameMailId::matches)
        return InboxTarget.GengMail(mail)
    }
    if (action == "game_invite") return targetId?.takeIf(gameMailId::matches)?.let { InboxTarget.GameBattle(it) }
    val target = targetId?.takeIf(navigationId::matches) ?: return null
    return when (action) {
        in chatActions -> InboxTarget.Chat(target)
        in postActions -> InboxTarget.Post(target, commentId?.takeIf { action in commentActions && navigationId.matches(it) })
        else -> null
    }
}

internal fun NotificationDto.openTarget(
    onChat: (String) -> Unit,
    onPost: (String) -> Unit,
    onComment: (String, String) -> Unit = { id, _ -> onPost(id) },
    onGengMail: (String?) -> Unit = {},
    onGameBattle: (String) -> Unit = {},
) {
    when (val destination = resolveInboxTarget(actionType, targetId, commentId)) {
        is InboxTarget.GengMail -> onGengMail(destination.mailId)
        is InboxTarget.GameBattle -> onGameBattle(destination.id)
        is InboxTarget.Chat -> onChat(destination.id)
        is InboxTarget.Post -> destination.commentId?.let { onComment(destination.id, it) } ?: onPost(destination.id)
        null -> Unit
    }
}

