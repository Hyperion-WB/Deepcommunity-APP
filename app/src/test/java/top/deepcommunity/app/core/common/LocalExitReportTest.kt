package top.deepcommunity.app.core.common

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class LocalExitReportTest {
    @Test fun distinguishesCrashAnrAndSystemExit() {
        assertEquals("应用异常退出", exitReasonLabel(ApplicationExitInfo.REASON_CRASH))
        assertEquals("原生组件异常退出", exitReasonLabel(ApplicationExitInfo.REASON_CRASH_NATIVE))
        assertEquals("应用无响应（ANR）", exitReasonLabel(ApplicationExitInfo.REASON_ANR))
        assertEquals("系统内存不足终止", exitReasonLabel(ApplicationExitInfo.REASON_LOW_MEMORY))
        assertTrue(exitReasonLabel(ApplicationExitInfo.REASON_USER_REQUESTED).contains("终止"))
        assertFalse(exitReasonLabel(ApplicationExitInfo.REASON_USER_REQUESTED).contains("异常退出"))
    }
    @Test fun onlySixNewestPositiveRecordsAreIncluded() {
        val records = (1..9).map { LocalExitRecord(it * 1000L, ApplicationExitInfo.REASON_CRASH) } +
            LocalExitRecord(0, ApplicationExitInfo.REASON_ANR)
        val text = formatLocalExitReport("2.3.25", 35, records, ZoneOffset.UTC)
        assertTrue(text.indexOf("00:00:09") < text.indexOf("00:00:08"))
        assertTrue(text.contains("00:00:04"))
        assertFalse(text.contains("00:00:03"))
        assertEquals(6, text.split("应用异常退出").size - 1)
    }
    @Test fun emptyHistoryNeverClaimsCrashFree() {
        val text = formatLocalExitReport("2.3.25", 35, emptyList(), ZoneOffset.UTC)
        assertTrue(text.contains("不代表没有发生过问题"))
        assertTrue(text.contains("可能来自旧版本"))
    }
}
