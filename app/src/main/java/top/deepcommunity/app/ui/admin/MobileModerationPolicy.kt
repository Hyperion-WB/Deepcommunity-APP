package top.deepcommunity.app.ui.admin

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val MOBILE_ADMIN_PAGE = 20
internal const val TITLE_LIMIT = 200
internal const val ANNOUNCEMENT_BODY_LIMIT = 20_000

internal fun canEnterMobileModeration(role: String?): Boolean =
    role == "super_admin" || role == "admin"

internal fun canManageSiteAnnouncements(role: String?): Boolean =
    role == "super_admin" || role == "admin" || role == "moderator"

internal fun canUseRootModeration(role: String?): Boolean = role == "super_admin"

internal enum class RecoveryAccountStatus(val wire: String, val label: String) {
    Deleting("deleting", "注销缓冲期"), Deactivated("deactivated", "已注销"),
}

internal data class OpsFilter(
    val action: String? = null,
    val operator: String = "",
    val from: String = "",
    val until: String = "",
) {
    fun validation(): String? {
        val start = from.trim().let { if (it.isEmpty()) null else validAdminDay(it) ?: return "开始日期请用 YYYY-MM-DD。" }
        val end = until.trim().let { if (it.isEmpty()) null else validAdminDay(it) ?: return "结束日期请用 YYYY-MM-DD。" }
        if (start != null && end != null && start > end) return "开始日期不能晚于结束日期。"
        return null
    }
}

private val isoDay = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
private fun validAdminDay(s: String): LocalDate? =
    if (!isoDay.matches(s)) null else runCatching { LocalDate.parse(s).takeIf { it.year > 0 } }.getOrNull()

private val sitereadClock = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.SIMPLIFIED_CHINESE)
    .withZone(ZoneId.of("Asia/Shanghai"))

internal fun adminDisplayTime(value: String?): String? =
    value?.let { runCatching { sitereadClock.format(Instant.parse(it)) }.getOrNull() }

internal fun announcementLevelName(level: String): String = when (level) {
    "info" -> "通知"
    "update" -> "更新"
    "warning" -> "提醒"
    else -> "公告"
}
