package top.deepcommunity.app.ui.chat

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class HistoryQuery(
    val text: String = "",
    val sender: String = "",
    val kind: String = "all",
    val dayFrom: String? = null,
    val dayUntil: String? = null
) {
    internal fun normalized(group: Boolean): HistoryQuery? {
        val words = text.trim().take(50)
        if (!group) return words.takeIf { it.isNotEmpty() }?.let { HistoryQuery(text = it) }
        val from = parsedDay(dayFrom)
        val until = parsedDay(dayUntil)
        if ((dayFrom != null && from == null) || (dayUntil != null && until == null) ||
            (from != null && until != null && from > until)) return null
        val clean = HistoryQuery(words, sender.trim().take(64), kind.takeIf { it in setOf("all", "image", "link") } ?: "all",
            from?.toString(), until?.toString())
        return clean.takeIf { words.isNotBlank() || clean.sender.isNotBlank() || clean.kind != "all" ||
            clean.dayFrom != null || clean.dayUntil != null }
    }
}

private fun parsedDay(day: String?): LocalDate? =
    day?.let { runCatching { LocalDate.parse(it) }.getOrNull()?.takeIf { date -> date.year in 1..9998 } }

// The picker represents a date at UTC midnight. Send the calendar date, not
// a timezone-adjusted instant; the server applies its Asia/Shanghai day bounds.
internal fun pickedHistoryDay(millis: Long?): String? =
    millis?.let { Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate().toString() }

internal fun historyPickerMillis(day: String?): Long? =
    parsedDay(day)?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli()
