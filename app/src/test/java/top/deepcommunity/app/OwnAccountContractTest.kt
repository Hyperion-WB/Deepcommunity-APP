package top.deepcommunity.app

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.ChatHistoryHit
import top.deepcommunity.app.data.model.OwnReport
import top.deepcommunity.app.data.model.UserDto
import top.deepcommunity.app.data.model.UserNoticePreferences

class OwnAccountContractTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun noticesReadAndWriteWebsitePreferenceSchema() {
        val user = json.decodeFromString<UserDto>("""{"id":"u","username":"reader","notification_prefs":{"farm":false,"quiet":true,"start":"22:15","end":"07:40"}}""")
        val prefs = requireNotNull(user.notificationPrefs)
        assertTrue(prefs.canSave())
        assertFalse(prefs.farm)
        assertFalse(prefs.copy(end = prefs.start).canSave())
        assertFalse(prefs.copy(start = "24:00").canSave())
        assertTrue(json.encodeToString(UserNoticePreferences()).contains("announcements"))
    }

    @Test fun reportReasonAndResultUseUserEndpointFields() {
        val report = json.decodeFromString<OwnReport>("""{"id":2147483648,"target_type":"comment","target_id":"target","reason_label":"广告","status":"resolved","status_label":"已处理","resolve_note":"已处理违规内容","created_at":"2026-12-13T05:00:00Z"}""")
        assertEquals(2147483648L, report.id)
        assertEquals("comment", report.targetType)
        assertEquals("已处理违规内容", report.resolution)
        assertNull(report.handledAt)
    }

    @Test fun searchResultDescribesCardsWithoutRawPayload() {
        val hit = json.decodeFromString<ChatHistoryHit>("""{"id":"m1","seq_id":12,"content":"{\"title\":\"test\"}","msg_type":"poll","created_at":"2026-12-13T05:00:00Z","sender_nickname":"朋友"}""")
        assertEquals("[群投票]", hit.displayPreview())
        assertEquals(12L, hit.sequence)
        assertEquals("[图片]", hit.copy(type="text",content="![图片](/storage/abc.webp)").displayPreview())
        assertEquals("普通聊天", hit.copy(type="text",content="普通聊天").displayPreview())
    }
}
