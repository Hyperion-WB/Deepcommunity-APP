package top.deepcommunity.app.core.notification

import java.util.UUID
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.ui.chat.validOutgoingChatText

internal const val QUICK_REPLY_TTL_MS = 15 * 60 * 1000L

private fun isUuid(value: String): Boolean = runCatching {
    UUID.fromString(value).toString().equals(value, ignoreCase = true)
}.getOrDefault(false)

/** Every actionable notification has one short-lived, process-local capability.
 * The nonce is also its idempotent server client_msg_id. No body or credential is stored. */
internal data class QuickReplyTicket(
    val nonce: String, val cardId: Int, val anchor: NoticeChatAnchor,
    val owner: String, val generation: Long, val expiresAt: Long
) {
    override fun toString() = "QuickReplyTicket(<redacted>)"
}

internal fun replyableAnchor(anchor: NoticeChatAnchor?): Boolean {
    if (anchor == null || !anchor.valid || !isUuid(anchor.conversation)) return false
    return if (anchor.group) anchor.message?.let(::isUuid) == true else anchor.message == null
}

internal class QuickReplyLedger {
    private val issued = LinkedHashMap<String, QuickReplyTicket>()
    // A null value records that the card has been replaced by a non-actionable
    // count or result. An absent entry (e.g. process restart) is distinct.
    private val current = mutableMapOf<Int, String?>()

    @Synchronized fun issue(cardId: Int, anchor: NoticeChatAnchor, owner: String,
                            generation: Long, now: Long): QuickReplyTicket? {
        revoke(cardId)
        if (!replyableAnchor(anchor) || !Regex("[a-f0-9]{64}").matches(owner)) return null
        val ticket = QuickReplyTicket(UUID.randomUUID().toString(), cardId, anchor, owner, generation,
            now + QUICK_REPLY_TTL_MS)
        issued[ticket.nonce] = ticket
        current[cardId] = ticket.nonce
        if (issued.size > 16) issued.remove(issued.keys.first())
        return ticket
    }

    @Synchronized fun revoke(cardId: Int) {
        issued.entries.removeAll { it.value.cardId == cardId }
        current[cardId] = null
    }

    // Consume even invalid or expired input. System redelivery or a second tap
    // cannot issue another POST. A replacement card has a different nonce.
    @Synchronized fun consume(nonce: String): QuickReplyTicket? = issued.remove(nonce)

    @Synchronized fun mayReplace(cardId: Int, nonce: String): Boolean =
        !current.containsKey(cardId) || current[cardId] == nonce
}

internal fun quickReplyCurrent(ticket: QuickReplyTicket, owner: String?, generation: Long,
                               now: Long, enabled: Boolean, unlocked: Boolean): Boolean =
    enabled && unlocked && now < ticket.expiresAt && owner != null && ticket.owner == owner &&
        generation == ticket.generation && replyableAnchor(ticket.anchor)

internal fun quickReplyText(value: CharSequence?): String? {
    if (value == null || value.length > 10_000) return null
    val clean = value.toString().replace("\r\n", "\n").replace('\r', '\n').trim()
    // Keep legitimate emoji, whitespace and multiline chat. Do not silently
    // truncate or send malformed control data from Android RemoteInput.
    if (clean.any { it.isISOControl() && it != '\n' && it != '\t' }) return null
    return clean.takeIf(::validOutgoingChatText)
}

internal fun quickReplyReceiptMatches(row: ChatMessageDto, ticket: QuickReplyTicket, user: String): Boolean =
    row.clientMsgId == ticket.nonce && row.senderId == user && isUuid(row.id) &&
        (if (ticket.anchor.group) row.roomId == ticket.anchor.conversation && row.conversationId == null
        else row.conversationId == ticket.anchor.conversation && row.roomId == null)

internal enum class QuickReplyResult(val label: String) {
    SENT("快捷回复已发送，点按查看会话"),
    INVALID("未发送：回复为空或过长，请进入会话"),
    EXPIRED("快捷回复已失效，请进入会话重新回复"),
    DENIED("未发送：会话或账号状态已变化，请进入会话"),
    OFFLINE("未发送：暂时无法验证会话，请进入会话"),
    UNCERTAIN("发送结果未确认，请进入会话核对，不要重复发送")
}
