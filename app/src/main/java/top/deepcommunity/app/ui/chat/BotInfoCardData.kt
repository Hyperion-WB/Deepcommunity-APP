package top.deepcommunity.app.ui.chat

internal enum class BotInfoKind(val label: String) {
    Weather("天气快报"), Calendar("日历提醒"), History("历史上的今天");
    companion object {
        fun from(type: String?) = when (type) {
            "bot_weather" -> Weather
            "bot_calendar" -> Calendar
            "bot_history" -> History
            else -> null
        }
    }
}
internal data class BotInfoCardData(
    val kind: BotInfoKind, val title: String, val value: String, val details: List<String>, val updatedAt: String?,
)

/** The transport remains plain text for readers without this renderer. */
internal fun parseBotInfoCard(type: String?, text: String?): BotInfoCardData? {
    val kind = BotInfoKind.from(type) ?: return null
    if (text == null || text.length > 4_096) return null
    val lines = text.lineSequence().map { line ->
        line.filterNot { it.isISOControl() || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' }.trim()
    }.filter { it.isNotBlank() }.take(36).toList()
    if (lines.size < 2 || lines.size > 35) return null
    val details = mutableListOf<String>()
    var updatedAt: String? = null
    for (line in lines.drop(2)) {
        if (botSourceLabel.containsMatchIn(line)) continue
        if (botTimeLabel.containsMatchIn(line)) {
            if (kind == BotInfoKind.Weather) {
                // Old payloads include a textual provider after the timestamp.
                // Keep only the actual server timestamp, never the suffix.
                botTimestamp.find(line)?.value?.let { updatedAt = it }
            }
            continue
        }
        details += line
    }
    return BotInfoCardData(kind, lines[0], lines[1], details, updatedAt)
}

internal const val INITIAL_BOT_DETAILS = 3
private val botSourceLabel = Regex("^(?:资料来源|数据来源|来源)[：: ]")
private val botTimeLabel = Regex("^(?:更新|资料时间|资料截至|更新时间|数据时间|数据更新)[：: ]")
private val botTimestamp =
    Regex("""[0-9]{4}[-/][0-9]{1,2}[-/][0-9]{1,2}[ T][0-9]{1,2}:[0-9]{2}(?::[0-9]{2})?""")
