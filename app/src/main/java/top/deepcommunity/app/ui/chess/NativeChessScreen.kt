package top.deepcommunity.app.ui.chess

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassTabs
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed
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
        Column(Modifier.fillMaxSize().featheredVerticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.error?.let {
                Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
            }
            if (state.busy && match == null) Text("正在同步棋局…", style = MaterialTheme.typography.bodySmall)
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
                ChessLobbyBanner(state.kind, state.queue == "searching")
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
                val side = if (match.kind == ChessKind.Gomoku) {
                    if (match.first == null) "等待开局" else if (match.first == owner) "你执黑" else "你执白"
                } else when (owner) {
                    match.red -> "你执红"
                    match.black -> "你执黑"
                    else -> "观棋"
                }
                val first = when (match.first) { owner -> "你先手"; null -> "未开局"; else -> "对方先手" }
                val status = when (match.status) {
                    "playing" -> if (match.turn == owner) "轮到你落子" else "等待对方落子"
                    "finished" -> when (match.winner) { owner -> "你赢了"; null -> "和棋"; else -> "对方获胜" }
                    "pending" -> "等待邀请确认"
                    "declined" -> "邀请已拒绝"
                    "cancelled" -> "邀请已取消"
                    "expired" -> "邀请已过期"
                    else -> "对局已结束"
                }
                val peer = if (match.inviter == owner) match.inviteeName else match.inviterName
                ChessMatchHud(
                    rival = peer?.ifBlank { null } ?: "棋友",
                    side = side,
                    first = first,
                    status = status,
                    sequence = match.sequence,
                    isYourTurn = match.status == "playing" && match.turn == owner,
                    isPlaying = match.status == "playing",
                    busy = state.busy,
                    stale = state.stale,
                    away = match.recovery?.str("peer_presence") == "away",
                )
                if (match.status == "playing" || match.status == "finished") {
                    NativeChessBoard(match, owner, selection, canWrite && match.canMove(owner)) { point ->
                        if (match.kind == ChessKind.Gomoku) vm.move(point, null)
                        else if (match.belongs(point, owner)) selection = if (selection == point) null else point
                        else selection?.let { start -> vm.move(point, start) }
                    }
                    if (match.status == "playing") Text(
                        when {
                            state.stale -> "请同步棋局后继续，当前棋盘为只读。"
                            state.busy -> "正在确认本次操作…"
                            match.turn != owner -> "对手落子后，轮到你走棋。"
                            match.kind == ChessKind.Gomoku -> "轻触空白交叉点，放置棋子。"
                            selection != null -> "轻触目标交叉点；再次触碰原棋子可取消选择。"
                            else -> "先选择自己的棋子，再轻触目标交叉点。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp)
                    )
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
                    if (offer == null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DeepButton("提议和棋", { vm.draw("offer") }, modifier = Modifier.weight(1f), enabled = canWrite, isPrimary = false)
                        DeepButton("认输", { resign = true }, modifier = Modifier.weight(1f), enabled = canWrite, isPrimary = false)
                    }
                    else if (offer == owner) Text("等待对方处理和棋申请。")
                    else {
                        Text("对方提议和棋。")
                        DeepButton("同意和棋", { vm.draw("accept") }, enabled = canWrite)
                        DeepButton("继续下棋", { vm.draw("decline") }, enabled = canWrite, isPrimary = false)
                    }
                    if (offer != null) DeepButton("认输", { resign = true }, enabled = canWrite, isPrimary = false)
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
private fun ChessLobbyBanner(kind: ChessKind, searching: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(DeepCorners.Card)
            .background(colors.surfaceVariant)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(56.dp)) {
            val center = Offset(size.width * .50f, size.height * .51f)
            drawCircle(Color(0xFF523522), size.minDimension * .44f, center + Offset(0f, 2.dp.toPx()))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE9BD), Color(0xFFCC945C)), center, size.minDimension), size.minDimension * .44f, center)
            drawCircle(Color(0xFF8C4A32), size.minDimension * .36f, center, style = Stroke(1.dp.toPx()))
            if (kind == ChessKind.Gomoku) {
                drawCircle(Color(0xFF302621), size.minDimension * .24f, center + Offset(-8.dp.toPx(), -7.dp.toPx()))
                drawCircle(Color(0xFFFFF4DD), size.minDimension * .23f, center + Offset(8.dp.toPx(), 8.dp.toPx()))
            } else {
                val stroke = 3.dp.toPx()
                for (x in -1..1) drawLine(Color(0xFF9B3328), center + Offset(x * 7.dp.toPx(), -12.dp.toPx()), center + Offset(x * 7.dp.toPx(), 12.dp.toPx()), stroke)
                for (y in -1..1) drawLine(Color(0xFF9B3328), center + Offset(-12.dp.toPx(), y * 7.dp.toPx()), center + Offset(12.dp.toPx(), y * 7.dp.toPx()), stroke)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (searching) "寻找棋友中" else kind.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(if (searching) "匹配成功后自动入局" else if (kind == ChessKind.Gomoku) "黑白对弈 · 五子连珠" else "楚河汉界 · 运筹帷幄", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun ChessMatchHud(
    rival: String,
    side: String,
    first: String,
    status: String,
    sequence: Number,
    isYourTurn: Boolean,
    isPlaying: Boolean,
    busy: Boolean,
    stale: Boolean,
    away: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val currentSide = if (isYourTurn) colors.primary else colors.onSurfaceVariant
    val availability = when {
        stale -> "待同步"
        busy -> "确认中"
        away && isPlaying -> "对手暂离"
        else -> "已走 ${sequence} 手"
    }
    Column(Modifier.fillMaxWidth().clip(DeepCorners.Card)
        .background(colors.surfaceVariant)
        .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("对手", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Text(rival, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("VS", fontWeight = FontWeight.Bold, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(side, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(first, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(DeepCorners.Control).background(colors.surface)
                .border(1.dp, currentSide.copy(alpha = .28f), DeepCorners.Control)
                .padding(horizontal = 10.dp, vertical = 9.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(currentSide))
            Text(status, Modifier.weight(1f), color = currentSide, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall)
            Text(availability, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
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
    // Drawing and hit testing use the same half-cell inset. A touch anywhere in
    // an intersection's surrounding cell selects its nearest crossing.
    val touch = if (enabled) Modifier.pointerInput(gameKind, rotate) {
        detectTapGestures { tap ->
            val stepX = size.width.toFloat() / gameKind.columns
            val stepY = size.height.toFloat() / gameKind.rows
            if (stepX <= 0f || stepY <= 0f) return@detectTapGestures
            val x = (tap.x / stepX - .5f).roundToInt()
            val y = (tap.y / stepY - .5f).roundToInt()
            val point = ChessPoint(x, y)
            if (gameKind.contains(point)) action(gameKind.orient(point, rotate))
        }
    } else Modifier
    val motionAllowed = rememberThemeMotionAllowed()
    // Only the newly confirmed move plays a short reveal. Polling the same
    // sequence does not restart it, and idle boards have no running animation.
    val arrival = remember(game.id) { Animatable(1f) }
    LaunchedEffect(game.id, game.sequence, motionAllowed) {
        if (game.last != null && motionAllowed) {
            arrival.snapTo(0f)
            arrival.animateTo(1f, tween(220))
        } else arrival.snapTo(1f)
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 520.dp).fillMaxWidth()
            .clip(DeepCorners.Card)
            .background(Color(0xFF624331))
            .padding(4.dp)) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(gameKind.columns.toFloat()/gameKind.rows)
                .clip(DeepCorners.Card).then(touch)
                .semantics { contentDescription = "${gameKind.title}棋盘，共 ${game.cells.size} 枚棋子；棋子位于横纵线交叉点" }) {
                val dx = size.width / gameKind.columns
                val dy = size.height / gameKind.rows
                val line = Color(0xFF735039)
                val stroke = minOf(dx,dy) * .026f
                fun offset(x: Int, y: Int) = Offset((x + .5f)*dx,(y + .5f)*dy)
                drawRect(Brush.verticalGradient(listOf(Color(0xFFF5D7A3), Color(0xFFE2B77B), Color(0xFFEBCD9B))))
                // Sparse wood-grain accents, drawn once with the board rather
                // than many composables or texture downloads.
                repeat(8) { row ->
                    val y = size.height * (row + 1) / 9
                    drawLine(Color(0x127A4927), Offset(0f,y), Offset(size.width,y), 1.dp.toPx())
                }
                for (y in 0 until gameKind.rows) drawLine(line, offset(0,y), offset(gameKind.columns-1,y), stroke)
                for (x in 0 until gameKind.columns) {
                    if (gameKind == ChessKind.Xiangqi && x in 1..7) {
                        drawLine(line,offset(x,0),offset(x,4),stroke)
                        drawLine(line,offset(x,5),offset(x,9),stroke)
                    } else drawLine(line,offset(x,0),offset(x,gameKind.rows-1),stroke)
                }
                if (gameKind == ChessKind.Xiangqi) {
                    for (y in listOf(0,7)) {
                        drawLine(line,offset(3,y),offset(5,y+2),stroke)
                        drawLine(line,offset(5,y),offset(3,y+2),stroke)
                    }
                    drawIntoCanvas { canvas ->
                        paint.color = Color(0xFF946342).toArgb()
                        paint.textSize = minOf(dx,dy) * .51f
                        val baseline = size.height * .5f - (paint.ascent()+paint.descent())/2f
                        canvas.nativeCanvas.drawText("楚 河", size.width*.29f, baseline, paint)
                        canvas.nativeCanvas.drawText("漢 界", size.width*.71f, baseline, paint)
                    }
                }
                if (gameKind == ChessKind.Gomoku) for (x in 3..11 step 4) for (y in 3..11 step 4) {
                    drawCircle(line,minOf(dx,dy)*.075f,offset(x,y))
                }
                val unit = minOf(dx,dy)
                val radius = unit*.43f
                for ((point,piece) in game.cells) {
                    val display = gameKind.orient(point, rotate)
                    val xy = offset(display.x, display.y)
                    val red = piece.startsWith('r')
                    val ink = if (red) Color(0xFFAA2727) else Color(0xFF22201E)
                    val last = point == game.last
                    val progress = if (last) arrival.value else 1f
                    // Scale from the actual intersection; never shift the
                    // drawing or touch coordinates during the reveal.
                    val r = radius*(.88f + .12f*progress)
                    drawCircle(Color(0x45422C1F),r,xy + Offset(0f,unit*.045f))
                    if (gameKind == ChessKind.Gomoku) {
                        val white = piece == "2"
                        val stops = if (white) listOf(Color(0xFFFFFFFF),Color(0xFFF6EEDD),Color(0xFFC5B7A4))
                            else listOf(Color(0xFF707077),Color(0xFF303036),Color(0xFF121215))
                        drawCircle(Brush.radialGradient(stops, xy - Offset(r*.36f,r*.36f), r*1.5f),r,xy)
                        drawCircle(if (white) Color(0xFFB5A48D) else Color(0xFF242124),r,xy,style = Stroke(unit*.025f))
                    } else {
                        drawCircle(Color(0xFF8B5938),r,xy)
                        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF5D9),Color(0xFFECC58D)), xy - Offset(r*.3f,r*.3f), r*1.5f),r*.94f,xy)
                        drawCircle(ink,r*.82f,xy,style = Stroke(unit*.022f))
                        val glyph = when (piece.last()) {
                            'K' -> if (red) "帥" else "將"; 'A' -> if (red) "仕" else "士"; 'E' -> if (red) "相" else "象"
                            'H' -> "馬"; 'R' -> "車"; 'C' -> if (red) "炮" else "砲"; else -> if (red) "兵" else "卒"
                        }
                        drawIntoCanvas { canvas ->
                            paint.color = ink.toArgb()
                            paint.textSize = r * 1.24f
                            canvas.nativeCanvas.drawText(glyph, xy.x, xy.y - (paint.ascent()+paint.descent())/2f, paint)
                        }
                    }
                    if (last) {
                        val dot = xy + Offset(r*.61f,-r*.61f)
                        drawCircle(Color(0xFFFFF6D1),unit*.115f,dot)
                        drawCircle(Color(0xFFC84432),unit*.075f,dot)
                    }
                    if (point == selected) {
                        // Fixed high contrast even when dark themes have
                        // custom accent colours. No repaint-wide blur/glow.
                        drawCircle(Color(0xFFFFF4CF),radius + unit*.047f,xy,style = Stroke(unit*.045f))
                        drawCircle(Color(0xFF246B55),radius + unit*.047f,xy,style = Stroke(unit*.028f))
                    }
                }
            }
        }
    }
}
