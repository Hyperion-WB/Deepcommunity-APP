package top.deepcommunity.app.ui.chess

import org.junit.Assert.*
import org.junit.Test

class ChessPresentationPolicyTest {
    @Test fun everyIntersectionMapsToAbsoluteWireCoordinateOnNarrowAndWideBoards() {
        for (kind in ChessKind.entries) for (width in listOf(288f, 320f, 393f, 520f, 1440f)) {
            val height = width * kind.rows / kind.columns
            val geometry = ChessBoardGeometry(kind, width, height)
            for (rotated in listOf(false, true)) for (y in 0 until kind.rows) for (x in 0 until kind.columns) {
                val display = ChessPoint(x,y)
                val expected = kind.orient(display, rotated)
                assertEquals(expected, geometry.hit(geometry.x(x), geometry.y(y), rotated))
                // Tap up to 39% of a grid cell off-centre; nearest crossing still wins.
                val stepX = width / kind.columns
                val stepY = height / kind.rows
                for (dx in listOf(-.39f,.39f)) for (dy in listOf(-.39f,.39f))
                    assertEquals(expected, geometry.hit(geometry.x(x)+dx*stepX,geometry.y(y)+dy*stepY,rotated))
            }
        }
    }

    @Test fun invalidOrOutsideTouchNeverBecomesMove() {
        val board = ChessBoardGeometry(ChessKind.Xiangqi, 300f, 333f)
        assertNull(board.hit(-1f,1f,false))
        assertNull(board.hit(300f,1f,false))
        assertNull(board.hit(1f,333f,true))
        assertNull(board.hit(Float.NaN,1f,false))
        assertNull(ChessBoardGeometry(ChessKind.Gomoku,0f,0f).hit(0f,0f,false))
    }

    @Test fun boardSeatAndResultNeverGuessFromColorOfPieceOrInvitationOrder() {
        val game = NativeChessMatch("id", ChessKind.Xiangqi, "a", "b", "playing", 8,
            "b", "a", "a", "b", emptyMap(), null, null, null, null, null, "甲", "乙")
        assertEquals(ChessSeat.Red,game.seat("a"))
        assertEquals(ChessSeat.Black,game.seat("b"))
        assertEquals(ChessSeat.Waiting,game.seat("else"))
        assertEquals("乙",game.displayName(game.rival("a"),"棋友"))
        val gomoku = game.copy(kind = ChessKind.Gomoku, first = "b")
        assertEquals(ChessSeat.Black,gomoku.seat("b"))
        assertEquals(ChessSeat.White,gomoku.seat("a"))
        assertEquals(ChessSeat.Waiting,gomoku.copy(first = null).seat("a"))
        assertEquals("对局未结束",game.resultTitle("a"))
        assertEquals("本局胜利",game.copy(status = "finished", winner = "a").resultTitle("a"))
        assertEquals("本局和棋",game.copy(status = "finished", winner = null).resultTitle("a"))
        assertEquals("对方获胜",game.copy(status = "finished", winner = "b").resultTitle("a"))
    }
}
