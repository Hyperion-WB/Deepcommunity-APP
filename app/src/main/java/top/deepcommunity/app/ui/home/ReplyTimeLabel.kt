package top.deepcommunity.app.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class ReplyTime(val label: String, val exact: String)
internal fun replyTime(raw: String?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): ReplyTime? {
    val time = raw?.takeIf { it.isNotBlank() }?.let {
        runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull()
    } ?: return null
    val exact = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone).format(time)
    val minutes = (now.epochSecond - time.epochSecond).coerceAtLeast(0) / 60
    val relative = when {
        minutes < 1 -> "刚刚"
        minutes < 60 -> "${minutes}分钟前"
        minutes < 24 * 60 -> "${minutes / 60}小时前"
        minutes < 7 * 24 * 60 -> "${minutes / (24 * 60)}天前"
        else -> exact
    }
    return ReplyTime("最近回复 · $relative", "最近回复 · $exact")
}

@Composable
internal fun ReplyTimeLabel(raw: String?, compact: Boolean) {
    val time = remember(raw) { replyTime(raw) } ?: return
    Text(time.label, modifier = Modifier.semantics { contentDescription = time.exact },
        color = MaterialTheme.colorScheme.primary, maxLines = 1,
        overflow = TextOverflow.Ellipsis, fontSize = if (compact) 10.sp else 11.sp)
}
