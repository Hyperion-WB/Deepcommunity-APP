package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.data.model.GroupCheckinStatusDto

internal sealed interface QuickGroupCheckin {
    val label: String
    data class Ready(val word: String, val slot: String?, val used: Int) : QuickGroupCheckin {
        override val label = "群签到"
    }
    data class Blocked(override val label: String, val reason: String) : QuickGroupCheckin
}

internal fun quickGroupCheckinStatus(status: GroupCheckinStatusDto?): QuickGroupCheckin {
    val word = status?.text?.trim()?.takeIf(String::isNotBlank)
    val used = status?.used
    val remaining = status?.remaining
    val slots = status?.slots
    val doneSlots = status?.doneSlots
    val inSlot = status?.inSlot
    if (word == null || used == null || used < 0 || remaining == null || remaining < 0 ||
        slots == null || doneSlots == null || inSlot == null) {
        return QuickGroupCheckin.Blocked("群签到", "暂未获取群签到规则，请重试。")
    }
    if (remaining == 0) return QuickGroupCheckin.Blocked("已签到", "今天的群签到次数已用完。")
    val currentSlot = status.currentSlot?.takeIf(String::isNotBlank)
    if (!inSlot) return QuickGroupCheckin.Blocked("未到签到时间", "当前不在群设置的签到时段内。")
    if (slots.isNotEmpty()) {
        if (currentSlot == null || slots.none { it.name == currentSlot }) {
            return QuickGroupCheckin.Blocked("未到签到时间", "当前不在群设置的签到时段内。")
        }
        if (currentSlot in doneSlots) return QuickGroupCheckin.Blocked("已签到", "「$currentSlot」已经签到，不会重复发送。")
    } else if (used > 0) {
        // With no named windows, one quick action per day avoids extra chat messages.
        return QuickGroupCheckin.Blocked("已签到", "今天已完成群签到，不会重复发送。")
    }
    return QuickGroupCheckin.Ready(word, currentSlot, used)
}
