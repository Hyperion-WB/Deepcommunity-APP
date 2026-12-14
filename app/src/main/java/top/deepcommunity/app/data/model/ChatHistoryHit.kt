package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import top.deepcommunity.app.core.common.FireworksEnvelope

@Serializable
data class ChatHistoryHit(
    val id: String,
    val content: String,
    @SerialName("msg_type") val type: String = "text",
    @SerialName("seq_id") val sequence: Long = 0,
    @SerialName("created_at") val createdAt: String,
    @SerialName("sender_username") val username: String = "",
    @SerialName("sender_nickname") val nickname: String = ""
) {
    fun displayPreview(): String = when (type) {
        "image" -> "[图片]"
        "poll" -> "[群投票]"
        "chain" -> "[成语接龙]"
        "feihua" -> "[飞花令]"
        "fortune", "fortune_card" -> "[签文]"
        "dice" -> "[掷骰子]"
        "checkin" -> "[群签到]"
        "post_share" -> "[分享帖子]"
        FireworksEnvelope.TYPE -> FireworksEnvelope.parse(content).preview
        "farm_notice", "farm_apology", "farm_rare_harvest", "farm_river" -> "[菜园消息]"
        else -> if (content.trimStart().startsWith("![") || content.trimStart().startsWith("<img", ignoreCase = true)) "[图片]"
            else if (type == "text") content.ifBlank { "[消息]" }
            else "[互动消息]"
    }
}
