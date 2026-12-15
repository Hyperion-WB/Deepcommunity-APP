package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AdminReportDto(
    val id: Long,
    @SerialName("target_type") val targetType: String,
    @SerialName("target_id") val targetId: String,
    @SerialName("reason_type") val reasonType: String,
    @SerialName("reason_label") val reasonLabel: String? = null,
    val description: String = "",
    @SerialName("image_url") val imageUrl: String? = null,
    val status: String,
    @SerialName("status_label") val statusLabel: String? = null,
    @SerialName("resolve_note") val resolveNote: String = "",
    @SerialName("created_at") val createdAt: String,
    @SerialName("handled_at") val handledAt: String? = null,
    @SerialName("reporter_username") val reporterUsername: String? = null
)

@Serializable
data class AdminPendingReportCount(val count: Int = 0)

@Serializable
data class AdminReportReceipt(val status: String, val idempotent: Boolean = false)
