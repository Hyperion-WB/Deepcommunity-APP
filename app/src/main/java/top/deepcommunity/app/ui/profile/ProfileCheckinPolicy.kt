package top.deepcommunity.app.ui.profile

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val siteZone = ZoneId.of("Asia/Shanghai")

internal fun siteCheckinDay(at: Instant = Instant.now()): String = at.atZone(siteZone).toLocalDate().toString()

internal fun siteMidnightDelay(at: Instant = Instant.now()): Long =
    Duration.between(at, at.atZone(siteZone).toLocalDate().plusDays(1).atStartOfDay(siteZone).toInstant())
        .toMillis().coerceAtLeast(1000L)

internal fun verifiedCheckinDay(serverDay: String?, fallback: String): String =
    serverDay?.let { runCatching { LocalDate.parse(it) }.getOrNull()?.toString() } ?: fallback

internal fun duplicateDailyCheckin(code: Int?, message: String): Boolean =
    code == 400 && message.trim() in setOf("今日已经完成签到打卡", "今日已签到", "今天已签到")

internal enum class DailyCheckinDisplay { Signed, Checking, Reading, Retry, Available }

internal fun ProfileUiState.dailyCheckinDisplay(): DailyCheckinDisplay = when {
    isCheckedIn -> DailyCheckinDisplay.Signed
    isCheckingIn -> DailyCheckinDisplay.Checking
    checkinKnown -> DailyCheckinDisplay.Available
    checkinError -> DailyCheckinDisplay.Retry
    else -> DailyCheckinDisplay.Reading
}
