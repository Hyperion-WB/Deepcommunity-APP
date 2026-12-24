package top.deepcommunity.app.ui.chat

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.IdiomChainStateDto
import top.deepcommunity.app.data.model.IdiomFairPlayDto
import top.deepcommunity.app.data.model.IdiomVerifyRequest
import top.deepcommunity.app.data.model.IdiomVerifyResponse
import top.deepcommunity.app.data.model.idiomAnswerFor

class IdiomFairPlayClockTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val game = "game-fixture"
    private fun fair(wait: Int, total: Int = 5, id: String? = "local-challenge-1") =
        IdiomFairPlayDto(wait, total, id, "local", if (id == null) 0 else wait)

    @Test fun contractSharesExactGameAndRoundAndLocalChallenge() {
        val state = json.decodeFromString<IdiomChainStateDto>(
            """{"active":true,"game_id":"game-fixture","state":{"current_char":"马","round":7},"fair_play":{"cooldown_seconds":5,"cooldown_total":5,"challenge_id":"local-challenge-1","challenge_kind":"local","challenge_seconds":5}}"""
        )
        val answer = requireNotNull(state.idiomAnswerFor("马到成功", game, 7))
        assertEquals(setOf("game_id","round","word"), json.parseToJsonElement(json.encodeToString(answer)).jsonObject.keys)
        val verify = IdiomVerifyRequest(game, "local-challenge-1", "AB234")
        assertEquals(setOf("game_id", "challenge_id", "token"), json.parseToJsonElement(json.encodeToString(verify)).jsonObject.keys)
        assertEquals("local-challenge-1", state.fairPlay?.challengeId)
        assertTrue(json.decodeFromString<IdiomVerifyResponse>(
            """{"verified":true,"fair_play":{"cooldown_seconds":0,"cooldown_total":5}}"""
        ).verified)
        assertNull(state.idiomAnswerFor("马到成功", game, 6))
    }

    @Test fun retryAfterIsBoundedAndUnaffectedByAnOldServerState() {
        val guard = requireNotNull(applyIdiomRetryAfter(null, game, 99, 1000L))
        assertEquals(15, guard.totalSeconds)
        assertEquals(16_000L, guard.deadlineMs)
        assertEquals(guard, applyIdiomFairPlay(guard, game, null, 2000L))
        assertEquals(guard, applyIdiomFairPlay(guard, game, fair(0, id = null), 2000L))
        assertNull(applyIdiomFairPlay(guard, game, null, 16_000L))
    }

    @Test fun pollDoesNotRestartSameTimerAndDoesNotForceImage() {
        val first = requireNotNull(applyIdiomRetryAfter(null, game, 5, 1000L))
        val guard = requireNotNull(applyIdiomFairPlay(first, game, fair(5), 1200L))
        assertEquals(6000L, guard.deadlineMs)
        val polled = requireNotNull(applyIdiomFairPlay(guard, game, fair(4), 2300L))
        assertEquals(guard.deadlineMs, polled.deadlineMs)
        assertEquals("local-challenge-1", polled.validChallenge(3000L))
        val attemptsUsed = requireNotNull(applyIdiomFairPlay(polled, game, fair(3, id = null), 3300L))
        assertNull(attemptsUsed.validChallenge(3500L))
        assertEquals(guard.deadlineMs, attemptsUsed.deadlineMs)
        assertFalse(attemptsUsed.active(6000L))
    }

    @Test fun successfulVerificationRestoresImmediatelyButFailureDoesNot() {
        val guard = requireNotNull(applyIdiomFairPlay(null, game, fair(10, 10), 1000L))
        assertNotNull(applyIdiomVerified(guard, game, false, fair(8, 10), 3200L))
        assertNull(applyIdiomVerified(guard, game, true, fair(0, 10, null), 3200L))
        assertNull(applyIdiomFairPlay(guard, "different-game", null, 4000L))
        assertNull(applyIdiomFairPlay(guard, null, fair(4), 4000L))
    }

    @Test fun onlyLocalWellFormedChallengeIsOfferedAndAnswerIsNormalized() {
        val nonLocal = fair(5).copy(challengeKind = "legacy")
        assertNull(applyIdiomFairPlay(null, game, nonLocal, 1000L)?.validChallenge(1001L))
        val invalidId = fair(5).copy(challengeId = "https://something")
        assertNull(applyIdiomFairPlay(null, game, invalidId, 1000L)?.validChallenge(1001L))
        assertEquals("AB234", normalizeIdiomChallengeAnswer("a b中234-5"))
    }
}
