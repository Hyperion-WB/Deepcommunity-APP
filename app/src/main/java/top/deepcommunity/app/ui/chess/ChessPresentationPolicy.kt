package top.deepcommunity.app.ui.chess

import kotlin.math.roundToInt

/** All drawing/gestures share the same half-cell coordinate system. No network
 * coordinates are changed when a board is resized or the black side is rotated. */
internal data class ChessBoardGeometry(val kind: ChessKind, val width: Float, val height: Float) {
    private val stepX = width / kind.columns
    private val stepY = height / kind.rows
    val unit: Float get() = minOf(stepX, stepY)

    fun x(column: Int) = (column + .5f) * stepX
    fun y(row: Int) = (row + .5f) * stepY

    fun hit(x: Float, y: Float, rotated: Boolean): ChessPoint? {
        if (!width.isFinite() || !height.isFinite() || width <= 0f || height <= 0f ||
            !x.isFinite() || !y.isFinite() || x < 0f || y < 0f || x >= width || y >= height) return null
        val point = ChessPoint((x / stepX - .5f).roundToInt(), (y / stepY - .5f).roundToInt())
        return point.takeIf(kind::contains)?.let { kind.orient(it, rotated) }
    }
}

internal enum class ChessSeat(val label: String) { Red("红方"), Black("黑方"), White("白方"), Waiting("待定") }

internal fun NativeChessMatch.seat(owner: String): ChessSeat = if (kind == ChessKind.Gomoku) {
    when {
        first == null || !contains(owner) -> ChessSeat.Waiting
        first == owner -> ChessSeat.Black
        else -> ChessSeat.White
    }
} else when (owner) {
    red -> ChessSeat.Red
    black -> ChessSeat.Black
    else -> ChessSeat.Waiting
}

internal fun NativeChessMatch.rival(owner: String) = if (owner == inviter) invitee else inviter
internal fun NativeChessMatch.displayName(id: String, fallback: String): String =
    (if (id == inviter) inviterName else if (id == invitee) inviteeName else null)
        ?.takeIf { it.isNotBlank() } ?: fallback

internal fun NativeChessMatch.resultTitle(owner: String): String = when {
    status != "finished" -> "对局未结束"
    winner == owner -> "本局胜利"
    winner == null -> "本局和棋"
    else -> "对方获胜"
}
