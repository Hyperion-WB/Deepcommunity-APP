package top.deepcommunity.app.core.notification

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class ArtistLivePolicyTest {
    private val room = "2b42015a-791c-4bf9-bb70-ab7961027d46"
    private val source = "1a80e49f-89bc-4ba7-a860-15cd137d8b57"
    private val card = "a5ad5d16-1810-4d71-8f90-7f59a462217a"
    private val me = "e7353d55-890a-4f6a-8f8c-4f7ec9b129ac"
    private val peer = "bed1e6eb-4770-4323-a745-1c79e72a61d1"
    private val otherRoom = "0d90529c-6a54-4e78-af7c-0d953b31dffc"
    private val now = 100L
    private val wall = Instant.parse("2026-12-25T03:00:00Z").toEpochMilli()
    private fun stamp(stage: ArtistLiveStage, revision: Int) =
        ArtistLiveStamp(stage, revision, wall + LIVE_TASK_MAX_MS)
    private fun sourceEvent(sender: String = me, roomId: String = room, epoch: Long = wall) =
        ArtistLiveSignal.Source(roomId, source, sender, epoch)
    private fun cardEvent(roomId: String = room) = ArtistLiveSignal.Card(roomId, card, source, stamp(ArtistLiveStage.QUEUED, 1))
    private fun start(): ArtistLiveTracker = ArtistLiveTracker().also { tracker ->
        tracker.apply(sourceEvent(), me, now, wall)
        assertTrue(tracker.apply(cardEvent(), me, now + 1, wall + 1) is ArtistLiveChange.Show)
    }

    @Test fun onlyRealSocketSourceAndFixedBotCardAreParsed() {
        val own = """{"type":"group_msg","room_id":"$room","msg_id":"$source","sender_id":"$me",
           "msg_type":"text","artist_prompt":true,"content":"秘​​密提示词","created_at":"2026-12-25T03:00:00Z"}"""
        val signal = artistLiveSignal(own)
        assertEquals(sourceEvent(), signal)
        assertFalse(signal.toString().contains("提示词"))
        assertNull(artistLiveSignal(own.replace("true", "false")))
        val content = """{"status":"queued","revision":1,"expires_at":"2026-12-25T03:15:00Z"}""".replace("\"", "\\\"")
        val accepted = """{"type":"group_msg","room_id":"$room","msg_id":"$card",
          "sender_id":"$LIVE_ARTIST_BOT","msg_type":"bot_artist","reply_to_id":"$source","content":"$content"}"""
        assertEquals(cardEvent(), artistLiveSignal(accepted))
        assertNull(artistLiveSignal(accepted.replace(LIVE_ARTIST_BOT, peer)))
        assertNull(artistLiveSignal(accepted.replace("reply_to_id", "other_id")))
    }

    @Test fun noAmbientOrCrossRoomActivityStartsLiveCard() {
        val tracker = ArtistLiveTracker()
        assertEquals(ArtistLiveChange.None, tracker.apply(cardEvent(), me, now, wall))
        tracker.apply(sourceEvent(peer), me, now, wall)
        assertEquals(ArtistLiveChange.None, tracker.apply(cardEvent(), me, now, wall))
        tracker.apply(sourceEvent(), me, now, wall)
        assertEquals(ArtistLiveChange.None, tracker.apply(cardEvent(otherRoom), me, now, wall))
        assertTrue(tracker.apply(cardEvent(), me, now + 1, wall + 1) is ArtistLiveChange.Show)
        assertNull(ArtistLiveTracker().active)
    }

    @Test fun authoritativeRevisionAndTerminalCancelNeverRestartAfterDismiss() {
        val tracker = start()
        val update = ArtistLiveSignal.Update(room, card, stamp(ArtistLiveStage.RUNNING, 2))
        val shown = tracker.apply(update, me, now + 2, wall + 2) as ArtistLiveChange.Show
        assertEquals(ArtistLiveStage.RUNNING, shown.task.stage)
        assertEquals(ArtistLiveChange.None, tracker.apply(update, me, now + 3, wall + 3))
        assertEquals(ArtistLiveChange.Remove, tracker.apply(ArtistLiveSignal.Update(room, card,
            stamp(ArtistLiveStage.DONE, 3)), me, now + 4, wall + 4))
        assertNull(tracker.active)
        assertEquals(ArtistLiveChange.None, tracker.apply(update, me, now + 5, wall + 5))
        val dismissed = start()
        dismissed.dismiss()
        dismissed.apply(sourceEvent(), me, now + 6, wall + 6)
        assertEquals(ArtistLiveChange.None, dismissed.apply(cardEvent(), me, now + 7, wall + 7))
    }

    @Test fun earlyWorkerUpdateAndResultUseLatestAuthoritativeState() {
        val tracker = ArtistLiveTracker()
        tracker.apply(sourceEvent(), me, now, wall)
        tracker.apply(ArtistLiveSignal.Update(room, card, stamp(ArtistLiveStage.RUNNING, 2)), me, now + 1, wall + 1)
        val result = tracker.apply(cardEvent(), me, now + 2, wall + 2) as ArtistLiveChange.Show
        assertEquals(ArtistLiveStage.RUNNING, result.task.stage)
        val completed = ArtistLiveTracker()
        completed.apply(sourceEvent(), me, now, wall)
        completed.apply(ArtistLiveSignal.Result(room, card, me), me, now + 1, wall + 1)
        assertEquals(ArtistLiveChange.None, completed.apply(cardEvent(), me, now + 2, wall + 2))
        val failed = ArtistLiveTracker()
        failed.apply(sourceEvent(), me, now, wall)
        failed.apply(ArtistLiveSignal.Update(room, card, stamp(ArtistLiveStage.FAILED, 2)), me, now + 1, wall + 1)
        assertEquals(ArtistLiveChange.None, failed.apply(cardEvent(), me, now + 2, wall + 2))
    }

    @Test fun finiteInactivityRecallAndMembershipLossStopTracking() {
        val tracker = start()
        val deadline = tracker.active!!.deadline
        assertTrue(deadline <= now + 1 + LIVE_IDLE_MS)
        assertFalse(tracker.expire(deadline - 1))
        assertTrue(tracker.expire(deadline))
        assertNull(tracker.active)
        assertEquals(ArtistLiveChange.None, tracker.apply(ArtistLiveSignal.Update(room, card,
            stamp(ArtistLiveStage.RUNNING, 2)), me, deadline + 1, wall + LIVE_IDLE_MS))
        assertEquals(ArtistLiveChange.Remove, start().apply(ArtistLiveSignal.Recall(room, source), me, now + 2, wall + 2))
        assertEquals(ArtistLiveChange.Remove, start().apply(ArtistLiveSignal.Removed(room), me, now + 2, wall + 2))
        val expiredSource = ArtistLiveTracker()
        expiredSource.apply(sourceEvent(epoch = wall - LIVE_SOURCE_TTL_MS - 1), me, now, wall)
        assertEquals(ArtistLiveChange.None, expiredSource.apply(cardEvent(), me, now, wall))
    }
}
