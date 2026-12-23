package top.deepcommunity.app.ui.chess

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.ui.toolbox.ToolboxPageScaffold

@Composable
internal fun NativeChessScreen(
    onBack: () -> Unit,
    active: Boolean = true,
    initialMatchId: String? = null,
    vm: NativeChessViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var initialOpened by remember(initialMatchId) { mutableStateOf(false) }
    LaunchedEffect(initialMatchId, active, lifecycle) {
        if (active) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (validChessId(initialMatchId) && !initialOpened) {
                initialOpened = true
                vm.open(initialMatchId!!)
            } else vm.refresh()
            while (true) {
                val live = vm.state.value
                delay(if (live.selected?.status == "playing" || live.queue == "searching") 3_500L else 12_000L)
                if (live.selected?.status != "finished") vm.refresh(quiet = true)
            }
        }
    }
    val match = state.selected
    val owner = state.owner
    var query by remember(owner) { mutableStateOf("") }
    var invite by remember(owner, state.kind) { mutableStateOf<Pair<String, String>?>(null) }
    var resign by remember(owner, match?.id) { mutableStateOf(false) }
    val canWrite = active && owner != null && !state.busy && !state.stale
    ToolboxPageScaffold(title = match?.kind?.title ?: "棋类对战", onBackClick = {
        if (match != null && !state.busy) vm.closeMatch() else if (!state.busy) onBack()
    }, onRefreshClick = { vm.refresh() }) {
        Column(Modifier.fillMaxSize().featheredVerticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.error?.let {
                Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
            }
            if (state.busy) Text("正在同步棋局…", style = MaterialTheme.typography.bodySmall)
            val standings = state.standings
            if (standings != null) {
                Text("棋类赛季榜 · " + standings.str("season").orEmpty(), style = MaterialTheme.typography.titleLarge)
                DeepButton("返回棋局列表", vm::closeStandings, isPrimary = false)
                standings.objects("boards").take(3).forEach { board ->
                    Text(board.str("label").orEmpty(), style = MaterialTheme.typography.titleMedium)
                    board.integer("my_rank")?.let { Text("我的排名 · 第 " + it + " 名") }
                    val rows = board.objects("items").take(50)
                    if (rows.isEmpty()) Text("本榜暂无符合条件的棋手。")
                    rows.forEach { rank -> Text(
                        (rank.integer("rank") ?: "·").toString() + "  " + rank.str("nickname").orEmpty() +
                            " · " + (rank.integer("wins") ?: 0) + " 胜",
                        style = MaterialTheme.typography.bodyMedium,
                    ) }
                }
            } else if (match == null) {
                GlassTabs(tabs = ChessKind.entries.map { it.title }, selectedIndex = state.kind.ordinal,
                    onSelect = { i -> ChessKind.entries.getOrNull(i)?.let(vm::kind) })
                if (state.queue == "searching") {
                    Text("正在等待对手，可以在此取消匹配。")
                    DeepButton("取消匹配", { vm.queue(false) }, enabled = canWrite, isPrimary = false)
                } else DeepButton("开始匹配", { vm.queue(true) }, enabled = canWrite)
                OutlinedTextField(query, { query = it.take(64) }, label = { Text("搜索用户名或昵称") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.search(query) }))
                DeepButton("找棋友", { vm.search(query) }, enabled = owner != null && !state.busy && query.isNotBlank(),
                    isPrimary = false)
                state.users.forEach { result ->
                    val id = result.str("user_id") ?: return@forEach
                    val label = result.str("nickname") ?: result.str("username") ?: "棋友"
                    DeepButton("邀请 $label", { invite = id to label }, enabled = canWrite, isPrimary = false)
                }
                DeepButton("查看本赛季排行榜", vm::standings, enabled = owner != null && !state.busy, isPrimary = false)
                Text("我的棋局", style = MaterialTheme.typography.titleMedium)
                if (state.items.none { it.kind == state.kind } && !state.busy) Text("本类型暂无棋局。")
                state.items.filter { it.kind == state.kind }.forEach { game ->
                    val peer = if (game.inviter == owner) game.inviteeName else game.inviterName
                    val action = when (game.status) {
                        "playing" -> "恢复对局"
                        "pending" -> if (game.invitee == owner) "查看邀请" else "待对方接受"
                        "finished" -> "查看结果"
                        else -> "查看棋局"
                    }
                    DeepButton("$action · ${peer?.ifBlank { null } ?: "棋友"}", { vm.open(game.id) },
                        enabled = !state.busy, isPrimary = false)
                }
            } else if (owner != null) {
                var selection by remember(match.id, match.sequence, owner) { mutableStateOf<ChessPoint?>(null) }
                val side = when (owner) {
                    match.red -> "你执红"
                    match.black -> "你执黑"
                    else -> if (match.kind == ChessKind.Gomoku) "你执白" else "观棋"
                }
                val first = when (match.first) { owner -> "你先手"; null -> "未开局"; else -> "对方先手" }
                Text(if (match.status == "pending") "对局邀请" else "$side · $first",
                    style = MaterialTheme.typography.titleLarge)
                val status = when (match.status) {
                    "playing" -> if (match.turn == owner) "轮到你走 · 第 ${match.sequence + 1} 手"
                        else "等待对方落子 · 已走 ${match.sequence} 手"
                    "finished" -> when (match.winner) { owner -> "你赢了"; null -> "和棋"; else -> "对方获胜" }
                    "pending" -> "等待邀请确认"
                    "declined" -> "邀请已拒绝"
                    "cancelled" -> "邀请已取消"
                    "expired" -> "邀请已过期"
                    else -> "对局已结束"
                }
                Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                if (match.status == "playing") {
                    val peer = match.recovery?.str("peer_presence")
                    if (peer == "away") Text("对方暂时离开，棋局仍可恢复。")
                    if (state.stale) Text("棋盘只读，重新同步后再操作。")
                }
                if (match.status == "playing" || match.status == "finished") {
                    NativeChessBoard(match, owner, selection, canWrite && match.canMove(owner)) { point ->
                        if (match.kind == ChessKind.Gomoku) vm.move(point, null)
                        else if (match.belongs(point, owner)) selection = point
                        else selection?.let { start -> vm.move(point, start) }
                    }
                }
                if (match.status == "pending") {
                    if (owner == match.invitee) {
                        DeepButton("接受邀请", { vm.control("accept") }, enabled = canWrite)
                        DeepButton("拒绝邀请", { vm.control("decline") }, enabled = canWrite, isPrimary = false)
                    } else if (owner == match.inviter) {
                        DeepButton("撤回邀请", { vm.control("cancel") }, enabled = canWrite, isPrimary = false)
                    }
                }
                if (match.status == "playing") {
                    val offer = match.drawOffer?.str("offered_by")
                    if (offer == null) DeepButton("提议和棋", { vm.draw("offer") }, enabled = canWrite, isPrimary = false)
                    else if (offer == owner) Text("等待对方处理和棋申请。")
                    else {
                        Text("对方提议和棋。")
                        DeepButton("同意和棋", { vm.draw("accept") }, enabled = canWrite)
                        DeepButton("继续下棋", { vm.draw("decline") }, enabled = canWrite, isPrimary = false)
                    }
                    DeepButton("认输", { resign = true }, enabled = canWrite, isPrimary = false)
                }
                DeepButton("返回棋局列表", vm::closeMatch, enabled = !state.busy, isPrimary = false)
            }
        }
    }
    if (invite != null && active) LiquidDialog(onDismissRequest = { invite = null }) {
        Text("邀请 ${invite?.second} 下${state.kind.title}？")
        LiquidDialogButton("发送邀请", true, onClick = {
            val id = invite?.first; invite = null; if (id != null) vm.invite(id)
        })
        LiquidDialogButton("暂不邀请", false, onClick = { invite = null })
    }
    if (resign && active) LiquidDialog(onDismissRequest = { resign = false }) {
        Text("确认认输？提交后此局结束。")
        LiquidDialogButton("确认认输", true, onClick = { resign = false; vm.control("resign") })
        LiquidDialogButton("继续下棋", false, onClick = { resign = false })
    }
}

@Composable
private fun NativeChessBoard(
    game: NativeChessMatch, owner: String, selected: ChessPoint?, enabled: Boolean, onPoint: (ChessPoint) -> Unit,
) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true } }
    val action by rememberUpdatedState(onPoint)
    val gameKind = game.kind
    val rotate = game.rotated(owner)
    val touch = if (enabled) Modifier.pointerInput(gameKind,rotate) {
        detectTapGestures { tap ->
            val stepX = size.width.toFloat() / gameKind.columns
            val stepY = size.height.toFloat() / gameKind.rows
            if (stepX <= 0f || stepY <= 0f) return@detectTapGestures
            val x = (tap.x / stepX - .5f).roundToInt()
            val y = (tap.y / stepY - .5f).roundToInt()
            val point = ChessPoint(x,y)
            if (gameKind.contains(point)) action(gameKind.orient(point, rotate))
        }
    } else Modifier
    val best = MaterialTheme.colorScheme.primary
    GlassBox(Modifier.fillMaxWidth(), shape = DeepCorners.Card, backgroundColor = Color(0xFFF0D9AE)) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(gameKind.columns.toFloat()/gameKind.rows).then(touch)
            .semantics { contentDescription = "${gameKind.title}棋盘，共 ${game.cells.size} 枚棋子" }) {
            val dx = size.width / gameKind.columns
            val dy = size.height / gameKind.rows
            val line = Color(0xFF73563F)
            fun offset(x: Int, y: Int) = Offset((x + .5f)*dx,(y + .5f)*dy)
            for (y in 0 until gameKind.rows) drawLine(line, offset(0,y), offset(gameKind.columns-1,y), 1.dp.toPx())
            for (x in 0 until gameKind.columns) {
                if (gameKind == ChessKind.Xiangqi && x in 1..7) {
                    drawLine(line,offset(x,0),offset(x,4),1.dp.toPx())
                    drawLine(line,offset(x,5),offset(x,9),1.dp.toPx())
                } else drawLine(line,offset(x,0),offset(x,gameKind.rows-1),1.dp.toPx())
            }
            if (gameKind == ChessKind.Xiangqi) for (y in listOf(0,7)) {
                drawLine(line,offset(3,y),offset(5,y+2),1.dp.toPx())
                drawLine(line,offset(5,y),offset(3,y+2),1.dp.toPx())
            }
            if (gameKind == ChessKind.Gomoku) for (x in 3..11 step 4) for (y in 3..11 step 4) {
                drawCircle(line,2.dp.toPx(),offset(x,y))
            }
            val radius = minOf(dx,dy)*.42f
            for ((point,piece) in game.cells) {
                val display = gameKind.orient(point, rotate)
                val xy = offset(display.x, display.y)
                val red = piece.startsWith('r')
                val ink = if (red) Color(0xFFAA2727) else Color(0xFF22201E)
                if (gameKind == ChessKind.Gomoku) {
                    drawCircle(ink,radius,xy)
                    if (piece == "2") drawCircle(Color(0xFFFFF6DD),radius-1.dp.toPx(),xy)
                } else {
                    drawCircle(ink,radius,xy)
                    drawCircle(Color(0xFFFFECCC),radius-1.6.dp.toPx(),xy)
                    val glyph = when (piece.last()) {
                        'K' -> if (red) "帥" else "將"; 'A' -> if (red) "仕" else "士"; 'E' -> if (red) "相" else "象"
                        'H' -> "馬"; 'R' -> "車"; 'C' -> if (red) "炮" else "砲"; else -> if (red) "兵" else "卒"
                    }
                    drawIntoCanvas { canvas ->
                        paint.color = ink.toArgb()
                        paint.textSize = radius * 1.25f
                        canvas.nativeCanvas.drawText(glyph, xy.x, xy.y - (paint.ascent()+paint.descent())/2f, paint)
                    }
                }
                if (point == game.last) drawCircle(Color(0xFFBD3C2B), radius * .18f, xy + Offset(radius*.57f,-radius*.57f))
                if (point == selected) drawCircle(best, radius + 2.dp.toPx(), xy,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            }
        }
    }
}
