package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import top.deepcommunity.app.core.common.Constants

/** /chat/mentions returns an inbox row, not a complete ChatMessageDto. */
@Serializable
internal data class ChatMention(
    val id: String,
    val content: String,
    @SerialName("msg_type") val messageType: String? = null,
    @SerialName("seq_id") val sequence: Long = 0,
    @SerialName("created_at") val createdAt: String,
    @SerialName("sender_username") val senderUsername: String? = null,
    @SerialName("sender_nickname") val senderNickname: String? = null,
    @SerialName("sender_avatar") val senderAvatar: String? = null,
    @SerialName("room_id") val roomId: String,
    @SerialName("room_name") val roomName: String
) {
    val displayName: String get() = senderNickname?.takeIf { it.isNotBlank() }
        ?: senderUsername?.takeIf { it.isNotBlank() } ?: "群成员"

    val avatarUrl: String?
        get() = senderAvatar?.trim()?.takeIf { it.isNotBlank() }?.let {
            when {
                it.startsWith("https://") || it.startsWith("http://") -> it
                it.startsWith("/uploads/") -> Constants.BASE_URL.trimEnd('/') + it
                else -> null
            }
        }
}

@Serializable
internal data class MentionAllQuota(
    val limit: Int,
    val used: Int,
    val remaining: Int,
    @SerialName("can_use") val canUse: Boolean
)


internal data class AnchoredMentionContext(val rows: List<ChatMention>, val anchorIndex: Int)

/** Results are chronologically ordered by the site. Never display a fallback
 * room window when the selected message is recalled, missing, or out of scope. */
internal fun exactMentionContext(
    roomId: String,
    messageId: String,
    rows: List<ChatMention>
): AnchoredMentionContext? {
    if (roomId.isBlank() || messageId.isBlank() || rows.size !in 1..21 ||
        rows.any { it.roomId != roomId || it.id.isBlank() } || rows.map { it.id }.toSet().size != rows.size
    ) return null
    val index = rows.indexOfFirst { it.id == messageId }
    if (index < 0) return null
    return AnchoredMentionContext(rows, index)
}
