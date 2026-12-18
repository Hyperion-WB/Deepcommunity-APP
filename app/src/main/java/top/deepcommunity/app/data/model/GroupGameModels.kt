package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UndercoverMatchDto(
    val phase: String,
    val count: Int,
    val target: Int,
    val min: Int,
    @SerialName("remaining_seconds") val remainingSeconds: Int,
    val joined: Boolean,
    val confirmed: Boolean = false,
    @SerialName("game_id") val gameId: String? = null,
    @SerialName("round_id") val roundId: String? = null
)

@Serializable
data class UndercoverMatchRequest(
    val action: String,
    @SerialName("round_id") val roundId: String? = null
)

@Serializable
data class UndercoverHistoryPageDto(
    val date: String,
    val page: Int,
    @SerialName("has_more") val hasMore: Boolean,
    val items: List<UndercoverHistoryGameDto> = emptyList()
)

@Serializable
data class UndercoverHistoryGameDto(
    val id: String,
    @SerialName("created_at") val createdAt: String,
    val mode: String,
    val round: Int,
    val winner: String? = null,
    val reason: String? = null,
    val players: List<UndercoverPlayerDto> = emptyList()
)


@Serializable
data class DrawGuessNextRoundRequest(
    @SerialName("round_id") val roundId: String,
    val role: String
)
