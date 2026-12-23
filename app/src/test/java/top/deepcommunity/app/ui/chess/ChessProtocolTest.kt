package top.deepcommunity.app.ui.chess

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class ChessProtocolTest {
    private val me = "d6ef65be-7b41-44ca-a415-33dea430e632"
    private val peer = "c3c3888e-aa5b-4600-a1ec-a52ca6bc51df"
    private val id = "426abeba-63bb-496e-afe0-c2333840f00c"
    private fun match(kind: String, cells: String, turn: String = me): NativeChessMatch {
        val json = """{"id":"$id","game_code":"$kind","inviter_id":"$me","invitee_id":"$peer",
          "status":"playing","move_seq":8,"turn_user_id":"$turn","first_player_id":"$peer",
          "red_id":"$peer","black_id":"$me","board_state":{"cells":$cells}}"""
        return checkNotNull((Json.parseToJsonElement(json) as JsonObject).nativeMatch())
    }

    @Test fun blackViewRotatesButWireCoordinatesStayAbsolute() {
        val game = match("xiangqi", """{"1,0":"bH","8,9":"rR","3,3":"rP","90,1":"bE"}""")
        assertTrue(game.rotated(me))
        assertEquals(peer, game.first)
        val display = ChessPoint(7,9)
        assertEquals(ChessPoint(1,0), game.kind.orient(display, true))
        assertEquals(display, game.kind.orient(game.kind.orient(display, true), true))
        val move = game.moveBody(me, ChessPoint(2,2), ChessPoint(1,0))
        assertEquals(8, move?.integer("expected_seq"))
        assertEquals(1, move?.integer("from_x"))
        assertEquals(0, move?.integer("from_y"))
        assertFalse(ChessPoint(90,1) in game.cells)
    }

    @Test fun gomokuPreservesNumericPiecesAndBlocksOccupiedOrOutOfTurn() {
        val g = match("gomoku", """{"4,5":1,"6,7":2,"6,8":"2"}""")
        assertEquals(mapOf(ChessPoint(4,5) to "1", ChessPoint(6,7) to "2"), g.cells)
        assertNull(g.moveBody(me, ChessPoint(4,5), null))
        assertNull(g.moveBody(peer, ChessPoint(12,2), null))
        assertNull(g.moveBody(me, ChessPoint(15,0), null))
        assertNotNull(g.moveBody(me, ChessPoint(14,0), null))
    }

    @Test fun xiangqiRejectsWrongOwnerAndSameSquareBeforeRequest() {
        val g = match("xiangqi", """{"1,0":"bH","1,9":"rH","2,0":"bE"}""")
        assertNull(g.moveBody(me, ChessPoint(2,7), ChessPoint(1,9)))
        assertNull(g.moveBody(me, ChessPoint(2,0), ChessPoint(1,0)))
        assertNull(g.moveBody(me, ChessPoint(1,0), ChessPoint(1,0)))
        assertNull(g.copy(status = "finished").moveBody(me, ChessPoint(2,2), ChessPoint(1,0)))
    }
}
