package top.deepcommunity.app.data.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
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
    val startedBy: String? = null,
    @SerialName("current_sound")
    val currentSound: String? = null
)

@Serializable
data class IdiomChainStateDto(
    val active: Boolean = false,
    @SerialName("game_id")
    val gameId: String? = null,
    val state: IdiomChainDetailDto? = null,
    @SerialName("can_manage")
    val canManage: Boolean = false,
    @SerialName("fair_play")
    val fairPlay: IdiomFairPlayDto? = null
)

@Serializable
data class IdiomFairPlayDto(
    @SerialName("cooldown_seconds")
    val cooldownSeconds: Int = 0,
    @SerialName("cooldown_total")
    val cooldownTotal: Int = 5,
    @SerialName("challenge_id")
    val challengeId: String? = null,
    @SerialName("challenge_kind")
    val challengeKind: String? = null,
    @SerialName("challenge_seconds")
    val challengeSeconds: Int = 0
)

@Serializable
data class IdiomChallengeImageDto(
    @SerialName("image_base64")
    val imageBase64: String = ""
)

@Serializable
data class IdiomVerifyRequest(
    @SerialName("game_id")
    val gameId: String,
    @SerialName("challenge_id")
    val challengeId: String,
    val token: String
)

@Serializable
data class IdiomVerifyResponse(
    val verified: Boolean = false,
    @SerialName("fair_play")
    val fairPlay: IdiomFairPlayDto? = null
)

/** Only a successful HTTP answer is a scored attempt. HTTP rejection and unknown
 * delivery must not be rendered as an incorrect answer. */
sealed interface IdiomSubmission {
    data object Loading : IdiomSubmission
    data class Accepted(val answer: IdiomAnswerResponse) : IdiomSubmission
    data class Rejected(
        val message: String,
        val code: Int? = null,
        val retryAfterSeconds: Int? = null,
        val uncertain: Boolean = false
    ) : IdiomSubmission
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class IdiomAnswerRequest(
    val word: String,
    @SerialName("game_id")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val gameId: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val round: Int? = null,
)

internal fun IdiomChainStateDto.idiomAnswerFor(
    word: String,
    displayedGameId: String?,
    displayedRound: Int,
): IdiomAnswerRequest? {
    val turn = state ?: return null
    val currentId = gameId?.takeIf { it.isNotBlank() }
    if (!active || word.isBlank() || turn.round < 1 ||
        currentId != displayedGameId?.takeIf { it.isNotBlank() } || turn.round != displayedRound
    ) return null
    // Servers predating game_id keep accepting the original word-only contract.
    return IdiomAnswerRequest(word.trim(), currentId, turn.round.takeIf { currentId != null })
}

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

// ==============================
// 午餐转盘 (Lunch Wheel)
// ==============================
@Serializable
data class LunchDishDto(
    val id: String = "",
    val name: String = "",
    val mine: Boolean = false
)

@Serializable
data class LunchGroupPoolDto(
    @SerialName("pool_id")
    val poolId: String = "",
    val status: String = "open",
    @SerialName("freeze_time")
    val freezeTime: String = "11:30",
    val cap: Int = 24,
    val dishes: List<LunchDishDto> = emptyList(),
    @SerialName("my_count")
    val myCount: Int = 0,
    @SerialName("spin_used")
    val spinUsed: Int = 0,
    @SerialName("spin_left")
    val spinLeft: Int = 10,
    @SerialName("can_manage")
    val canManage: Boolean = false
)

@Serializable
data class LunchPersonalPresetDto(
    val options: List<String> = emptyList(),
    val limit: Int = 20
)

@Serializable
data class LunchWheelStateDto(
    val personal: LunchPersonalPresetDto = LunchPersonalPresetDto(),
    val group: LunchGroupPoolDto? = null
)

@Serializable
data class LunchDishCreateRequest(
    val name: String
)

@Serializable
data class LunchSpinResponse(
    val ok: Boolean = false,
    val dish: String = "",
    val index: Int = 0,
    val options: List<String> = emptyList(),
    val message: String = "",
    val intro: String = "",
    @SerialName("spin_left")
    val spinLeft: Int = 0
)

// ==============================
// 谁是卧底 (Undercover)
// ==============================
@Serializable
data class UndercoverPlayerDto(
    val id: String = "",
    val name: String = "",
    val alive: Boolean = true
)

@Serializable
data class UndercoverSpeechDto(
    val id: String = "",
    val text: String = ""
)

@Serializable
data class UndercoverSolutionDto(
    val civilian: String = "",
    @SerialName("undercover_word")
    val undercoverWord: String = "",
    @SerialName("undercover_ids")
    val undercoverIds: List<String> = emptyList()
)

@Serializable
data class UndercoverActiveSessionDto(
    val id: String = "",
    val phase: String = "lobby",
    val players: Int = 0,
    val round: Int = 0,
    val mode: String = "free",
    val joined: Boolean = false,
    val host: String = ""
)

@Serializable
data class UndercoverStateDto(
    val id: String? = null,
    val phase: String = "idle",
    val round: Int = 0,
    @SerialName("viewer_id")
    val viewerId: String = "",
    @SerialName("min_players")
    val minPlayers: Int = 3,
    @SerialName("max_players")
    val maxPlayers: Int = 10,
    @SerialName("server_time")
    val serverTime: Long = 0,
    val deadline: Long? = null,
    val mode: String = "free",
    val turn: String? = null,
    @SerialName("can_speak")
    val canSpeak: Boolean = false,
    @SerialName("vote_targets")
    val voteTargets: List<String> = emptyList(),
    @SerialName("current_speaker")
    val currentSpeaker: String? = null,
    val players: List<UndercoverPlayerDto> = emptyList(),
    val joined: Boolean = false,
    @SerialName("is_host")
    val isHost: Boolean = false,
    @SerialName("can_manage")
    val canManage: Boolean = false,
    val alive: Boolean = false,
    @SerialName("my_word")
    val myWord: String? = null,
    @SerialName("my_vote")
    val myVote: String? = null,
    val spoke: Boolean = false,
    @SerialName("vote_count")
    val voteCount: Int = 0,
    val speeches: List<UndercoverSpeechDto> = emptyList(),
    @SerialName("public_votes")
    val publicVotes: Map<String, String> = emptyMap(),
    val winner: String? = null,
    val reason: String? = null,
    val solution: UndercoverSolutionDto? = null,
    @SerialName("active_games")
    val activeGames: List<UndercoverActiveSessionDto> = emptyList()
)

@Serializable
data class UndercoverActionRequest(
    val action: String,
    val mode: String = "free",
    val turn: String? = null,
    @SerialName("game_id")
    val gameId: String? = null,
    val round: Int? = null,
    val text: String = "",
    val target: String? = null
)

// ==============================
// 你画我猜 (Draw & Guess)
// ==============================
@Serializable
data class DrawGuessBoardSummaryDto(
    @SerialName("board_id")
    val boardId: String = "",
    @SerialName("drawer_name")
    val drawerName: String = "",
    val status: String = "drawing",
    @SerialName("participant_count")
    val participantCount: Int = 0,
    @SerialName("ends_at")
    val endsAt: Long = 0
)

@Serializable
data class DrawGuessBoardListDto(
    val boards: List<DrawGuessBoardSummaryDto> = emptyList()
)

@Serializable
data class DrawPointDto(
    val x: Float = 0f,
    val y: Float = 0f
)

@Serializable
data class DrawStrokeDto(
    val color: String = "#000000",
    val width: Float = 6f,
    val points: List<DrawPointDto> = emptyList()
)

@Serializable
data class DrawGuessGuessItemDto(
    @SerialName("user_id")
    val userId: String? = null,
    val name: String = "",
    val text: String = "",
    val correct: Boolean = false
)

@Serializable
data class DrawGuessScoreDto(
    @SerialName("user_id")
    val userId: String = "",
    val score: Int = 0,
    val name: String = ""
)

@Serializable
data class DrawGuessBoardStateDto(
    @SerialName("board_id")
    val boardId: String = "",
    @SerialName("round_id")
    val roundId: String = "",
    @SerialName("participant_count")
    val participantCount: Int = 0,
    @SerialName("round_no")
    val roundNo: Int = 1,
    val status: String = "drawing",
    @SerialName("drawer_id")
    val drawerId: String = "",
    @SerialName("drawer_name")
    val drawerName: String = "",
    @SerialName("is_drawer")
    val isDrawer: Boolean = false,
    val answer: String? = null,
    @SerialName("answer_mask")
    val answerMask: String = "",
    @SerialName("answer_length")
    val answerLength: Int = 0,
    val hint: String = "",
    @SerialName("hint_revealed")
    val hintRevealed: Int = 0,
    @SerialName("can_request_hint")
    val canRequestHint: Boolean = false,
    @SerialName("can_reveal_hint")
    val canRevealHint: Boolean = false,
    @SerialName("guessed_names")
    val guessedNames: List<String> = emptyList(),
    @SerialName("my_guessed")
    val myGuessed: Boolean = false,
    @SerialName("ends_at")
    val endsAt: Long = 0,
    @SerialName("server_time")
    val serverTime: Long = 0,
    @SerialName("ended_reason")
    val endedReason: String? = null,
    @SerialName("canvas_version")
    val canvasVersion: Int = 0,
    val strokes: List<DrawStrokeDto> = emptyList(),
    @SerialName("winner_name")
    val winnerName: String? = null,
    val joined: Boolean = false,
    @SerialName("can_end")
    val canEnd: Boolean = false,
    val guesses: List<DrawGuessGuessItemDto> = emptyList(),
    val scores: List<DrawGuessScoreDto> = emptyList()
)

@Serializable
data class DrawGuessCreateBoardRequest(
    @SerialName("duration_seconds")
    val durationSeconds: Int = 120,
    val category: String? = null,
    val answer: String? = null,
    val hint: String? = null
)

@Serializable
data class DrawGuessRoundRequest(
    @SerialName("round_id")
    val roundId: String
)

@Serializable
data class DrawGuessCanvasRequest(
    @SerialName("round_id")
    val roundId: String,
    @SerialName("canvas_version")
    val canvasVersion: Int
)

@Serializable
data class DrawGuessStrokeRequest(
    @SerialName("round_id")
    val roundId: String,
    @SerialName("canvas_version")
    val canvasVersion: Int,
    val color: String,
    val width: Float,
    val points: List<DrawPointDto>
)

@Serializable
data class DrawGuessInputRequest(
    @SerialName("round_id")
    val roundId: String,
    val text: String
)
