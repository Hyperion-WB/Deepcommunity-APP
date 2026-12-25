package top.deepcommunity.app.ui.chat

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import top.deepcommunity.app.core.common.FireworksEnvelope
import top.deepcommunity.app.core.common.ARTIST_MESSAGE_TYPE
import top.deepcommunity.app.core.common.artistPreview
import top.deepcommunity.app.core.common.looksLikeArtistSnapshot
import top.deepcommunity.app.core.common.parseChatArticleShare
import top.deepcommunity.app.core.notification.groupInstant
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto

private val spaces = Regex("\\s+")
private val mediaPath = Regex("(?i)(?:https?://[^\\s/)]+)?/(?:uploads|media)/[^\\s<>()]+\\.(?:png|webp|gif|jpe?g|avif)(?:[?#][^\\s<>()]*)?|https?://[^\\s<>()]+\\.(?:png|webp|gif|jpe?g|avif)(?:[?#][^\\s<>()]*)?")
private val markdownImage = Regex("!\\[[^\\]]*\\]\\([^)]*\\)")
private val htmlImage = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
private val senderPrefix = Regex("^([^：:\\n]{1,80})(：|: +)(.*)$", RegexOption.DOT_MATCHES_ALL)
private val messageLabels = mapOf(
    "image" to "[图片]", "sticker" to "[表情]", "dice" to "[骰子]",
    "poll" to "[群投票]", "chain" to "[成语接龙]", "feihua" to "[飞花令]",
    "checkin" to "[群签到]", "post_share" to "[文章分享]",
    "fortune" to "[签文分享]", "fortune_card" to "[签文分享]",
    "farm_river" to "[鱼获分享]", "farm_rare_harvest" to "[菜园收获]",
    "farm_notice" to "[菜园通知]", "farm_apology" to "[菜园消息]",
    "system" to "[系统消息]", "group_announcement" to "[群公告]",
    "voice" to "[语音]", "audio" to "[语音]", "file" to "[文件]",
    "video" to "[视频]", "identity_card" to "[身份卡]", "undercover_end" to "[卧底结算]",
    "bot_weather" to "[天气查询]", "bot_calendar" to "[节日查询]", "bot_history" to "[历史上的今天]",
    "bot_search" to "[搜索结果]"
)
private fun cleanLine(value: String) = value.replace(spaces, " ").trim()
private fun mediaLabel(value: String) =
    if (value.contains("/uploads/stickers/", ignoreCase = true)) "[表情]" else "[图片]"

/** Display only text or a meaningful media/card label, never an upload path or a structured payload. */
private fun plainPreview(value: String): String {
    val clean = htmlImage.replace(markdownImage.replace(value) { mediaLabel(it.value) }) { mediaLabel(it.value) }
    return cleanLine(mediaPath.replace(clean) { mediaLabel(it.value) })
}

private fun safeSummary(summary: String, group: Boolean): String {
    val value = summary.trim()
    if (value.isBlank()) return "暂无消息"
    if (value == "[该消息已撤回]") return "[消息已撤回]"
    if (group) FireworksEnvelope.groupSnapshot(value)?.let { return it }
    val prefixed = if (group) senderPrefix.matchEntire(value) else null
    val body = prefixed?.groupValues?.get(3)?.trim() ?: value
    val preview = when {
        looksLikeArtistSnapshot(body) -> artistPreview(body)
        body.startsWith("{") -> "[互动消息]"
        else -> plainPreview(body)
    }
    return if (prefixed != null) cleanLine(prefixed.groupValues[1] + prefixed.groupValues[2] + preview).take(140)
        else preview.ifEmpty { "暂无消息" }.take(140)
}

private fun messagePreview(message: ChatMessageDto): String {
    if (message.msgType == ARTIST_MESSAGE_TYPE) return artistPreview(message.content)
    if (message.msgType == FireworksEnvelope.TYPE) return FireworksEnvelope.parse(message.content).preview
    messageLabels[message.msgType]?.let { return it }
    if (message.msgType == "text" && parseChatArticleShare(message.content, structured = false) != null) return "[文章分享]"
    if (parseCommunityChatCard(message.msgType, message.content, group = message.roomId != null) is CommunityChatCard.Identity) return "[身份卡]"
    if (message.msgType != "text" && message.content.trimStart().startsWith("{")) return "[互动消息]"
    return plainPreview(message.content).ifEmpty { "暂无消息" }
}

internal fun latestDirectPreview(conversation: ConversationDto): String {
    val message = conversation.lastMessage
    val summary = conversation.lastMessagePreview.orEmpty()
    if (message?.isRecalled == true || summary.trim() == "[该消息已撤回]") return "[消息已撤回]"
    return (message?.let(::messagePreview) ?: safeSummary(summary, group = false)).take(140)
}

internal fun latestGroupPreview(group: GroupRoomDto): String {
    val summary = group.lastMessagePreview.orEmpty()
    val message = group.lastMessage
    if (message?.isRecalled == true || summary.trim() == "[该消息已撤回]") return "[消息已撤回]"
    if (message == null) return safeSummary(summary, group = true)
    // The complete message is the authoritative type/name. Older summaries can be
    // raw JSON, a URL, or a stale username; do not let those override the new row.
    val sender = listOf(message.senderNickname, message.sender?.nickname, message.senderUsername, message.sender?.username)
        .firstOrNull { !it.isNullOrBlank() }?.let(::cleanLine).orEmpty()
    val body = messagePreview(message)
    return (if (sender.isEmpty()) body else "$sender：$body").take(140)
}

/** A compact, calendar-correct conversation timestamp. Invalid wire values are not displayed. */
internal fun conversationTimeLabel(raw: String?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    if (raw.isNullOrBlank()) return ""
    val instant = groupInstant(raw)
    val today = now.atZone(zone).toLocalDate()
    val local = instant?.atZone(zone)
    val date = local?.toLocalDate() ?: runCatching { LocalDate.parse(raw) }.getOrNull() ?: return ""
    return when {
        date == today && local != null -> local.format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT))
        date == today -> "今天"
        date == today.minusDays(1) -> "昨天"
        date.year == today.year -> date.format(DateTimeFormatter.ofPattern("MM-dd", Locale.ROOT))
        else -> date.toString()
    }
}
