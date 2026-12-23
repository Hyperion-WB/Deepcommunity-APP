package top.deepcommunity.app.ui.chess

import kotlinx.serialization.json.*

internal enum class ChessKind(val code: String, val title: String, val columns: Int, val rows: Int) {
    Xiangqi("xiangqi", "中国象棋", 9, 10), Gomoku("gomoku", "五子棋", 15, 15);
    companion object { fun from(code: String?) = entries.firstOrNull { it.code == code } }
}
internal data class ChessPoint(val x: Int, val y: Int) {
    val key get() = "$x,$y"
}
internal fun ChessKind.contains(p: ChessPoint) = p.x in 0 until columns && p.y in 0 until rows
/** 180° is its own inverse; service coordinates remain unchanged. */
internal fun ChessKind.orient(p: ChessPoint, rotated: Boolean): ChessPoint =
    if (rotated && this == ChessKind.Xiangqi) ChessPoint(columns - 1 - p.x, rows - 1 - p.y) else p

internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
internal fun JsonObject.integer(key: String): Int? = (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
internal fun JsonObject.obj(key: String) = this[key] as? JsonObject
internal fun JsonObject.objects(key: String) = (this[key] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
private val idPattern = Regex("[a-fA-F0-9]{8}(?:-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}")
internal fun validChessId(id: String?) = id != null && idPattern.matches(id)
private val xiangqiPiece = Regex("[rb][RHEAKCP]")

internal data class NativeChessMatch(
    val id: String, val kind: ChessKind, val inviter: String, val invitee: String,
    val status: String, val sequence: Int, val turn: String?, val first: String?,
    val red: String?, val black: String?, val cells: Map<ChessPoint, String>,
    val winner: String?, val result: String?, val last: ChessPoint?,
    val drawOffer: JsonObject?, val recovery: JsonObject?,
    val inviterName: String?, val inviteeName: String?,
) {
    fun contains(owner: String) = owner == inviter || owner == invitee
    fun rotated(owner: String) = kind == ChessKind.Xiangqi && black == owner
    fun canMove(owner: String) = contains(owner) && status == "playing" && turn == owner
    fun belongs(point: ChessPoint, owner: String) = kind == ChessKind.Xiangqi &&
        when (owner) {
            red -> cells[point]?.startsWith('r') == true
            black -> cells[point]?.startsWith('b') == true
            else -> false
        }
}
internal fun JsonObject.nativeMatch(): NativeChessMatch? {
    val id = str("id")?.takeIf(::validChessId) ?: return null
    val kind = ChessKind.from(str("game_code")) ?: return null
    val raw = obj("board_state") ?: return null
    val status = str("status") ?: return null
    val seq = integer("move_seq")?.takeIf { it >= 0 } ?: return null
    val inviter = str("inviter_id")?.takeIf(::validChessId) ?: return null
    val invitee = str("invitee_id")?.takeIf(::validChessId) ?: return null
    val cells = raw.obj("cells").orEmpty().mapNotNull { (k, v) ->
        val xy = k.split(',', limit = 3)
        val x = xy.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
        val y = xy.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
        val point = ChessPoint(x, y)
        if (xy.size != 2 || !kind.contains(point)) return@mapNotNull null
        val p = v as? JsonPrimitive ?: return@mapNotNull null
        val value = if (kind == ChessKind.Xiangqi) p.content.takeIf { p.isString && xiangqiPiece.matches(it) }
            else p.content.takeIf { !p.isString && (it == "1" || it == "2") }
        value?.let { point to it }
    }.toMap()
    val last = obj("last_move")?.let { m ->
        val x = m.integer("x") ?: return@let null
        val y = m.integer("y") ?: return@let null
        ChessPoint(x, y).takeIf(kind::contains)
    }
    return NativeChessMatch(id, kind, inviter, invitee, status, seq, str("turn_user_id"), str("first_player_id"),
        str("red_id") ?: raw.str("red"), str("black_id") ?: raw.str("black"), cells, str("winner_id"), str("result"),
        last, obj("draw_offer"), obj("recovery"), str("inviter_name"), str("invitee_name"))
}

internal fun NativeChessMatch.moveBody(owner: String, to: ChessPoint, from: ChessPoint?): JsonObject? {
    if (!canMove(owner) || !kind.contains(to)) return null
    if (kind == ChessKind.Xiangqi && (from == null || !kind.contains(from) || !belongs(from, owner) ||
        from == to || belongs(to, owner))) return null
    if (kind == ChessKind.Gomoku && (from != null || to in cells)) return null
    return buildJsonObject {
        put("expected_seq", sequence); put("x", to.x); put("y", to.y)
        if (from != null) { put("from_x", from.x); put("from_y", from.y) }
    }
}
