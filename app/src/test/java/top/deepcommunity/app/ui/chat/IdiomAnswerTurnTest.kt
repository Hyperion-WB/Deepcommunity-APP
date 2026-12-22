package top.deepcommunity.app.ui.chat

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.IdiomAnswerRequest
import top.deepcommunity.app.data.model.IdiomChainDetailDto
import top.deepcommunity.app.data.model.IdiomChainStateDto
import top.deepcommunity.app.data.model.idiomAnswerFor

class IdiomAnswerTurnTest {
    private val json = Json { encodeDefaults = true }
    private val state = IdiomChainStateDto(active = true, gameId = "id-1", state = IdiomChainDetailDto(round = 3))

    @Test fun carriesExactDisplayedServerGameAndRound() {
        val request = state.idiomAnswerFor(" 画龙点睛 ", "id-1", 3)!!
        assertEquals("""{"word":"画龙点睛","game_id":"id-1","round":3}""",
            json.encodeToString(IdiomAnswerRequest.serializer(), request))
    }

    @Test fun staleRoundGameAndInactiveCannotBeSubmitted() {
        assertNull(state.idiomAnswerFor("画龙点睛", "id-1", 2))
        assertNull(state.idiomAnswerFor("画龙点睛", "id-2", 3))
        assertNull(state.copy(active = false).idiomAnswerFor("画龙点睛", "id-1", 3))
    }

    @Test fun oldGameShapeStaysWordOnly() {
        val request = state.copy(gameId = null).idiomAnswerFor("画龙点睛", null, 3)!!
        assertEquals("""{"word":"画龙点睛"}""", json.encodeToString(IdiomAnswerRequest.serializer(), request))
    }
}
