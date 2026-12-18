package top.deepcommunity.app.ui.chat

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.model.DrawGuessNextRoundRequest
import top.deepcommunity.app.data.model.UndercoverHistoryPageDto
import top.deepcommunity.app.data.model.UndercoverMatchDto
import top.deepcommunity.app.data.model.UndercoverMatchRequest
import retrofit2.http.GET
import retrofit2.http.POST

class GroupGameMobileTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun drawTimerUsesOnlyValidatedServerMillisecondDelta() {
        val server = 1_809_000_000_000L
        assertEquals(120_000L, validDrawGuessRemainingMillis(server + 120_000, server))
        assertEquals(3_600_000L, validDrawGuessRemainingMillis(server + 3_600_000L, server))
        assertEquals(0L, validDrawGuessRemainingMillis(server + 3_600_001L, server))
        assertEquals(0L, validDrawGuessRemainingMillis(server + 1, server / 1000))
        assertEquals(0L, validDrawGuessRemainingMillis(server, server + 1))
        assertEquals(0L, validDrawGuessRemainingMillis(server, 0))
    }

    @Test fun displayedCountdownRoundsUpAndNeverShowsNegative() {
        assertEquals(10L, matchSecondsRemaining(11_000L, 1_001L))
        assertEquals(1L, matchSecondsRemaining(11_000L, 10_999L))
        assertEquals(0L, matchSecondsRemaining(11_000L, 11_001L))
    }

    @Test fun usesServerMatchAndArchiveFields() {
        val matched = json.decodeFromString<UndercoverMatchDto>(
            """{"phase":"matched","count":5,"target":10,"min":5,"remaining_seconds":70,"joined":true,"game_id":"game","round_id":"queue","confirmed":false}"""
        )
        assertEquals("game", matched.gameId)
        assertEquals("queue", matched.roundId)
        assertEquals(70, matched.remainingSeconds)
        assertTrue(matched.joined)
        assertFalse(matched.confirmed)
        val archive = json.decodeFromString<UndercoverHistoryPageDto>(
            """{"date":"2026-12-18","page":2,"has_more":true,"items":[{"id":"game","created_at":"2026-12-18T00:00:00Z","mode":"free","round":3,"winner":"civilians","players":[{"id":"p","name":"测试","alive":true}]}]}"""
        )
        assertEquals("2026-12-18", archive.date)
        assertTrue(archive.hasMore)
        assertEquals("测试", archive.items.single().players.single().name)
        assertEquals("""{"action":"continue","round_id":"queue"}""", json.encodeToString(UndercoverMatchRequest.serializer(), UndercoverMatchRequest("continue", "queue")))
        assertEquals("""{"round_id":"round","role":"guesser"}""", json.encodeToString(DrawGuessNextRoundRequest.serializer(), DrawGuessNextRoundRequest("round", "guesser")))
    }

    @Test fun matchRejectsImpossibleOrStaleWireShapes() {
        val searching = UndercoverMatchDto("searching", 4, 10, 5, 180, false, roundId = "queue")
        assertTrue(matchSnapshotIsValid(searching))
        assertFalse(matchSnapshotIsValid(searching.copy(count = 11)))
        assertFalse(matchSnapshotIsValid(searching.copy(remainingSeconds = 181)))
        assertFalse(matchSnapshotIsValid(searching.copy(phase = "retry", remainingSeconds = 11)))
        assertFalse(matchSnapshotIsValid(searching.copy(phase = "matched")))
        assertTrue(matchSnapshotIsValid(searching.copy(phase = "matched", joined = true, gameId = "game")))
    }

    @Test fun bindingsPointToDeployedWebApiContracts() {
        val methods = ChatApi::class.java.methods.associateBy { it.name }
        assertEquals("api/chat/groups/{room_id}/undercover/match", methods.getValue("getUndercoverMatch").getAnnotation(GET::class.java)?.value)
        assertEquals("api/chat/groups/{room_id}/undercover/match", methods.getValue("changeUndercoverMatch").getAnnotation(POST::class.java)?.value)
        assertEquals("api/chat/groups/{room_id}/undercover/history", methods.getValue("getUndercoverHistory").getAnnotation(GET::class.java)?.value)
        assertEquals("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/next", methods.getValue("nextDrawGuessRound").getAnnotation(POST::class.java)?.value)
    }
}
