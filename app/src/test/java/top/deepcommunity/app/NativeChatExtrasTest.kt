package top.deepcommunity.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.ChatMutationReceipt
import top.deepcommunity.app.data.model.GroupAnnouncement
import top.deepcommunity.app.data.model.PublishAnnouncementRequest
import top.deepcommunity.app.data.model.RecalledOriginal
import top.deepcommunity.app.ui.chat.GroupAnnouncementsController
import top.deepcommunity.app.ui.chat.GroupAnnouncementsGateway
import top.deepcommunity.app.ui.chat.HistoryQuery
import top.deepcommunity.app.ui.chat.announcementRoomFromFrame
import top.deepcommunity.app.ui.chat.canManageGroupAnnouncements
import top.deepcommunity.app.ui.chat.historyPickerMillis
import top.deepcommunity.app.ui.chat.normalizeAnnouncementDraft
import top.deepcommunity.app.ui.chat.pickedHistoryDay
import top.deepcommunity.app.ui.chat.pinnedGroupAnnouncement

class NativeChatExtrasTest {
    private fun announcement(id: String, read: Boolean = false, room: String = "local") =
        GroupAnnouncement(id, "正文 $id", createdAt = "2026-12-14T00:00:00Z", isRead = read, roomId = room)

    @Test fun groupDateFiltersAreCalendarDaysAndDoNotLeakIntoPrivateSearch() {
        val dates = HistoryQuery(dayFrom = "2024-02-29", dayUntil = "2024-02-29")
        assertEquals(dates, dates.normalized(group = true))
        assertEquals("2024-02-29", pickedHistoryDay(historyPickerMillis("2024-02-29")))
        assertNull(HistoryQuery(dayFrom = "2026-02-29").normalized(group = true))
        assertNull(HistoryQuery(dayFrom = "2026-12-30", dayUntil = "2026-11-01").normalized(group = true))
        assertNull(dates.normalized(group = false))
        assertEquals(HistoryQuery(text = "茶"), dates.copy(text = " 茶 ").normalized(group = false))
        assertEquals(HistoryQuery("菜", "@sam", "image", "2024-02-29", "2024-02-29"),
            dates.copy(text = " 菜 ", sender = " @sam ", kind = "image").normalized(group = true))
    }

    @Test fun announcementWireRolesAndUnreadSelectionMatchTheServer() {
        assertTrue(canManageGroupAnnouncements("owner", "user"))
        assertTrue(canManageGroupAnnouncements("admin", "moderator"))
        assertTrue(canManageGroupAnnouncements("member", "super_admin"))
        assertFalse(canManageGroupAnnouncements("member", "moderator"))
        assertEquals("## 标题", normalizeAnnouncementDraft("  ## 标题 "))
        assertNull(normalizeAnnouncementDraft(" "))
        assertNull(normalizeAnnouncementDraft("x".repeat(2001)))
        val json = Json { ignoreUnknownKeys = true }
        val created = json.decodeFromString<GroupAnnouncement>(
            """{"id":"a","room_id":"local","created_by":"me","content":"## 标题","is_read":true,"created_at":"2026-12-13"}"""
        )
        assertTrue(created.isRead)
        assertNull(pinnedGroupAnnouncement(listOf(created)))
        assertEquals("next", pinnedGroupAnnouncement(listOf(created, announcement("next"), announcement("later")))?.id)
        assertEquals("""{"content":"## 标题"}""", json.encodeToString(PublishAnnouncementRequest.serializer(), PublishAnnouncementRequest("## 标题")))
        assertTrue(json.decodeFromString<ChatMutationReceipt>("""{"ok":true}""").ok)
        assertEquals("撤回原文", json.decodeFromString<RecalledOriginal>("""{"content":"撤回原文"}""").content)
    }

    @Test fun socketFramesAreRecognizedOnlyForRealAnnouncementEventsWithRoom() {
        assertEquals("local", announcementRoomFromFrame("""{"type":"group_announcement","room_id":"local"}"""))
        assertEquals("group-2", announcementRoomFromFrame("""{"type":"group_announcement_deleted","room_id":"group-2"}"""))
        assertNull(announcementRoomFromFrame("""{"type":"chat","room_id":"local","text":"group_announcement"}"""))
        assertNull(announcementRoomFromFrame("""{"type":"group_announcement_deleted","room_id":42}"""))
        assertNull(announcementRoomFromFrame("group_announcement{"))
    }

    @Test fun slowRefreshCannotRepinAcknowledgedAnnouncement() = runBlocking {
        val events = MutableSharedFlow<String>()
        val requests = Channel<CompletableDeferred<List<GroupAnnouncement>>>(Channel.UNLIMITED)
        val remote = object : GroupAnnouncementsGateway {
            override val events = events
            override fun list(roomId: String) = flow {
                assertEquals("local", roomId)
                val response = CompletableDeferred<List<GroupAnnouncement>>()
                requests.send(response)
                emit(Resource.Success(response.await()))
            }
            override suspend fun markRead(roomId: String, id: String): Boolean {
                assertEquals("local", roomId)
                assertEquals("a", id)
                return true
            }
            override fun publish(roomId: String, text: String) = flowOf(Resource.Success(announcement("new", read = true)))
            override fun delete(roomId: String, id: String) = flowOf(Resource.Success(ChatMutationReceipt(ok = true)))
        }
        val controller = GroupAnnouncementsController("local", remote, this)
        val watcher = launch { controller.watch() }
        withTimeout(2000) {
            requests.receive().complete(listOf(announcement("a"), announcement("b")))
            controller.state.first { it.loaded && !it.loading }
            assertEquals("a", controller.state.value.pinned?.id)
            events.emit("""{"type":"group_announcement","room_id":"other"}""")
            assertTrue(requests.tryReceive().isFailure)
            events.emit("""{"type":"group_announcement","room_id":"local"}""")
            val inFlight = requests.receive()
            controller.markRead("a")
            controller.state.first { it.pending == null && it.pinned?.id == "b" }
            inFlight.complete(listOf(announcement("a"), announcement("b")))
            val reconciled = requests.receive()
            assertEquals("b", controller.state.value.pinned?.id)
            reconciled.complete(listOf(announcement("a", read = true), announcement("b")))
            controller.state.first { !it.loading }
            controller.editDraft("新公告")
            controller.publish(allowed = false) { error("unauthorized") }
            assertEquals("新公告", controller.state.value.publishDraft)
            controller.publish(allowed = true) {}
            controller.state.first { it.pending == null && it.items.firstOrNull()?.id == "new" }
            assertTrue(controller.state.value.items.first().isRead)
            assertEquals("b", controller.state.value.pinned?.id)
            controller.delete("b", allowed = true)
            controller.state.first { it.pending == null && it.pinned == null }
        }
        watcher.cancelAndJoin()
    }
}
