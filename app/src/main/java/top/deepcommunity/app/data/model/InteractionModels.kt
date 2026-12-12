package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ==============================
// 1. 表情反应聚合 (Reactions Summary & Batch)
// ==============================
@Serializable
data class ReactionSummaryDto(
    val counts: Map<String, Int> = emptyMap(),
    @SerialName("user_reactions")
    val userReactions: List<String> = emptyList()
)

@Serializable
data class ReactionBatchDto(
    val items: Map<String, ReactionSummaryDto> = emptyMap()
)

// ==============================
// 2. 群投票 (Group Polls)
// ==============================
@Serializable
data class GroupPollOptionDto(
    val id: Int,
    @SerialName("option_text")
    val optionText: String,
    @SerialName("vote_count")
    val voteCount: Int = 0,
    val percentage: Float = 0f,
    @SerialName("is_voted")
    val isVoted: Boolean = false
)

@Serializable
data class GroupPollDto(
    val id: String,
    @SerialName("room_id")
    val roomId: String? = null,
    val title: String,
    val description: String? = null,
    @SerialName("is_multiple")
    val isMultiple: Boolean = false,
    @SerialName("max_choices")
    val maxChoices: Int = 1,
    @SerialName("total_votes")
    val totalVotes: Int = 0,
    @SerialName("has_voted")
    val hasVoted: Boolean = false,
    @SerialName("is_expired")
    val isExpired: Boolean = false,
    @SerialName("expires_at")
    val expiresAt: String? = null,
    val options: List<GroupPollOptionDto> = emptyList()
)

@Serializable
data class GroupPollListDto(
    val items: List<GroupPollDto> = emptyList()
)

@Serializable
data class GroupPollCreateRequest(
    val title: String,
    val description: String? = null,
    val options: List<String>,
    @SerialName("is_multiple")
    val isMultiple: Boolean = false,
    @SerialName("max_choices")
    val maxChoices: Int = 1,
    @SerialName("duration_hours")
    val durationHours: Int = 72
)

@Serializable
data class GroupPollVoteRequest(
    @SerialName("option_ids")
    val optionIds: List<Int>
)
