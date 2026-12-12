package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FortuneStatusDto(
    val used: Int = 0,
    val limit: Int = 2,
    val remaining: Int = 2
)

@Serializable
data class FortuneResultDto(
    val tier: String = "good",
    val label: String = "上签",
    val grade: String = "中吉",
    val stars: Int = 4,
    val icon: String = "✨",
    val wish: String = "",
    val quote: String = "",
    val lucky: String = "",
    val remaining: Int = 0,
    val date: String? = null
)

@Serializable
data class IdiomChainDetailDto(
    val starter: String = "",
    @SerialName("current_char")
    val currentChar: String = "",
    val used: List<String> = emptyList(),
    val round: Int = 1,
    @SerialName("started_by")
    val startedBy: String? = null
)

@Serializable
data class IdiomChainStateDto(
    val active: Boolean = false,
    @SerialName("game_id")
    val gameId: String? = null,
    val state: IdiomChainDetailDto? = null,
    @SerialName("can_manage")
    val canManage: Boolean = false
)

@Serializable
data class IdiomAnswerRequest(
    val word: String
)

@Serializable
data class IdiomAnswerResponse(
    val ok: Boolean = false,
    val reason: String? = null,
    val state: IdiomChainDetailDto? = null
)

// ==============================
// 飞花令 (Feihua)
// ==============================
@Serializable
data class FeihuaFlagItemDto(
    val flag: String = "",
    val cnt: Int = 0
)

@Serializable
data class FeihuaStateDetailDto(
    val flag: String = "",
    @SerialName("flag_mode")
    val flagMode: String = "strict",
    @SerialName("duration_minutes")
    val durationMinutes: Int = 10,
    val starter: String = "",
    @SerialName("library_count")
    val libraryCount: Int = 0,
    val used: List<String> = emptyList(),
    val scores: Map<String, Int> = emptyMap(),
    val round: Int = 1
)

@Serializable
data class FeihuaStateDto(
    val active: Boolean = false,
    @SerialName("game_id")
    val gameId: String? = null,
    val state: FeihuaStateDetailDto? = null,
    @SerialName("remaining_seconds")
    val remainingSeconds: Int = 0,
    @SerialName("can_manage")
    val canManage: Boolean = false,
    val presets: List<Int> = listOf(5, 10, 15, 30),
    val flags: List<FeihuaFlagItemDto> = emptyList()
)

@Serializable
data class FeihuaStartRequest(
    val flag: String? = null,
    @SerialName("duration_minutes")
    val durationMinutes: Int? = null
)

@Serializable
data class FeihuaAnswerRequest(
    val verse: String,
    @SerialName("game_id")
    val gameId: String? = null
)

@Serializable
data class FeihuaAnswerResponse(
    val ok: Boolean = false,
    val reason: String? = null,
    val verse: String? = null,
    val info: String? = null,
    @SerialName("exp_gained")
    val expGained: Int? = null
)
