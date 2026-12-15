package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.data.model.GroupCheckinStatusDto
import top.deepcommunity.app.ui.chat.QuickGroupCheckin
import top.deepcommunity.app.ui.chat.quickGroupCheckinStatus

class QuickGroupCheckinTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val full = """{"text":" 晚安！ ", "times_per_day":3, "exp":10, "daily_exp_cap":10,
        "used":1, "remaining":2, "today_exp":10, "slots":[{"name":"早晨","start":"06:00","end":"10:30"},{"name":"晚上","start":"20:00","end":"23:00"}],
        "current_slot":"晚上", "in_slot":true, "done_slots":["早晨"]}"""
    private fun parse(source: String = full): GroupCheckinStatusDto = json.decodeFromString(source)

    @Test fun usesActualSiteWordAndPermitsASeparateOpenWindow() {
        val status = parse()
        assertEquals(10, status.todayExp)
        assertEquals(3, status.timesPerDay)
        assertEquals("20:00", status.slots?.last()?.start)
        assertEquals(QuickGroupCheckin.Ready("晚安！", "晚上", 1), quickGroupCheckinStatus(status))
    }

    @Test fun alreadyCompletedWindowWillNeverSendAgain() {
        val action = quickGroupCheckinStatus(parse().copy(doneSlots = listOf("早晨", "晚上")))
        assertTrue(action is QuickGroupCheckin.Blocked)
        assertEquals("已签到", action.label)
    }

    @Test fun serverClosedWindowAndDailyQuotaSuppressPosting() {
        assertEquals("未到签到时间", quickGroupCheckinStatus(parse().copy(inSlot = false)).label)
        assertEquals("已签到", quickGroupCheckinStatus(parse().copy(used = 3, remaining = 0)).label)
        assertTrue(quickGroupCheckinStatus(parse().copy(currentSlot = "未知时段")) is QuickGroupCheckin.Blocked)
    }

    @Test fun noConfiguredWindowsUseAtMostOneQuickActionPerDay() {
        val anytime = parse().copy(slots = emptyList(), currentSlot = "", doneSlots = emptyList())
        assertEquals("已签到", quickGroupCheckinStatus(anytime.copy(doneSlots = listOf(null))).label)
        assertTrue(quickGroupCheckinStatus(anytime.copy(used = 0, remaining = 3)) is QuickGroupCheckin.Ready)
    }

    @Test fun missingUnknownOrOldDefaultNeverGuessesAWordOrPosts() {
        for (status in listOf(null, parse("{}"), parse("""{"is_checked_in":false,"checkin_word":"打卡"}"""),
            parse().copy(text = " "), parse().copy(remaining = null), parse().copy(doneSlots = null))) {
            assertTrue(quickGroupCheckinStatus(status) is QuickGroupCheckin.Blocked)
        }
    }
}
