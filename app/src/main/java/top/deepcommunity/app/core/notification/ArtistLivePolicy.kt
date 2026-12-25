package top.deepcommunity.app.core.notification

import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

// The backend has a dedicated fixed bot identity. Display names are configurable
// and never sufficient proof that a user message is a real task card.
internal const val LIVE_ARTIST_BOT = "fdd705fd-7341-47dd-b066-5e73b8142a4d"
internal const val LIVE_SOURCE_TTL_MS = 4 * 60 * 1000L
internal const val LIVE_TASK_MAX_MS = 15 * 60 * 1000L
internal const val LIVE_IDLE_MS = 3 * 60 * 1000L

internal enum class ArtistLiveStage(val label: String, val chip: String) {
    QUEUED("排队中，等待画师接单", "排队中"),
    RUNNING("画师正在生成图片", "绘图中"),
    UPLOADING("正在处理高清图片", "处理中"),
    DONE("绘图完成", "已完成"),
    FAILED("生成未完成", "未完成");
    val terminal get() = this == DONE || this == FAILED
}

internal data class ArtistLiveStamp(val stage: ArtistLiveStage, val revision: Int, val expiryEpoch: Long)

internal sealed interface ArtistLiveSignal {
    data class Source(val room: String, val id: String, val sender: String, val epoch: Long) : ArtistLiveSignal
    data class Card(val room: String, val id: String, val source: String, val stamp: ArtistLiveStamp) : ArtistLiveSignal
    data class Update(val room: String, val id: String, val stamp: ArtistLiveStamp) : ArtistLiveSignal
    data class Result(val room: String, val original: String, val requester: String) : ArtistLiveSignal
    data class Recall(val room: String, val id: String) : ArtistLiveSignal
    data class Removed(val room: String) : ArtistLiveSignal
}

private fun validLiveId(raw: String?): String? = raw?.takeIf {
    runCatching { UUID.fromString(it).toString().equals(it, true) }.getOrDefault(false)
}?.lowercase()

private fun JsonObject.field(name: String): String? =
    (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

private fun JsonObject.flag(name: String): Boolean =
    (this[name] as? JsonPrimitive)?.booleanOrNull == true

private fun liveEpoch(raw: String?): Long? = raw?.let { runCatching { groupInstant(it)?.toEpochMilli() }.getOrNull() }

private fun stamp(content: JsonObject): ArtistLiveStamp? {
    val stage = when (content.field("status")) {
        "queued" -> ArtistLiveStage.QUEUED
        "running" -> ArtistLiveStage.RUNNING
        "uploading" -> ArtistLiveStage.UPLOADING
        "done" -> ArtistLiveStage.DONE
        "failed" -> ArtistLiveStage.FAILED
        else -> return null
    }
    val revision = (content["revision"] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 } ?: return null
    val expiry = liveEpoch(content.field("expires_at")) ?: return null
    return ArtistLiveStamp(stage, revision, expiry)
}

/** Reuse server events already delivered for group chat. Never retain image
 * URLs, prompts, reply snippets, nicknames or group names. */
internal fun artistLiveSignal(raw: String): ArtistLiveSignal? {
    if (raw.length > 96_000 || !raw.contains("\"room_id\"")) return null
    if (!raw.contains("\"artist_prompt\"") && !raw.contains("\"bot_artist\"") &&
        !raw.contains("\"artist_job_update\"") && !raw.contains("\"group_recall\"") &&
        !raw.contains("\"group_left\"") && !raw.contains("\"group_closed\"") &&
        !raw.contains("\"group_kicked\"")) return null
    val obj = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
    val room = validLiveId(obj.field("room_id")) ?: return null
    fun content(): JsonObject? = obj.field("content")?.takeIf { it.length <= 8192 }
        ?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
    return when (obj.field("type")) {
        "group_msg" -> {
            if (obj.flag("is_recalled")) return null
            val id = validLiveId(obj.field("msg_id")) ?: return null
            val sender = validLiveId(obj.field("sender_id")) ?: return null
            if (obj.field("msg_type") == "bot_artist") {
                if (sender != LIVE_ARTIST_BOT) return null
                val card = content() ?: return null
                val state = stamp(card) ?: return null
                val original = validLiveId(card.field("result_of"))
                val requester = validLiveId(card.field("requester_id"))
                if (state.stage == ArtistLiveStage.DONE && original != null && requester != null)
                    ArtistLiveSignal.Result(room, original, requester)
                else validLiveId(obj.field("reply_to_id"))?.let { ArtistLiveSignal.Card(room, id, it, state) }
            } else if (obj.flag("artist_prompt") && obj.field("msg_type") == "text") {
                liveEpoch(obj.field("created_at"))?.let { ArtistLiveSignal.Source(room, id, sender, it) }
            } else null
        }
        "artist_job_update" -> {
            if (obj.field("msg_type") != "bot_artist") return null
            val id = validLiveId(obj.field("msg_id")) ?: return null
            val state = content()?.let(::stamp) ?: return null
            ArtistLiveSignal.Update(room, id, state)
        }
        "group_recall" -> validLiveId(obj.field("message_id"))?.let { ArtistLiveSignal.Recall(room, it) }
        "group_left", "group_closed", "group_kicked" -> ArtistLiveSignal.Removed(room)
        else -> null
    }
}

internal data class ArtistLiveTask(
    val room: String, val id: String, val source: String, val stage: ArtistLiveStage,
    val revision: Int, val serverDeadline: Long, val deadline: Long
)

internal sealed interface ArtistLiveChange {
    data object None : ArtistLiveChange
    data class Show(val task: ArtistLiveTask, val newTask: Boolean) : ArtistLiveChange
    data object Remove : ArtistLiveChange
}

/** For one account/session only. A source must be a recent server-accepted
 * artist prompt from that user's exact identity. The subsequent bot card
 * proves admission and uses the same room/source; ambient group messages,
 * guessed nicknames, older status events and history never start tasks. */
internal class ArtistLiveTracker {
    private data class Key(val room: String, val id: String)
    private val seenSources = LinkedHashSet<Key>()
    private val pending = LinkedHashMap<Key, Long>()
    private val seenCards = LinkedHashSet<Key>()
    private val early = LinkedHashMap<Key, ArtistLiveStamp>()
    var active: ArtistLiveTask? = null
        private set

    private fun <T> MutableSet<T>.rememberOnce(value: T): Boolean {
        if (!add(value)) return false
        if (size > 128) remove(first())
        return true
    }

    fun expire(now: Long): Boolean {
        pending.entries.removeAll { it.value <= now }
        early.entries.removeAll { item -> pending.keys.none { it.room == item.key.room } }
        val task = active ?: return false
        if (task.deadline > now) return false
        active = null
        return true
    }

    fun dismiss() { active = null }

    fun apply(signal: ArtistLiveSignal, user: String, now: Long, wall: Long): ArtistLiveChange {
        pending.entries.removeAll { it.value <= now }
        return when (signal) {
            is ArtistLiveSignal.Source -> {
                val key = Key(signal.room, signal.id)
                if (signal.sender == user && signal.epoch in (wall - LIVE_SOURCE_TTL_MS)..(wall + 60_000L) &&
                    seenSources.rememberOnce(key)) {
                    pending[key] = now + LIVE_SOURCE_TTL_MS
                    if (pending.size > 32) pending.remove(pending.keys.first())
                }
                ArtistLiveChange.None
            }
            is ArtistLiveSignal.Card -> {
                val source = Key(signal.room, signal.source)
                val card = Key(signal.room, signal.id)
                if (pending.remove(source) == null || !seenCards.rememberOnce(card)) return ArtistLiveChange.None
                val stamp = early.remove(card)?.takeIf { it.revision > signal.stamp.revision } ?: signal.stamp
                if (stamp.stage.terminal || stamp.expiryEpoch <= wall) return ArtistLiveChange.None
                val server = now + (stamp.expiryEpoch - wall).coerceAtMost(LIVE_TASK_MAX_MS)
                val task = ArtistLiveTask(signal.room, signal.id, signal.source, stamp.stage, stamp.revision,
                    server, minOf(server, now + LIVE_IDLE_MS))
                active = task
                ArtistLiveChange.Show(task, newTask = true)
            }
            is ArtistLiveSignal.Update -> {
                val old = active
                val stamp = signal.stamp
                if (old == null || old.room != signal.room || old.id != signal.id) {
                    // A backend worker can claim or complete before the
                    // initial card fan-out. Retain metadata only while our own
                    // source is pending, then use its newest actual revision.
                    val card = Key(signal.room, signal.id)
                    if (card !in seenCards && pending.keys.any { it.room == signal.room } &&
                        stamp.revision > (early[card]?.revision ?: 0)) {
                        early[card] = stamp
                        if (early.size > 32) early.remove(early.keys.first())
                    }
                    return ArtistLiveChange.None
                }
                if (stamp.revision <= old.revision) return ArtistLiveChange.None
                if (stamp.stage.terminal || stamp.expiryEpoch <= wall || now >= old.deadline) {
                    active = null
                    ArtistLiveChange.Remove
                } else {
                    val server = minOf(old.serverDeadline, now + (stamp.expiryEpoch - wall).coerceAtMost(LIVE_TASK_MAX_MS))
                    val task = old.copy(stage = stamp.stage, revision = stamp.revision,
                        serverDeadline = server, deadline = minOf(server, now + LIVE_IDLE_MS))
                    active = task
                    ArtistLiveChange.Show(task, newTask = false)
                }
            }
            is ArtistLiveSignal.Result -> {
                if (signal.requester != user) return ArtistLiveChange.None
                val card = Key(signal.room, signal.original)
                seenCards.rememberOnce(card)
                early.remove(card)
                if (active?.let { it.room == signal.room && it.id == signal.original } == true) {
                    active = null
                    ArtistLiveChange.Remove
                } else ArtistLiveChange.None
            }
            is ArtistLiveSignal.Recall -> {
                val key = Key(signal.room, signal.id)
                if (pending.remove(key) != null || active?.source == signal.id)
                    seenSources.rememberOnce(key)
                if (early.remove(key) != null || active?.id == signal.id || pending.keys.any { it.room == signal.room })
                    seenCards.rememberOnce(key)
                if (active?.let { it.room == signal.room && (it.id == signal.id || it.source == signal.id) } == true) {
                    active = null
                    ArtistLiveChange.Remove
                } else ArtistLiveChange.None
            }
            is ArtistLiveSignal.Removed -> {
                pending.entries.removeAll { it.key.room == signal.room }
                early.entries.removeAll { it.key.room == signal.room }
                if (active?.room == signal.room) {
                    active = null
                    ArtistLiveChange.Remove
                } else ArtistLiveChange.None
            }
        }
    }
}
