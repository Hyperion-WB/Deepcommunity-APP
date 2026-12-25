package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.common.ARTIST_MESSAGE_TYPE
import top.deepcommunity.app.core.common.parseArtistMessage

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import top.deepcommunity.app.data.model.ChatMessageDto

enum class ChatRealtimeSync { Idle, Syncing, Continue, Retry, Reload }

internal sealed interface ChatHistoryCursor {
    data class Direct(val id: String) : ChatHistoryCursor
    data class Group(val value: String) : ChatHistoryCursor
    data class GroupLegacy(val seq: Long) : ChatHistoryCursor
}

internal fun olderChatCursor(group: Boolean, id: String, date: String, sequence: Long?): ChatHistoryCursor =
    if (!group) ChatHistoryCursor.Direct(id)
    else ChatHistoryCursor.Group(JsonArray(listOf(JsonPrimitive(date), sequence?.let { JsonPrimitive(it) } ?: JsonNull, JsonPrimitive(id))).toString())

internal data class ChatHistoryPage<T>(val ascending: List<T>, val next: ChatHistoryCursor?, val hasMore: Boolean)

internal sealed interface ChatCatchupStep<out T> {
    data class Complete<T>(val ascending: List<T>) : ChatCatchupStep<T>
    data class More<T>(val resume: ChatCatchupWindow<T>) : ChatCatchupStep<T>
    data object CannotBridge : ChatCatchupStep<Nothing>
}

/**
 * Pages arrive newest window first, each internally ascending. Nothing is
 * appended to the visible transcript until its known boundary is reached.
 */
internal data class ChatCatchupWindow<T>(
    val boundary: String?,
    val cursor: ChatHistoryCursor? = null,
    val chunks: List<List<T>> = emptyList(),
    val checked: Set<ChatHistoryCursor> = emptySet(),
    val seen: Set<String> = emptySet()
) {
    fun advance(page: ChatHistoryPage<T>, id: (T) -> String): ChatCatchupStep<T> {
        val rows = page.ascending.distinctBy(id)
        val boundaryIndex = if (boundary == null) -1 else rows.indexOfFirst { id(it) == boundary }
        if (boundaryIndex >= 0 || (boundary == null && !page.hasMore)) {
            val contiguous = if (boundaryIndex >= 0) rows.drop(boundaryIndex) else rows
            val merged = ((chunks + listOf(contiguous)).asReversed().flatten()).distinctBy(id)
            return ChatCatchupStep.Complete(merged)
        }
        val next = page.next
        if (!page.hasMore || next == null || next == cursor || next in checked ||
            chunks.size >= 15 || rows.none { id(it) !in seen }) return ChatCatchupStep.CannotBridge
        return ChatCatchupStep.More(
            copy(cursor = next, chunks = chunks + listOf(rows),
                checked = checked + next, seen = seen + rows.map(id))
        )
    }
}

internal data class ArtistRealtimeUpdate(val id: String, val content: String)
internal data class ChatRealtimeWire(
    val group: Boolean, val conversation: String, val recallId: String?,
    val artistUpdate: ArtistRealtimeUpdate? = null, val artistFeedback: String? = null,
    val message: ChatMessageDto? = null, val groupRevoked: Boolean = false
)

/** A complete server broadcast can paint immediately. Incomplete/legacy frames
 * only wake the HTTP bridge; no guessed sender, body, timestamp or quote data. */
private val liveChatJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

private fun decodeLiveMessage(obj: JsonObject, group: Boolean, conversation: String): ChatMessageDto? {
    val row = (obj["message"] as? JsonObject) ?: obj
    fun string(key: String) = (row[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    val id = (string("id") ?: string("msg_id"))?.takeIf { it.isNotBlank() && it.length <= 128 } ?: return null
    val sender = string("sender_id")?.takeIf { it.isNotBlank() && it.length <= 128 } ?: return null
    val date = string("created_at")?.takeIf { it.length <= 80 } ?: return null
    if (ChatOrder(date, null, id).timestamp() == null) return null
    // The site's legacy direct-message envelope omits msg_type; its renderer
    // treats the server's content as text (including parsed media links).
    val kind = string("msg_type")?.takeIf { it.isNotBlank() && it.length <= 80 }
        ?: if (!group && row === obj && row["msg_type"] == null) "text" else return null
    val content = string("content")?.takeIf { it.length <= 128_000 } ?: return null
    val scoped = if (group) string("room_id") else string("conversation_id")
    val foreign = if (group) row["conversation_id"] else row["room_id"]
    if ((scoped != null && scoped != conversation) || (foreign != null && foreign != JsonNull)) return null
    // Never mix a nested row with a conflicting outer identity.
    val outerId = (obj["msg_id"] as? JsonPrimitive)?.contentOrNull
    val outerSender = (obj["sender_id"] as? JsonPrimitive)?.contentOrNull
    if ((outerId != null && outerId != id) || (outerSender != null && outerSender != sender)) return null
    val fields = row.toMutableMap()
    fields["id"] = JsonPrimitive(id)
    fields[if (group) "room_id" else "conversation_id"] = JsonPrimitive(conversation)
    fields["sender_id"] = JsonPrimitive(sender)
    fields["created_at"] = JsonPrimitive(date)
    fields["msg_type"] = JsonPrimitive(kind)
    fields["content"] = JsonPrimitive(content)
    for (key in listOf("reply_sender", "reply_snippet")) {
        if (fields[key] == JsonNull) fields[key] = JsonPrimitive("")
    }
    // HTTP is authoritative for malformed/incomplete broadcasts, including
    // incompatible profile shapes, so a decode failure is a wake, not a row.
    return try { liveChatJson.decodeFromJsonElement<ChatMessageDto>(JsonObject(fields)) }
    catch (_: IllegalArgumentException) { null }
}

internal fun canPaintLiveMessage(historyReady: Boolean, bridgePending: Boolean, historical: Boolean,
    status: ChatRealtimeSync): Boolean =
    historyReady && !bridgePending && !historical &&
        (status == ChatRealtimeSync.Idle || status == ChatRealtimeSync.Syncing)

internal fun chatBridgeRetryDelay(attempt: Int): Long? = when (attempt) {
    0 -> 650L
    1 -> 1_800L
    else -> null
}

internal fun parseChatRealtime(raw: String): ChatRealtimeWire? = try {
    val obj = Json.parseToJsonElement(raw) as? JsonObject
    fun string(key: String) = (obj?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        ?.takeIf { it.isNotBlank() }
    when (string("type")) {
        "new_msg", "new_message" -> string("conversation_id")?.let {
            ChatRealtimeWire(false, it, null, message = obj?.let { row -> decodeLiveMessage(row, false, it) })
        }
        "group_msg" -> string("room_id")?.let {
            ChatRealtimeWire(true, it, null, message = obj?.let { row -> decodeLiveMessage(row, true, it) })
        }
        "artist_job_update" -> {
            val room=string("room_id")
            val id=string("msg_id")
            val content=string("content")
            if(room!=null && id!=null && content!=null && string("msg_type")==ARTIST_MESSAGE_TYPE &&
                parseArtistMessage(content)!=null) ChatRealtimeWire(true,room,null,ArtistRealtimeUpdate(id,content)) else null
        }
        "artist_feedback" -> string("room_id")?.let { room ->
            string("message")?.takeIf { it.length <= 180 }?.let { ChatRealtimeWire(true,room,null,artistFeedback=it) }
        }
        "group_left", "group_kicked", "group_closed" -> string("room_id")?.let { ChatRealtimeWire(true, it, null, groupRevoked = true) }
        "recall" -> string("conversation_id")?.let { id -> string("message_id")?.let { ChatRealtimeWire(false, id, it) } }
        "group_recall" -> string("room_id")?.let { id -> string("message_id")?.let { ChatRealtimeWire(true, id, it) } }
        else -> null
    }
} catch (_: IllegalArgumentException) {
    null
}

internal data class ChatOrder(val date: String, val sequence: Long?, val id: String) {
    fun timestamp(): Instant? = runCatching { OffsetDateTime.parse(date).toInstant() }.getOrElse {
        runCatching { LocalDateTime.parse(date).toInstant(ZoneOffset.UTC) }.getOrNull()
    }
}

private fun compareChatOrder(a: ChatOrder, b: ChatOrder): Int {
    val timeA = a.timestamp()
    val timeB = b.timestamp()
    val byTime = (timeA ?: Instant.MIN).compareTo(timeB ?: Instant.MIN)
    if (byTime != 0) return byTime
    val byLegacy = (if (timeA == null) a.date else "").compareTo(if (timeB == null) b.date else "")
    if (byLegacy != 0) return byLegacy
    val bySequence = (a.sequence ?: Long.MIN_VALUE).compareTo(b.sequence ?: Long.MIN_VALUE)
    return if (bySequence != 0) bySequence else a.id.compareTo(b.id)
}

/** Replace matching rows (including recalls) without emitting another arrival. */
internal fun <T> mergeLiveChat(
    current: List<T>,
    fresh: List<T>,
    order: (T) -> ChatOrder,
    update: (previous: T?, received: T) -> T
): Pair<List<T>, List<T>> {
    if (fresh.isEmpty()) return current to emptyList()
    // Chat broadcasts normally append a single newer row. Avoid sorting the
    // complete loaded transcript for each message, but still use the full
    // stable merge for backfills, out-of-order arrivals and replacements.
    if (fresh.size == 1) {
        val only = fresh.single()
        val stamp = order(only)
        if (current.none { order(it).id == stamp.id }) {
            val after = update(null, only)
            val afterStamp = order(after)
            val previous = current.lastOrNull()?.let(order)
            if (previous == null || compareChatOrder(previous, afterStamp) <= 0) {
                return (current + after) to listOf(after)
            }
            return sortChatRows(current + after, order) to listOf(after)
        }
    }
    val rows = current.associateByTo(LinkedHashMap()) { order(it).id }
    val added = ArrayList<T>()
    for (received in fresh) {
        val id = order(received).id
        val before = rows[id]
        val after = update(before, received)
        rows[id] = after
        if (before == null) added += after
    }
    if (added.isEmpty()) return rows.values.toList() to emptyList()
    return sortChatRows(rows.values, order) to added
}

private fun <T> sortChatRows(rows: Collection<T>, order: (T) -> ChatOrder): List<T> =
    rows.map {
        val stamp = order(it)
        Triple(it, stamp, stamp.timestamp())
    }.sortedWith(compareBy<Triple<T, ChatOrder, Instant?>>({ it.third ?: Instant.MIN },
        { if (it.third == null) it.second.date else "" }, { it.second.sequence ?: Long.MIN_VALUE }, { it.second.id }))
        .map { it.first }
