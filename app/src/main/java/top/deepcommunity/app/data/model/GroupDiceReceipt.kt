package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Acknowledgement from POST /groups/{room_id}/dice, not a chat timeline message. */
@Serializable
data class GroupDiceReceipt(
    val ok: Boolean = false,
    val points: Int? = null,
    @SerialName("msg_id") val messageId: String? = null,
)
