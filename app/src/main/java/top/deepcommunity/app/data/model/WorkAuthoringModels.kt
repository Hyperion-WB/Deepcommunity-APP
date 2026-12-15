package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BookWritingDraft(
    val kind: String = "short",
    @SerialName("book_id") val bookId: String? = null,
    val title: String = "",
    val description: String = "",
    @SerialName("cover_image") val coverImage: String? = null,
    @SerialName("source_type") val sourceType: String = "",
    @SerialName("source_note") val sourceNote: String = "",
    @SerialName("source_ack") val sourceAck: Boolean = false,
    @SerialName("request_id") val requestId: String? = null,
)

@Serializable
data class AuthorSerialDto(
    val id: String,
    val title: String,
    val completed: Boolean = false,
    @SerialName("next_chapter") val nextChapter: Int? = null,
)

@Serializable
data class SerialStatusUpdate(val completed: Boolean)

@Serializable
data class SerialStatusReceipt(val ok: Boolean = false)
