package top.deepcommunity.app.core.common

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class LocalExitRecord(val timeMillis: Long, val reason: Int)

/** Deliberately excludes descriptions, arbitrary trace text, process names,
 * user identifiers, chat contents, paths, and network details. Android's own
 * ring buffer is queried only after the user taps the diagnostics entry. */
internal fun exitReasonLabel(reason: Int): String = when (reason) {
    ApplicationExitInfo.REASON_CRASH -> "应用异常退出"
    ApplicationExitInfo.REASON_CRASH_NATIVE -> "原生组件异常退出"
    ApplicationExitInfo.REASON_ANR -> "应用无响应（ANR）"
    ApplicationExitInfo.REASON_LOW_MEMORY -> "系统内存不足终止"
    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "应用启动失败"
    ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED -> "用户或系统设置终止"
    ApplicationExitInfo.REASON_EXIT_SELF -> "进程主动退出"
    ApplicationExitInfo.REASON_SIGNALED -> "进程收到终止信号（具体原因未知）"
    else -> "其他系统记录（不等于闪退）"
}

internal fun formatLocalExitReport(
    version: String,
    sdk: Int,
    records: List<LocalExitRecord>,
    zone: ZoneId = ZoneId.systemDefault(),
): String = buildString {
    append("深度社区当前版本：").append(version.take(48)).append(" · Android API ").append(sdk)
    append("\n近期系统退出记录（仅分类，可能来自旧版本）：")
    val sorted = records.filter { it.timeMillis > 0 }.sortedByDescending { it.timeMillis }.take(6)
    if (sorted.isEmpty()) append("\n暂无系统记录（不代表没有发生过问题）。")
    else {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(zone)
        sorted.forEach { item ->
            append("\n").append(formatter.format(Instant.ofEpochMilli(item.timeMillis)))
                .append("  ").append(exitReasonLabel(item.reason))
        }
    }
    append("\n仅在本机读取，由用户自行分享。未包含异常堆栈、账号、消息或令牌。")
}

internal suspend fun readLocalExitReport(context: Context): String = withContext(Dispatchers.IO) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@withContext "需要 Android 11 或更新版本才能读取系统退出原因。"
    // API 30+ only. Query our own UID/package, never other apps or traces.
    try {
        val manager = context.getSystemService(ActivityManager::class.java)
            ?: return@withContext "系统暂未提供退出记录。"
        @Suppress("DEPRECATION")
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "未知"
        val records = manager.getHistoricalProcessExitReasons(context.packageName, 0, 12)
            .map { LocalExitRecord(it.timestamp, it.reason) }
        formatLocalExitReport(version, Build.VERSION.SDK_INT, records)
    } catch (_: Exception) {
        "暂时无法读取系统退出记录，请稍后重试。"
    }
}
