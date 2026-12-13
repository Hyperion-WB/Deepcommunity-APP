package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupRoomDto

internal fun latestGroupPreview(group: GroupRoomDto): String {
    val summary = group.lastMessagePreview?.trim().orEmpty()
    val message = group.lastMessage
    if (summary.isNotBlank() && !isMediaOnly(summary) && !summary.startsWith("{")) {
        return summary.replace(Regex("\\s+"), " ").take(140)
    }
    if (message == null) {
        if (isMediaOnly(summary)) return "[图片]"
        return "暂无消息"
    }
    val body = summarizeGroupContent(message)
    val sender = message.senderNickname.orEmpty().trim().ifEmpty { message.senderUsername.orEmpty().trim() }
    return (if (sender.isEmpty()) body else "$sender：$body").take(140)
}

private fun isMediaOnly(value: String): Boolean =
    value.startsWith("![") || value.startsWith("<img", ignoreCase = true) ||
        Regex("(?i)^(?:https?://|/uploads/|/media/)[^\\s]+[.](png|webp|gif|jpe?g|avif)(?:[?#][^\\s]*)?$").matches(value)

private fun summarizeGroupContent(message: ChatMessageDto): String {
    if (message.isRecalled) return "[消息已撤回]"
    val value = message.content.trim()
    return when (message.msgType) {
        "image" -> "[图片]"
        "sticker" -> "[表情]"
        "dice" -> "[骰子]"
        "poll" -> "[群投票]"
        "chain" -> "[成语接龙]"
        "feihua" -> "[飞花令]"
        "checkin" -> "[群签到]"
        "post_share" -> "[文章分享]"
        "fortune", "fortune_card" -> "[签文分享]"
        "farm_river" -> "[鱼获分享]"
        "farm_rare_harvest" -> "[菜园收获]"
        "farm_fireworks" -> "[烟花红包]"
        "system", "group_announcement" -> "[群公告]"
        else -> if (isMediaOnly(value)) "[图片]" else if (value.startsWith("{") && message.msgType != "text") "[互动消息]"
            else value.replace(Regex("\\s+"), " ").ifEmpty { "暂无消息" }
    }
}
