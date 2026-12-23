package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import top.deepcommunity.app.data.model.DrawGuessBoardSummaryDto
import top.deepcommunity.app.data.model.UndercoverMatchDto
import top.deepcommunity.app.data.model.UndercoverStateDto

class GroupGameHintTest {
    @Test fun retiredLunchWheelDoesNotAppearInGroupActions() {
        assertEquals(listOf("Fortune", "Idioms", "Feihua", "DrawGuess", "Undercover", "Poll"),
            GroupActivity.entries.map { it.name })
    }

    @Test fun framesNeverReactToAnotherRoomOrCanvasStrokes() {
        assertNull(groupGameFrameLane("""{"type":"undercover_match_notice","room_id":"other"}""", "room", false))
        assertNull(groupGameFrameLane("""{"type":"draw_update","room_id":"room","update_kind":"canvas","status":"drawing"}""", "room", false))
        assertNull(groupGameFrameLane("""{"type":"draw_update","room_id":"room","update_kind":"state","status":"drawing"}""", "room", true))
        assertEquals(GameHintLane.Draw, groupGameFrameLane(
            """{"type":"draw_update","room_id":"room","update_kind":"state","status":"finished"}""", "room", true))
        assertEquals(GameHintLane.Match, groupGameFrameLane(
            """{"type":"undercover_match_updated","room_id":"room"}""", "room", false))
    }

    @Test fun onlyJoinedPlayersSeeTheRetryAndExpiredQueuesDisappear() {
        val waiting = UndercoverMatchDto("searching", 4, 10, 5, 10, joined = false, roundId = "round")
        assertEquals("可加入", queueGameHint(waiting)?.label)
        assertEquals("匹配中", queueGameHint(waiting.copy(joined = true))?.label)
        assertNull(queueGameHint(waiting.copy(remainingSeconds = 0)))
        assertNull(queueGameHint(waiting.copy(phase = "retry")))
        assertEquals("待确认", queueGameHint(waiting.copy(phase = "retry", joined = true))?.label)
    }

    @Test fun onlyTheLiveCurrentSpeakerGetsTheirTurnPrompt() {
        val state = UndercoverStateDto(phase = "speaking", canSpeak = true, currentSpeaker = "u",
            viewerId = "u", joined = true, alive = true, serverTime = 20, deadline = 50)
        assertEquals("轮到你", undercoverGameHint(state)?.label)
        assertEquals("进行中", undercoverGameHint(state.copy(currentSpeaker = "other"))?.label)
        assertEquals("进行中", undercoverGameHint(state.copy(deadline = 19))?.label)
    }

    @Test fun neverSurfaceFinishedOrExpiredDrawingBoards() {
        assertNull(drawGameHint(listOf(
            DrawGuessBoardSummaryDto("x", status = "finished", endsAt = 140_000),
            DrawGuessBoardSummaryDto("y", status = "drawing", endsAt = 90_000)
        ), 100_000))
        assertEquals(12_000L, drawGameHint(listOf(
            DrawGuessBoardSummaryDto("x", status = "drawing", endsAt = 112_000)
        ), 100_000)?.expiresInMs)
    }
}
