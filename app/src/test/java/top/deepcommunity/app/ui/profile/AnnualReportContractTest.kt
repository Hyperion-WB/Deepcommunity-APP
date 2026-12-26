package top.deepcommunity.app.ui.profile
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.AnnualReportWindow
import top.deepcommunity.app.data.model.AnnualScenes

class AnnualReportContractTest {
    @Test fun serverWindowNeverInventsSeason() {
        assertNull(AnnualReportWindow(null,1000,2000).availableYear())
        assertNull(AnnualReportWindow(2027,2000,2000).availableYear())
        assertNull(AnnualReportWindow(2027,0,2000).availableYear())
        assertEquals(2026,AnnualReportWindow(2026,1000,2000).availableYear())
        assertEquals(1000L,AnnualReportWindow(2026,1000,2000).remainingMillis())
    }
    @Test fun privateArchiveAndNullHobbiesDecodeWithoutCrash() {
        val json=Json { ignoreUnknownKeys=true }
        val report=json.decodeFromString<AnnualScenes>("""{"year":2026,"display_name":"用户","months":[1,2],"likes":0,"comments":0,"calendar":[],"hobbies":{"reading_seconds":null,"chess_games":0,"farm_units":null},"top":null,"friend":null,"unexpected":1}""")
        assertEquals(3L,report.totalPosts())
        assertEquals(12,report.safeMonths().size)
        assertNull(report.friend)
        assertNull(report.top)
        assertNull(report.hobbies.readingSeconds)
        assertEquals(0L,report.hobbies.chessGames)
    }
}