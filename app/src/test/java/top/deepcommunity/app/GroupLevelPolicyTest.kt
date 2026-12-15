package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.chat.*

class GroupLevelPolicyTest {
    @Test fun leaderboardUsesServerProgressAndHandlesMaximum() {
        val board = Json { ignoreUnknownKeys = true }.decodeFromString<GroupLevels>(
            """{"items":[{"rank":1,"user_id":"bot","username":"bot","badge_name":"铭牌","progress":{"level":99,"in_level":0,"need":0,"total":12}}],"my_progress":{"level":2,"in_level":20,"need":100,"total":80}}"""
        )
        assertEquals("铭牌", board.items.single().badge)
        assertNull(board.items.single().progress.fraction)
        assertEquals(0.2f, board.own?.fraction ?: -1f, 0.001f)
        assertEquals(80, board.own?.remaining)
        assertEquals(1f, GroupLevelProgress(1, 100, 20, 100).fraction ?: -1f, 0.001f)
    }

    @Test fun checkinUsesServerFieldsAndSendsOnlyEditableRules() {
        val json = Json { ignoreUnknownKeys = true }
        val settings = json.decodeFromString<GroupCheckinSettings>(
            """{"used":1,"text":"签到","slots":[],"times_per_day":3,"exp":10,"daily_exp_cap":10}"""
        )
        assertEquals(3, settings.times)
        assertEquals(10, settings.expCap)
        val payload = GroupCheckinRules.payload(" 签到 ", listOf(GroupCheckinSlot("夜间", "9:02", "02:00")))
        val encoded = json.encodeToString(SaveGroupCheckin.serializer(), payload)
        assertEquals("""{"text":"签到","slots":[{"name":"夜间","start":"09:02","end":"02:00"}]}""", encoded)
        assertTrue(GroupCheckinRules.payload("签到", emptyList()).slots.isEmpty())
    }

    @Test fun validationRejectsIncompleteRulesBeforeAnyCall() {
        assertThrows(IllegalArgumentException::class.java) { GroupCheckinRules.payload("", emptyList()) }
        assertThrows(IllegalArgumentException::class.java) {
            GroupCheckinRules.payload("签到", listOf(GroupCheckinSlot("早上", "24:00", "08:00")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            GroupCheckinRules.payload("签到", listOf(GroupCheckinSlot("早上", "08:00", "09:00"), GroupCheckinSlot(" 早上 ", "10:00", "11:00")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            GroupCheckinRules.payload("签到", (1..6).map { GroupCheckinSlot("时段" + it, "08:00", "09:00") })
        }
    }
}
