package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserNoticePreferences(
    val replies: Boolean = true,
    val mentions: Boolean = true,
    val announcements: Boolean = true,
    val farm: Boolean = true,
    val quiet: Boolean = false,
    val start: String = "22:00",
    val end: String = "08:00"
) {
    fun canSave(): Boolean = TIME.matches(start) && TIME.matches(end) && (!quiet || start != end)

    private companion object {
        val TIME = Regex("^(?:[01][0-9]|2[0-3]):[0-5][0-9]$")
    }
}

@Serializable
data class OwnReport(
    val id: Long,
    @SerialName("target_type") val targetType: String,
    @SerialName("target_id") val targetId: String,
    @SerialName("reason_label") val reason: String,
    val description: String = "",
    val status: String = "pending",
    @SerialName("status_label") val statusLabel: String,
    @SerialName("resolve_note") val resolution: String = "",
    @SerialName("created_at") val createdAt: String,
    @SerialName("handled_at") val handledAt: String? = null
)
