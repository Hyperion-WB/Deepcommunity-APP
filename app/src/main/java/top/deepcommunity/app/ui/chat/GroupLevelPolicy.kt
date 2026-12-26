package top.deepcommunity.app.ui.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class GroupLevelProgress(
    val level: Int,
    @SerialName("in_level") val inLevel: Int,
    val need: Int,
    val total: Long,
    @SerialName("display_unlimited") val displayUnlimited: Boolean = false,
) {
    val displayXp: String get() = if (displayUnlimited) "∞" else "$total XP"
    val fraction: Float? get() = if (need > 0) (inLevel.toFloat() / need).coerceIn(0f, 1f) else null
    val remaining: Int get() = if (need > 0) need - inLevel.coerceIn(0, need) else 0
}

@Serializable
internal data class GroupLevelEntry(
    val rank: Int,
    @SerialName("user_id") val userId: String,
    val username: String,
    val nickname: String? = null,
    @SerialName("badge_name") val badge: String? = null,
    val progress: GroupLevelProgress,
)

@Serializable
internal data class GroupLevels(
    val items: List<GroupLevelEntry>,
    @SerialName("my_progress") val own: GroupLevelProgress? = null,
)

@Serializable
internal data class GroupCheckinSlot(val name: String, val start: String, val end: String)

@Serializable
internal data class GroupCheckinSettings(
    val text: String,
    val slots: List<GroupCheckinSlot> = emptyList(),
    @SerialName("times_per_day") val times: Int,
    val exp: Int,
    @SerialName("daily_exp_cap") val expCap: Int,
)

@Serializable
internal data class SaveGroupCheckin(val text: String, val slots: List<GroupCheckinSlot>)

internal object GroupCheckinRules {
    private val timeForm = Regex("([0-9]{1,2}):([0-9]{2})")

    private fun canonicalTime(value: String): String? {
        val match = timeForm.matchEntire(value.trim()) ?: return null
        val hours = match.groupValues[1].toInt()
        val minutes = match.groupValues[2].toInt()
        if (hours !in 0..23 || minutes !in 0..59) return null
        return hours.toString().padStart(2, '0') + ":" + minutes.toString().padStart(2, '0')
    }

    fun payload(text: String, slots: List<GroupCheckinSlot>): SaveGroupCheckin {
        val keyword = text.trim()
        require(keyword.isNotBlank() && keyword.codePointCount(0, keyword.length) <= 32) { "请输入 1–32 字的签到语。" }
        require(slots.size <= 5) { "最多配置 5 个时段。" }
        val used = mutableSetOf<String>()
        val clean = slots.mapIndexed { index, item ->
            val name = item.name.trim()
            require(name.isNotBlank() && name.codePointCount(0, name.length) <= 16) { "请填写第 ${index + 1} 个时段名称（1–16 字）。" }
            require(used.add(name)) { "时段名称不可重复，否则会共用一次打卡额度。" }
            val start = requireNotNull(canonicalTime(item.start)) { "第 ${index + 1} 个时段的开始时间无效，请填写 00:00–23:59。" }
            val end = requireNotNull(canonicalTime(item.end)) { "第 ${index + 1} 个时段的结束时间无效，请填写 00:00–23:59。" }
            GroupCheckinSlot(name, start, end)
        }
        return SaveGroupCheckin(keyword, clean)
    }
}
