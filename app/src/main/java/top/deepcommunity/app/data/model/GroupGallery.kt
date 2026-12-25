package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GroupGalleryPage(
    val items: List<GroupGalleryItem> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("artist_scope") val artistScope: Boolean = false
)

@Serializable
data class GroupGalleryItem(
    @SerialName("message_id") val messageId: String,
    @SerialName("created_at") val createdAt: String,
    val kind: String,
    val status: String,
    val author: String,
    val mine: Boolean = false,
    val images: List<String> = emptyList(),
    val favorited: Boolean = false
)

@Serializable
internal data class ArtistReferenceReceipt(@SerialName("reference_id") val referenceId: String)

@Serializable
internal data class GalleryFavoriteReceipt(val favorited: Boolean)
