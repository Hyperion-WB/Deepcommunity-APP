package top.deepcommunity.app

import java.time.Instant
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.notification.*
import top.deepcommunity.app.data.model.UserNoticePreferences

class GroupAlertPolicyTest {
    private val time = Instant.parse("2026-12-14T08:01:12.123456Z")
    private fun message(room: String = "a", id: String = "m1", sender: String = "peer",
        kind: String = "text", all: Boolean = false, at: Instant = time) =
        GroupSignal.Arrived(GroupArrival(room, id, sender, at, kind, all))

    private fun reconcile(signals: GroupAlertSignals, batch: List<GroupArrival> = signals.begin(),
        groups: Map<String, Int> = mapOf("a" to 1), muted: Set<String> = emptySet(),
        quiet: Boolean = false, prefs: UserNoticePreferences? = null, focus: String? = null) =
        signals.reconcile(batch, groups, muted, "me", quiet, prefs, focus)

    @Test fun actualRoomEnvelopeUsesUtcAndDropsItsBody() {
        val signal = groupSignal("""{"type":"group_msg","room_id":"a","msg_id":"m1","sender_id":"peer",
            "msg_type":"text","content":"private text","created_at":"2026-12-14T08:01:12.123456+00:00"}""")
        assertEquals(message(), signal)
        assertFalse(signal.toString().contains("private text"))
        assertEquals(time, groupInstant("2026-12-14 08:01:12.123456"))
        for (kind in listOf("chain", "poll", "fortune", "feihua", "group_announcement")) {
            assertNull(groupSignal("""{"type":"group_msg","room_id":"a","msg_id":"m1","sender_id":"peer",
                "msg_type":"$kind","created_at":"2026-12-14T08:01:12Z"}"""))
        }
        assertNull(groupSignal("""{"type":"typing","room_id":"a"}"""))
        assertNull(groupSignal("""{"type":"group_msg","room_id":"a","msg_id":[],"created_at":"bad"}"""))
    }

    @Test fun newUnreadInAnotherRoomSharesOneSummaryAndNeverDuplicates() {
        val s = GroupAlertSignals()
        assertTrue(s.queue(message()))
        s.queue(message("b", "m2"))
        assertEquals(GroupUnreadAlert(4, InboxAction.ANNOUNCE),
            reconcile(s, groups = mapOf("a" to 2, "b" to 4, "c" to 19), focus = "a"))
        assertFalse(s.queue(message("b", "m2")))
        assertEquals(GroupUnreadAlert(3, InboxAction.SYNC_ACTIVE),
            reconcile(s, groups = mapOf("a" to 2, "b" to 3)))
    }

    @Test fun rejectsSelfMutedQuietNonMemberAndAlreadyRead() {
        for ((event, allow) in listOf(
            message(sender = "me") to { s: GroupAlertSignals -> reconcile(s) },
            message() to { s: GroupAlertSignals -> reconcile(s, muted = setOf("a")) },
            message() to { s: GroupAlertSignals -> reconcile(s, quiet = true) },
            message() to { s: GroupAlertSignals -> reconcile(s, groups = emptyMap()) },
            message() to { s: GroupAlertSignals -> reconcile(s, groups = mapOf("a" to 0)) }
        )) {
            val s = GroupAlertSignals()
            s.queue(event)
            assertEquals(GroupUnreadAlert(0, InboxAction.CANCEL), allow(s))
        }
    }

    @Test fun mentionFramesOnlyFilterThePairedEventAndDoNotCreateAnotherAlert() {
        val s = GroupAlertSignals()
        val prefs = UserNoticePreferences(mentions = false, farm = false)
        assertFalse(s.queue(GroupSignal.Mention("m1")))
        s.queue(message())
        s.queue(message("b", "m2", kind = "farm_fireworks"))
        s.queue(message("c", "m3", all = true))
        s.queue(message("d", "m4"))
        assertEquals(GroupUnreadAlert(2, InboxAction.ANNOUNCE),
            reconcile(s, groups = mapOf("a" to 3, "b" to 5, "c" to 1, "d" to 2), prefs = prefs))
    }

    @Test fun readWatermarkAndRecallWinOverAnInFlightCheck() {
        val s = GroupAlertSignals()
        s.queue(message())
        val older = s.begin()
        assertFalse(s.confirmed(ConfirmedRead("a", true, "2026-12-14T08:01:12.123456")))
        assertEquals(InboxAction.CANCEL, reconcile(s, batch = older).action)
        s.queue(message(id = "m2", at = time.plusSeconds(1)))
        val recent = s.begin()
        s.queue(GroupSignal.Recalled("a", "m2"))
        assertEquals(InboxAction.CANCEL, reconcile(s, recent).action)
        s.queue(message(id = "m3", at = time.plusSeconds(2)))
        assertEquals(InboxAction.ANNOUNCE, reconcile(s).action)
        assertFalse(s.confirmed(ConfirmedRead("a", true, time.plusSeconds(1).toString())))
        assertFalse(s.confirmed(ConfirmedRead("a", false, time.plusSeconds(3).toString())))
        assertTrue(s.confirmed(ConfirmedRead("a", true, time.plusSeconds(2).toString())))
        assertEquals(0, s.count)
    }

    @Test fun quietHoursUseBeijingClockWithCorrectHalfOpenBoundaries() {
        val nightly = UserNoticePreferences(quiet = true, start = "22:00", end = "08:00")
        assertTrue(nightly.quietAt(LocalTime.of(22, 0)))
        assertTrue(nightly.quietAt(LocalTime.of(7, 59)))
        assertFalse(nightly.quietAt(LocalTime.of(8, 0)))
        assertFalse(nightly.quietAt(LocalTime.NOON))
        assertTrue(nightly.copy(start = "06:00", end = "07:30").quietAt(LocalTime.of(6, 59)))
        assertFalse(nightly.copy(quiet = false).quietAt(LocalTime.MIDNIGHT))
    }
}
