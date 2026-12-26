package top.deepcommunity.app.ui.chat

import java.security.MessageDigest
import kotlinx.serialization.Serializable

internal data class ChatWorkKey(val account: String, val conversation: String) {
    fun fileName(): String = MessageDigest.getInstance("SHA-256")
        .digest((account.length.toString() + ":" + account + conversation).toByteArray())
        .joinToString("") { "%02x".format(it) } + ".json"
}

@Serializable
internal data class ChatDraftQuote(val id: String, val name: String, val excerpt: String, val type: String)

@Serializable
internal data class ChatDraftWork(val text: String = "", val quote: ChatDraftQuote? = null)

@Serializable
data class ChatQueuedMessage(
    val clientId: String,
    val content: String,
    val replyId: String?,
    val group: Boolean,
    val attachmentLabel: String? = null,
    val strictReply: Boolean = false
)

@Serializable
internal data class ChatSavedWork(
    val draft: ChatDraftWork = ChatDraftWork(),
    val pending: List<ChatQueuedMessage> = emptyList(),
    val knownGroup: Boolean? = null
) {
    fun enqueue(message: ChatQueuedMessage, live: ChatDraftWork,
                clear: ChatDraftWork?, clearText: Boolean): ChatSavedWork? {
        if (pending.any { it.clientId == message.clientId }) return this
        if (pending.size >= 30) return null
        return copy(
            draft = if (clear != null && live == clear) {
                if (clearText) ChatDraftWork() else live.copy(quote = null)
            } else live,
            pending = pending + message,
            knownGroup = message.group
        )
    }

    fun acknowledge(ids: Set<String>) = if (ids.isEmpty()) this else copy(
        pending = pending.filterNot { it.clientId in ids }
    )
}

internal fun validOutgoingChatText(text: String) = text.isNotBlank() &&
    text.codePointCount(0, text.length) <= 5_000

private val DraftDisplaySpace = Regex("[\\s\\p{Z}]+")
private val DraftDisplayBidi = Regex("[\\u202A-\\u202E\\u2066-\\u2069]")

/** Text only. Quoted content and attachments aren't exposed in a list preview. */
internal fun ChatDraftWork.listPreview(): String? {
    val clean = text.replace(DraftDisplayBidi, "").replace(DraftDisplaySpace, " ").trim()
    if (clean.isBlank()) return null
    return if (clean.codePointCount(0, clean.length) <= 64) clean
    else clean.substring(0, clean.offsetByCodePoints(0, 63)).trimEnd() + "…"
}
