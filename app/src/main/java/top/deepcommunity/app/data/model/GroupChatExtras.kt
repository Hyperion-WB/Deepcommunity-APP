package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OfficialStickerCatalog(val series: List<OfficialStickerSeries> = emptyList())

@Serializable
data class OfficialStickerSeries(val id: String, val name: String, val items: List<StickerItemDto> = emptyList())

@Serializable
data class GroupAnnouncement(
    val id: String,
    val content: String,
    @SerialName("created_by_username") val username: String? = null,
    @SerialName("created_by_nickname") val nickname: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("room_id") val roomId: String? = null
)

@Serializable
data class PublishAnnouncementRequest(val content: String)

@Serializable
data class ChatMutationReceipt(val ok: Boolean = false)

@Serializable
data class RecalledOriginal(val content: String = "")
