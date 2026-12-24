package top.deepcommunity.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UnifiedSearchRequest(
    val q: String,
    val kind: String = "all",
    val page: Int = 1
)

@Immutable
@Serializable
data class UnifiedSearchHit(
    val id: String,
    val target: String,
    @SerialName("target_id") val targetId: String,
    val title: String = "",
    val excerpt: String = "",
    @SerialName("created_at") val createdAt: String = "",
    val sender: String = ""
)

@Serializable
data class UnifiedSearchGroup(
    val items: List<UnifiedSearchHit> = emptyList(),
    @SerialName("has_more") val hasMore: Boolean = false
)

@Serializable
data class UnifiedSearchResponse(
    val groups: Map<String, UnifiedSearchGroup> = emptyMap(),
    val page: Int = 1
)

@Immutable
@Serializable
data class UnifiedMessageContextRow(
    val id: String,
    val content: String,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("sender_username") val senderUsername: String = "",
    @SerialName("sender_nickname") val senderNickname: String? = null,
    @SerialName("msg_type") val msgType: String = "text"
)
