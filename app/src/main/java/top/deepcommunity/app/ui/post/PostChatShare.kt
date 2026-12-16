package top.deepcommunity.app.ui.post

import java.util.UUID
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.communityPostLink
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.repository.ChatRepository
import top.deepcommunity.app.ui.chat.ChatQueuedMessage

private val ConversationId = Regex("[A-Za-z0-9_-]{1,128}")

internal data class PostShareRecipient(val id: String, val group: Boolean, val name: String) {
    val key: String get() = (if (group) "group:" else "direct:") + id
    val kindLabel: String get() = if (group) "群聊" else "私聊"
}

internal fun postShareDirect(rows: List<ConversationDto>): List<PostShareRecipient> =
    rows.asSequence().filter { ConversationId.matches(it.id) }
        .map { PostShareRecipient(it.id, false, it.displayName.ifBlank { "未命名用户" }) }
        .distinctBy(PostShareRecipient::key).toList()

internal fun postShareGroups(rows: List<GroupRoomDto>): List<PostShareRecipient> =
    rows.asSequence().filter { it.isMember && ConversationId.matches(it.id) }
        .map { PostShareRecipient(it.id, true, it.name.ifBlank { "未命名群聊" }) }
        .distinctBy(PostShareRecipient::key).toList()

/** Keep the same outgoing id after an unconfirmed response. Use a fresh id for intentional reshares. */
internal class PostShareAttempts(private val newId: () -> String = { UUID.randomUUID().toString() }) {
    private val attempts = object : LinkedHashMap<Pair<String, String>, String>(8, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, String>, String>?): Boolean =
            size > 64
    }

    fun idFor(post: String, recipient: PostShareRecipient): String =
        attempts.getOrPut(post to recipient.key, newId)

    fun confirm(post: String, recipient: PostShareRecipient) {
        attempts.remove(post to recipient.key)
    }
}

internal fun postShareMessage(
    postId: String,
    postStatus: String?,
    recipient: PostShareRecipient,
    attempts: PostShareAttempts,
): ChatQueuedMessage? {
    if (!ConversationId.matches(recipient.id)) return null
    val url = communityPostLink(postId, postStatus) ?: return null
    return ChatQueuedMessage(attempts.idFor(postId, recipient), url, null, recipient.group)
}

internal class PostChatShare(private val chat: ChatRepository, private val tokens: TokenManager) {
    // A detail screen cannot silently resume sharing under another login, even after a fast switch.
    private val generation = tokens.chatSessionGeneration.value
    private val attempts = PostShareAttempts()

    internal class Session(internal val authorization: String)

    private fun active() = tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == generation

    fun session(): Session? {
        if (!active()) return null
        val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() } ?: return null
        return Session("Bearer $token").takeIf(::isCurrent)
    }

    fun isCurrent(session: Session): Boolean {
        if (!active()) return false
        val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() } ?: return false
        return session.authorization == "Bearer $token" && active()
    }

    suspend fun recipients(session: Session, group: Boolean): Resource<List<PostShareRecipient>> {
        if (!isCurrent(session)) return Resource.Error("登录已变化，请重新打开分享")
        val result = if (group) {
            when (val rows = chat.postShareGroups(session.authorization)) {
                is Resource.Success -> Resource.Success(postShareGroups(rows.data))
                is Resource.Error -> rows
                Resource.Loading -> Resource.Loading
            }
        } else {
            when (val rows = chat.postShareConversations(session.authorization)) {
                is Resource.Success -> Resource.Success(postShareDirect(rows.data))
                is Resource.Error -> rows
                Resource.Loading -> Resource.Loading
            }
        }
        return if (isCurrent(session)) result else Resource.Error("登录已变化，请重新打开分享")
    }

    suspend fun send(session: Session, postId: String, postStatus: String?, recipient: PostShareRecipient): Resource<Unit> {
        if (!isCurrent(session)) return Resource.Error("登录已变化，请重新打开分享")
        // The normal endpoints enforce posting permissions and deduplicate client_msg_id.
        // Send a canonical link rather than a client-built card that could leak private post fields.
        val outgoing = postShareMessage(postId, postStatus, recipient, attempts)
            ?: return Resource.Error("只有已发布的帖子可以分享到有效会话")
        return when (val result = chat.sendQueued(recipient.id, session.authorization, outgoing)) {
            is Resource.Success -> {
                attempts.confirm(postId, recipient)
                if (isCurrent(session)) Resource.Success(Unit) else Resource.Error("登录已变化，请重新打开分享")
            }
            is Resource.Error -> if (isCurrent(session)) result else Resource.Error("登录已变化，请重新打开分享")
            Resource.Loading -> Resource.Error("未确认是否送达，可向同一会话重试")
        }
    }
}
