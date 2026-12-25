package top.deepcommunity.app.core.notification

import android.content.Context
import android.content.Intent
import org.json.JSONObject
import java.security.MessageDigest
import top.deepcommunity.app.data.model.NotificationDto
import top.deepcommunity.app.data.model.UserNoticePreferences
import top.deepcommunity.app.core.common.artistPreview

/** Only a local boolean lives in preferences. Message previews stay in memory. */
object NoticePreviewPreference {
    private const val FILE = "dc_notice_preview"
    private const val KEY = "enabled"
    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, true)

    fun setEnabled(context: Context, value: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        if (!value) DeepNotificationHelper.redactActivePreviews(context)
    }
}

private val navId = Regex("^[A-Za-z0-9_-]{1,120}$")
private val controlChars = Regex("[\\p{Cc}\\p{Cf}]")
private val whitespace = Regex("\\s+")
private val reference = Regex("\\[参考图:[A-Fa-f0-9-]+\\]")
private val imageMarkup = Regex("(?i)!\\[[^\\]]*\\]\\([^)]*\\)|<img\\b[^>]*>")
private val uploadPath = Regex("(?i)(?:https?://[^\\s/]+)?/(?:uploads|media)/[^\\s]+")
private val webLink = Regex("(?i)https?://[^\\s]+")

private fun truncateNotice(value: String, limit: Int): String {
    if (value.codePointCount(0, value.length) <= limit) return value
    return value.substring(0, value.offsetByCodePoints(0, limit)) + "…"
}

internal fun boundedNotice(value: String?, limit: Int = 100): String {
    if (value.isNullOrBlank()) return ""
    val source = value.take(4096)
    val normalized = source.replace(reference, "").replace(imageMarkup, "[图片]")
        .replace(uploadPath, "[图片]").replace(webLink, "[链接]")
        .replace(controlChars, " ").replace(whitespace, " ").trim()
    return truncateNotice(normalized, limit)
}

internal fun messageNotice(kind: String, content: String?): String = when (kind) {
    "image" -> "[图片]"
    "sticker" -> "[表情]"
    "dice" -> "[骰子]"
    "post_share" -> "[文章分享]"
    "bot_artist" -> artistPreview(content.orEmpty().take(8192))
    "checkin" -> "[群签到]"
    "farm_river" -> "[鱼获分享]"
    "system", "group_announcement" -> "[群公告]"
    "text" -> {
        if (content.orEmpty().trimStart().startsWith("{")) "[互动消息]"
        else boundedNotice(content).ifBlank { "[消息]" }
    }
    else -> "[互动消息]"
}

/** Raw body, names and target are never printed by generated data-class toString. */
internal data class ArrivalPreview(val sender: String, val text: String, val avatar: String? = null) {
    override fun toString() = "ArrivalPreview(<redacted>)"
}

internal data class NoticeChatAnchor(val conversation: String, val message: String? = null, val group: Boolean) {
    val valid: Boolean get() = navId.matches(conversation) && (message == null || navId.matches(message))
    override fun toString() = "NoticeChatAnchor(<redacted>)"
}

internal data class NoticePreview(
    val title: String,
    val text: String,
    val sender: String? = null,
    val anchor: NoticeChatAnchor? = null,
    val avatar: String? = null,
) {
    override fun toString() = "NoticePreview(<redacted>)"
}

internal fun groupNotice(roomName: String?, arrival: GroupArrival): NoticePreview? {
    val room = boundedNotice(roomName, 42).takeIf(String::isNotBlank) ?: return null
    val data = arrival.preview ?: return null
    val anchor = NoticeChatAnchor(arrival.room, arrival.id, group = true).takeIf { it.valid }
    return NoticePreview(room, "${data.sender}：${data.text}", data.sender, anchor, data.avatar)
}

/** The system count filters muted types, but the latest inbox page itself is not filtered. */
internal fun permitsInboxPreview(action: String, prefs: UserNoticePreferences): Boolean = when (action) {
    "comment", "reply", "food_comment", "food_reply" -> prefs.replies
    "mention", "mention_all" -> prefs.mentions
    "group_announcement" -> prefs.announcements
    "farm_harvest", "farm_visit", "farm_theft", "farm_theft_attempt", "farm_weather" -> prefs.farm
    else -> true
}

internal fun inboxNotice(notice: NotificationDto): NoticePreview {
    val sender = boundedNotice(notice.senderNickname, 36).ifBlank { boundedNotice(notice.senderUsername, 36) }
    val text = boundedNotice(notice.brief).ifBlank { "有一条新提醒" }
    val target = if (notice.actionType == "chat_message") {
        notice.targetId?.let { NoticeChatAnchor(it, group = false) }?.takeIf { it.valid }
    } else null
    return NoticePreview(
        if (sender.isNotBlank() && notice.actionType == "chat_message") sender else "深度社区 · 新提醒",
        text,
        sender.takeIf(String::isNotBlank),
        target,
        notice.senderAvatar
    )
}

/** The Android click payload contains only target identifiers and hashed account binding,
 * never a credential or preview. MainActivity still revalidates current membership. */
internal data class NoticeChatLaunch(val anchor: NoticeChatAnchor, val owner: String, val generation: Long) {
    override fun toString() = "NoticeChatLaunch(<redacted>)"
}

internal fun noticeOwner(userId: String?): String? {
    if (userId == null || !navId.matches(userId)) return null
    return MessageDigest.getInstance("SHA-256").digest(userId.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

internal fun noticeOwnerFromJson(json: String?): String? =
    json?.let { runCatching { noticeOwner(JSONObject(it).optString("id")) }.getOrNull() }

internal fun Intent.noticeChat(anchor: NoticeChatAnchor, owner: String) = apply {
    putExtra("notice_chat", anchor.conversation)
    putExtra("notice_message", anchor.message)
    putExtra("notice_group", anchor.group)
    putExtra("notice_owner", owner)
}

internal fun Intent.readNoticeChat(owner: String?, generation: Long): NoticeChatLaunch? {
    if (owner == null || getStringExtra("notice_owner") != owner) return null
    val anchor = NoticeChatAnchor(getStringExtra("notice_chat") ?: return null,
        getStringExtra("notice_message"), getBooleanExtra("notice_group", false))
    return anchor.takeIf { it.valid && (it.group || it.message == null) }
        ?.let { NoticeChatLaunch(it, owner, generation) }
}
