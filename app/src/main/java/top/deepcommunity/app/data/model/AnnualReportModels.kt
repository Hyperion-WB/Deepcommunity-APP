package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AnnualReportWindow(
    val year: Int? = null,
    @SerialName("server_now") val serverNow: Long = 0,
    @SerialName("next_change_at") val nextChangeAt: Long = 0,
) {
    fun availableYear(): Int? = year?.takeIf { it in 2000..2200 && nextChangeAt > serverNow && serverNow > 0 }
    fun remainingMillis(): Long = (nextChangeAt - serverNow).coerceIn(0L, 366L * 24 * 60 * 60 * 1000)
}

@Serializable data class AnnualCalendarDay(val date: String, val count: Long = 0, val checked: Boolean = false)
@Serializable data class AnnualTopPost(val title: String = "", val likes: Long = 0)
@Serializable data class AnnualFriend(val name: String = "", val days: Long = 0, val exchanges: Long = 0, val people: Long = 0)
@Serializable data class AnnualHobbies(
    @SerialName("reading_seconds") val readingSeconds: Long? = null,
    @SerialName("chess_games") val chessGames: Long? = null,
    @SerialName("farm_units") val farmUnits: Long? = null,
)
@Serializable data class AnnualScenes(
    val year: Int,
    @SerialName("display_name") val displayName: String = "",
    val months: List<Long> = emptyList(),
    val likes: Long = 0,
    val comments: Long = 0,
    val checkins: Long = 0,
    val calendar: List<AnnualCalendarDay> = emptyList(),
    val joined: String = "",
    @SerialName("as_of") val asOf: String = "",
    @SerialName("days_since_join") val daysSinceJoin: Long = 0,
    val top: AnnualTopPost? = null,
    val friend: AnnualFriend? = null,
    val hobbies: AnnualHobbies = AnnualHobbies(),
) {
    fun safeMonths() = List(12) { i -> months.getOrNull(i)?.coerceAtLeast(0) ?: 0L }
    fun totalPosts() = safeMonths().fold(0L) { sum, v -> sum + v.coerceAtMost(Long.MAX_VALUE / 12) }
}
@Serializable data class AnnualArchiveEntry(val year: Int, @SerialName("updated_at") val updatedAt: String = "")
@Serializable data class AnnualArchiveSaved(val saved: Int)
