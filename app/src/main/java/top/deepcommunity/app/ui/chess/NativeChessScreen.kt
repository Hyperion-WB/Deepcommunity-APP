package top.deepcommunity.app.ui.chess

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import top.deepcommunity.app.core.designsystem.component.GlyphButton as Button
import androidx.compose.material3.ButtonDefaults
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import top.deepcommunity.app.core.designsystem.component.GlyphIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import top.deepcommunity.app.core.designsystem.component.LiquidDialog
import top.deepcommunity.app.core.designsystem.component.LiquidDialogButton
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.rememberThemeMotionAllowed

/** Game-native palettes: red lacquer / warm wood for Xiangqi, cool ink / pale
 * ash wood for Gomoku. Only two lightweight gradients on the scene and board. */
private data class ChessPalette(
    val top: Color, val bottom: Color, val panel: Color, val line: Color,
    val text: Color, val muted: Color, val accent: Color, val onAccent: Color,
    val warning: Color, val rim: Color, val rimLight: Color,
    val boardTop: Color, val boardBottom: Color, val grid: Color,
)

@Composable
private fun chessPalette(kind: ChessKind): ChessPalette {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    return remember(kind, dark) {
        if (kind == ChessKind.Xiangqi) {
            if (dark) ChessPalette(
                Color(0xFF302322), Color(0xFF1C1716), Color(0xFF3A2B28), Color(0xFF65483F),
                Color(0xFFF8E8D5), Color(0xFFCEB8A5), Color(0xFFECB77F), Color(0xFF3F2718),
                Color(0xFFFFA69A), Color(0xFF533222), Color(0xFFAA7042),
                Color(0xFFF5D8A4), Color(0xFFDFAD73), Color(0xFF78452E)
            ) else ChessPalette(
                Color(0xFFF6EBDD), Color(0xFFE5D2BC), Color(0xFFFFF6E9), Color(0xFFCEB69A),
                Color(0xFF402921), Color(0xFF765946), Color(0xFF9C3830), Color.White,
                Color(0xFF9C2A26), Color(0xFF76462C), Color(0xFFBC8C58),
                Color(0xFFF5D8A4), Color(0xFFDFAD73), Color(0xFF78452E)
            )
        } else {
            if (dark) ChessPalette(
                Color(0xFF233635), Color(0xFF142321), Color(0xFF2D4340), Color(0xFF4C6962),
                Color(0xFFE7F2E9), Color(0xFFABC2B7), Color(0xFFA4DCC0), Color(0xFF14382D),
                Color(0xFFFFAA96), Color(0xFF31423B), Color(0xFF73866C),
                Color(0xFFE8E2C2), Color(0xFFD1C59F), Color(0xFF4A574B)
            ) else ChessPalette(
                Color(0xFFF0F3E8), Color(0xFFD6E3D6), Color(0xFFF8FCF3), Color(0xFFACC0AD),
                Color(0xFF213B30), Color(0xFF52705E), Color(0xFF246749), Color.White,
                Color(0xFF9C2A26), Color(0xFF566B55), Color(0xFF8F9F79),
                Color(0xFFE8E2C2), Color(0xFFD1C59F), Color(0xFF4A574B)
            )
        }
    }
}

/** In-memory presentation state scoped to the authenticated navigation ViewModel. */
internal class ChessWorkspaceUi {
    var query by mutableStateOf("")
    val lobby = ChessKind.entries.associateWith { LazyListState(0, 0) }
    val standings = LazyListState(0, 0)
    private var matchId: String? = null
    var phoneScroll = ScrollState(0)
        private set
    var boardScroll = ScrollState(0)
        private set
    var panelScroll = ScrollState(0)
        private set
    fun openMatch(id: String) {
        if (matchId == id) return
        matchId = id
        phoneScroll = ScrollState(0)
        boardScroll = ScrollState(0)
        panelScroll = ScrollState(0)
    }
    fun clearMatch() { matchId = null }
}

@Composable
internal fun NativeChessScreen(
    onBack: () -> Unit,
    active: Boolean = true,
    initialMatchId: String? = null,
    vm: NativeChessViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(initialMatchId, active, lifecycle) {
        if (active) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (validChessId(initialMatchId) && vm.consumeInitialLink(initialMatchId!!)) {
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
    val standings = state.standings
    val kind = match?.kind ?: state.kind
    val palette = chessPalette(kind)
    val workspace = vm.workspace
    val query = workspace.query
    var invite by remember(owner, state.kind) { mutableStateOf<Pair<String, String>?>(null) }
    var resign by remember(owner, match?.id) { mutableStateOf(false) }
    val canWrite = active && owner != null && !state.busy && !state.stale
    // A temporary match/standings destination must not throw the player back
    // to the top of a long lobby history. No previous account shares this state.
    val lobbyScroll = workspace.lobby
    val standingsScroll = workspace.standings
    val exit: () -> Unit = {
        if (!state.busy) {
            if (standings != null) vm.closeStandings()
            else if (match != null) vm.closeMatch()
            else onBack()
        }
    }
    BackHandler(enabled = active && (standings != null || match != null || state.busy)) { exit() }

    Column(Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(palette.top, palette.bottom)))
        .statusBarsPadding().navigationBarsPadding()) {
        ChessHeader(kind, palette,
            title = if (standings != null) "棋馆赛季榜" else if (match == null) "对弈棋馆" else kind.title,
            subtitle = when {
                standings != null -> standings.str("season").orEmpty()
                match?.status == "playing" -> "对局中"
                match?.status == "finished" -> "终局回顾"
                match != null -> "棋局邀请"
                kind == ChessKind.Xiangqi -> "楚河 · 汉界"
                else -> "黑白 · 连珠"
            },
            busy = state.busy,
            onBack = exit,
            onRefresh = { if (standings != null) vm.standings() else vm.refresh() }
        )
        state.error?.let { error ->
            Row(Modifier.fillMaxWidth().background(palette.warning.copy(alpha = .12f))
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(error, Modifier.weight(1f), color = palette.warning, style = MaterialTheme.typography.bodySmall)
                ChessAction("同步", palette, { vm.refresh() },
                    enabled = active && !state.busy, primary = false, modifier = Modifier.widthIn(min = 68.dp))
            }
        }
        when {
            standings != null -> key("standings", owner) {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),
                    state = standingsScroll,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    chessStandingItems(standings, palette)
                    item(key = "standings-back") {
                        ChessAction("返回棋馆", palette, vm::closeStandings, primary = false, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            match == null -> key("lobby", owner, kind) {
                ChessLobbyListLayout(
                    state = lobbyScroll.getValue(kind),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    rankEntry = {
                        ChessAction("查看本赛季排行榜", palette, vm::standings,
                            enabled = owner != null && !state.busy, primary = false, modifier = Modifier.fillMaxWidth())
                    },
                    beforeRank = {
                        item(key = "kind") {
                            ChessKindSwitch(kind, palette, enabled = !state.busy && state.queue != "searching",
                                onSelect = vm::kind)
                        }
                        item(key = "hero") {
                            ChessHero(kind, palette, searching = state.queue == "searching", loading = state.busy)
                        }
                        item(key = "matchmaking") {
                            ChessAction(if (state.queue == "searching") "取消匹配" else "开始匹配",
                                palette, { vm.queue(state.queue != "searching") },
                                enabled = canWrite, primary = state.queue != "searching", modifier = Modifier.fillMaxWidth())
                        }
                    },
                    afterRank = {
                        item(key = "invite-heading") {
                            ChessSectionTitle("邀请好友", "指定棋友 · 直接对局", palette)
                        }
                        item(key = "invite-search") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(query, { workspace.query = it.take(64) }, label = { Text("用户名或昵称") },
                                    singleLine = true, modifier = Modifier.weight(1f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.text, unfocusedTextColor = palette.text,
                                        focusedBorderColor = palette.accent, unfocusedBorderColor = palette.line,
                                        focusedLabelColor = palette.accent, unfocusedLabelColor = palette.muted,
                                        cursorColor = palette.accent
                                    ), shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = {
                                        if (owner != null && !state.busy && query.isNotBlank()) vm.search(query)
                                    }))
                                ChessAction("找棋友", palette, { vm.search(query) },
                                    enabled = owner != null && !state.busy && query.isNotBlank(), primary = false)
                            }
                        }
                        state.users.distinctBy { it.str("user_id") }.forEach { result ->
                            val id = result.str("user_id") ?: return@forEach
                            val label = result.str("nickname")?.takeIf { it.isNotBlank() } ?: result.str("username") ?: "棋友"
                            // Keep each invite target stable even when results reorder.
                            item(key = "friend:$id") {
                                ChessLobbyRow(label, "邀请对弈", palette, kind, enabled = canWrite) { invite = id to label }
                            }
                        }
                        item(key = "history-heading") {
                            ChessSectionTitle("我的棋局", "恢复对局 · 查看战绩", palette)
                        }
                        val games = state.items.filter { it.kind == kind }.distinctBy { it.id }
                        if (games.isEmpty()) item(key = "history-empty") {
                            Text(if (state.busy) "正在同步棋局…" else "尚无此类型的棋局",
                                style = MaterialTheme.typography.bodyMedium, color = palette.muted,
                                modifier = Modifier.padding(vertical = 6.dp))
                        }
                        games.forEach { game ->
                            val peer = owner?.let { game.displayName(game.rival(it), "棋友") } ?: "棋友"
                            val action = when (game.status) {
                                "playing" -> "恢复对局"
                                "pending" -> if (game.invitee == owner) "查看邀请" else "待对方接受"
                                "finished" -> "查看结果"
                                else -> "查看棋局"
                            }
                            item(key = "match:${game.id}") {
                                ChessLobbyRow(peer, action, palette, kind, enabled = !state.busy) { vm.open(game.id) }
                            }
                        }
                    },
                )
            }
            owner != null -> key(match.id, owner) {
                // Layout-specific scroll anchors survive changes between wide and compact modes.
                val anchors = remember(workspace, match.id) { workspace.apply { openMatch(match.id) } }
                var selection by remember(match.sequence) { mutableStateOf<ChessPoint?>(null) }
                val boardVisible = match.status == "playing" || match.status == "finished"
                val board: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { limit ->
                    NativeChessBoard(match, owner, selection, canWrite && match.canMove(owner), palette, maxBoardWidth = limit) { point ->
                            if (match.kind == ChessKind.Gomoku) {
                                if (point !in match.cells) vm.move(point, null)
                            } else if (match.belongs(point, owner)) selection = if (selection == point) null else point
                            else selection?.let { start -> vm.move(point, start) }
                        }
                }
                val information: @Composable () -> Unit = {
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
                            color = palette.muted,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 28.dp)
                        )
                    when (match.status) {
                        "finished" -> ChessResult(match, owner, palette)
                        "pending" -> ChessInvitation(match, owner, palette)
                        "playing" -> Unit
                        else -> Text(when (match.status) {
                            "declined" -> "邀请已拒绝"
                            "cancelled" -> "邀请已取消"
                            "expired" -> "邀请已过期"
                            else -> "对局已结束"
                        }, color = palette.muted, style = MaterialTheme.typography.titleMedium)
                    }
                }
                val controls: @Composable () -> Unit = {
                    ChessMatchDock(match, owner, palette, canWrite, !state.busy,
                    control = vm::control, draw = vm::draw, onResign = { resign = true }, onLobby = vm::closeMatch)
                }
                val tablet = top.deepcommunity.app.ui.navigation.LocalTabletWindow.current
                if ((tablet.gameWorkspace || tablet.landscapeGameWorkspace) && boardVisible) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(if (tablet.compactLandscape) 6.dp else 12.dp)) {
                        val limit = minOf(if (tablet.compactLandscape) 420.dp else 620.dp,
                            maxOf(if (tablet.compactLandscape) 160.dp else 260.dp,
                                (maxHeight - (if (tablet.compactLandscape) 12.dp else 24.dp)) *
                                    (match.kind.columns.toFloat() / match.kind.rows)))
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(if (tablet.compactLandscape) 9.dp else 16.dp)) {
                            Column(Modifier.weight(if (tablet.compactLandscape) 1.22f else 1.65f).fillMaxHeight().verticalScroll(anchors.boardScroll),
                                horizontalAlignment = Alignment.CenterHorizontally) { board(limit) }
                            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(anchors.panelScroll),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ChessMatchHud(match, owner, palette, state.busy, state.stale)
                                information()
                                controls()
                            }
                        }
                    }
                } else {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(anchors.phoneScroll)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChessMatchHud(match, owner, palette, state.busy, state.stale)
                        if (boardVisible) board(520.dp)
                        information()
                    }
                    controls()
                }
            }
            else -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("请先登录社区", color = palette.muted)
            }
        }
    }
    if (invite != null && active) LiquidDialog(onDismissRequest = { invite = null }) {
        Text("发出对弈邀请", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("邀请 ${invite?.second} 下${state.kind.title}？", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        LiquidDialogButton("发送邀请", true, onClick = {
            val id = invite?.first; invite = null; if (id != null) vm.invite(id)
        })
        LiquidDialogButton("暂不邀请", false, onClick = { invite = null })
    }
    if (resign && active) LiquidDialog(onDismissRequest = { resign = false }) {
        Text("确认认输？", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("提交后此局结束，以服务器结算为准。", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        LiquidDialogButton("确认认输", true, onClick = { resign = false; vm.control("resign") })
        LiquidDialogButton("继续下棋", false, onClick = { resign = false })
    }
}

@Composable
private fun ChessHeader(kind: ChessKind, p: ChessPalette, title: String, subtitle: String,
    busy: Boolean, onBack: () -> Unit, onRefresh: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).heightIn(min = if (top.deepcommunity.app.ui.navigation.LocalTabletWindow.current.compactLandscape) 48.dp else 54.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, enabled = !busy) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = p.text)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text(title, color = p.text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (subtitle.isNotBlank()) Text(subtitle, color = p.muted, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ChessSeal(kind, p, Modifier.size(30.dp))
        IconButton(onClick = onRefresh, enabled = !busy) {
            Icon(Icons.Outlined.Refresh, "同步棋局", tint = p.text)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line.copy(alpha = .55f)))
}

@Composable
private fun ChessAction(text: String, p: ChessPalette, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true, primary: Boolean = true, danger: Boolean = false) {
    val ink = if (danger) p.warning else p.text
    Button(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(11.dp),
        border = if (primary) null else BorderStroke(1.dp, if (danger) p.warning.copy(alpha = .5f) else p.line),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) p.accent else p.panel,
            contentColor = if (primary) p.onAccent else ink,
            disabledContainerColor = p.panel.copy(alpha = .64f),
            disabledContentColor = p.muted.copy(alpha = .64f)
        ), contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)) {
        Text(text, fontWeight = if (primary) FontWeight.Bold else FontWeight.Medium,
            style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ChessKindSwitch(kind: ChessKind, p: ChessPalette, enabled: Boolean, onSelect: (ChessKind) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(p.panel).border(1.dp, p.line, RoundedCornerShape(14.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ChessKind.entries.forEach { item ->
            val selected = item == kind
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                .background(if (selected) p.accent else Color.Transparent)
                .clickable(enabled = enabled, role = Role.Tab) { onSelect(item) }
                .semantics { this.selected = selected }, contentAlignment = Alignment.Center) {
                Text(item.title, color = if (selected) p.onAccent else p.text, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ChessSectionTitle(title: String, detail: String, p: ChessPalette) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.width(3.dp).height(17.dp).background(p.accent, RoundedCornerShape(3.dp)))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = p.text,
                modifier = Modifier.semantics { heading() })
        }
        Text(detail, color = p.muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ChessHero(kind: ChessKind, p: ChessPalette, searching: Boolean, loading: Boolean) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(Brush.linearGradient(listOf(p.panel, p.rim.copy(alpha = .20f))))
        .border(1.dp, p.line, RoundedCornerShape(18.dp))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 134.dp).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (kind == ChessKind.Xiangqi) "楚河汉界" else "黑白连珠", color = p.text,
                    fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text(if (searching) "正在寻找棋友" else kind.title, color = p.accent,
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(when {
                    searching -> "找到对手后自动进入对局，可随时取消。"
                    loading -> "正在同步棋馆…"
                    kind == ChessKind.Xiangqi -> "进退有度 · 运筹帷幄"
                    else -> "纵横十五路 · 五子成线"
                }, color = p.muted, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            ChessHeroArt(kind, p, Modifier.size(100.dp))
        }
    }
}

@Composable
private fun ChessSeal(kind: ChessKind, p: ChessPalette, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension * .44f
        val center = Offset(size.width * .5f, size.height * .5f)
        drawCircle(p.rim, r, center + Offset(0f, r * .12f))
        drawCircle(p.boardTop, r, center)
        drawCircle(p.grid, r * .86f, center, style = Stroke(r * .055f))
        if (kind == ChessKind.Gomoku) {
            drawStone(center + Offset(-r * .28f, -r * .25f), r * .47f, false)
            drawStone(center + Offset(r * .25f, r * .24f), r * .47f, true)
        } else {
            val line = r * .065f
            for (i in -1..1) {
                drawLine(Color(0xFF9B3029), center + Offset(i*r*.38f,-r*.56f), center + Offset(i*r*.38f,r*.56f), line)
                drawLine(Color(0xFF9B3029), center + Offset(-r*.56f,i*r*.38f), center + Offset(r*.56f,i*r*.38f), line)
            }
        }
    }
}

@Composable
private fun ChessHeroArt(kind: ChessKind, p: ChessPalette, modifier: Modifier) {
    Canvas(modifier) {
        val edge = size.minDimension * .09f
        val slab = size.minDimension - edge * 2
        val corner = androidx.compose.ui.geometry.CornerRadius(slab * .11f)
        val origin = Offset(edge, edge)
        drawRoundRect(p.rim, origin + Offset(0f, slab*.035f), Size(slab, slab), corner)
        drawRoundRect(Brush.verticalGradient(listOf(p.boardTop, p.boardBottom)), origin, Size(slab, slab), corner)
        val step = slab / 6
        for (i in 1..5) {
            val n = edge + step*i
            drawLine(p.grid.copy(alpha=.72f), Offset(n,edge+step), Offset(n,edge+step*5), slab*.012f)
            drawLine(p.grid.copy(alpha=.72f), Offset(edge+step,n), Offset(edge+step*5,n), slab*.012f)
        }
        if (kind == ChessKind.Gomoku) {
            drawStone(Offset(edge+step*2,edge+step*2), step*.43f, false)
            drawStone(Offset(edge+step*3,edge+step*3), step*.43f, true)
            drawStone(Offset(edge+step*4,edge+step*4), step*.43f, false)
        } else {
            val r = step*.69f
            for ((point, red) in listOf(Offset(edge+step*2,edge+step*4) to true,
                Offset(edge+step*4,edge+step*2) to false)) {
                drawCircle(Color(0xFF8C4F2B),r,point + Offset(0f,r*.09f))
                drawCircle(Color(0xFFFFE8BC),r,point)
                val ink = if (red) Color(0xFFAA3028) else Color(0xFF42342B)
                drawCircle(ink,r*.77f,point,style=Stroke(r*.07f))
                drawLine(ink,point + Offset(-r*.36f,0f),point + Offset(r*.36f,0f),r*.10f)
                drawLine(ink,point + Offset(0f,-r*.36f),point + Offset(0f,r*.36f),r*.10f)
            }
        }
    }
}

@Composable
private fun ChessLobbyRow(title: String, action: String, p: ChessPalette, kind: ChessKind,
    enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(RoundedCornerShape(12.dp))
        .background(p.panel.copy(alpha = if (enabled) .82f else .46f))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ChessSeal(kind, p, Modifier.size(34.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(action, color = p.muted, style = MaterialTheme.typography.labelSmall)
        }
        Text("›", color = p.accent, fontSize = 23.sp)
    }
}

@Composable
private fun ChessMatchHud(game: NativeChessMatch, owner: String, p: ChessPalette,
    busy: Boolean, stale: Boolean) {
    val other = game.rival(owner)
    val playing = game.status == "playing"
    val away = game.recovery?.str("peer_presence") == "away"
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            ChessPlayer(game.displayName(other, "棋友"), game.seat(other), "对手", playing && game.turn == other,
                p, Modifier.weight(1f), game.kind)
            Text("VS", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.Black)
            ChessPlayer(game.displayName(owner, "我"), game.seat(owner), "我方", playing && game.turn == owner,
                p, Modifier.weight(1f), game.kind)
        }
        val status = when {
            stale -> "待核对 · 棋盘只读"
            busy -> "正在确认操作"
            playing && game.turn == owner -> "轮到你落子"
            playing && away -> "对手暂离 · 等待重连"
            playing -> "等待对手落子"
            game.status == "finished" -> game.resultTitle(owner)
            game.status == "pending" -> "等待邀请确认"
            else -> "对局已结束"
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.panel)
            .padding(horizontal = 10.dp, vertical = 7.dp).semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(if (stale) p.warning else p.accent, CircleShape))
            Text(status, color = if (stale) p.warning else p.text, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text((when (game.first) { owner -> "先手"; null -> ""; else -> "后手" }).let { if (it.isBlank()) "" else "$it · " } + "${game.sequence} 手", color = p.muted, style = MaterialTheme.typography.labelSmall)
        }
        if (away && playing && game.turn == owner && !stale) {
            Text("对手暂离，等待重连；对局状态由服务器确认", color = p.muted,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ChessPlayer(name: String, seat: ChessSeat, label: String, turn: Boolean, p: ChessPalette,
    modifier: Modifier, gameKind: ChessKind) {
    val outline = if (turn) p.accent else p.line
    Row(modifier.heightIn(min = 54.dp).clip(RoundedCornerShape(11.dp)).background(p.panel)
        .border(if (turn) 1.5.dp else 1.dp, outline, RoundedCornerShape(11.dp))
        .padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(26.dp)) {
            val r = size.minDimension * .45f
            if (seat == ChessSeat.White || (seat == ChessSeat.Black && gameKind == ChessKind.Gomoku)) drawStone(center, r, seat == ChessSeat.White)
            else {
                drawCircle(p.rim, r, center + Offset(0f,r*.07f))
                drawCircle(p.boardTop, r, center)
                drawCircle(if (seat == ChessSeat.Red) Color(0xFF9B3029) else p.grid, r*.78f, center, style = Stroke(r*.09f))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(name, color = p.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$label · ${seat.label}", color = if (turn) p.accent else p.muted,
                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChessResult(game: NativeChessMatch, owner: String, p: ChessPalette) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.panel)
        .border(1.dp, p.line, RoundedCornerShape(14.dp)).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ChessSeal(game.kind, p, Modifier.size(52.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(game.resultTitle(owner), color = p.accent, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black)
            Text("共 ${game.sequence} 手 · " + when (game.first) { owner -> "你先手"; null -> "未开局"; else -> "对方先手" },
                color = p.muted, style = MaterialTheme.typography.bodySmall)
            Text("排名和积分以服务器结算为准", color = p.muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ChessInvitation(game: NativeChessMatch, owner: String, p: ChessPalette) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ChessHeroArt(game.kind, p, Modifier.size(134.dp))
        Text(if (game.invitee == owner) "棋友邀请你对弈" else "邀请已发出", color = p.text,
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(if (game.invitee == owner) "接受邀请后进入对局。" else "等待对方接受邀请。",
            color = p.muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ChessMatchDock(game: NativeChessMatch, owner: String, p: ChessPalette, canWrite: Boolean,
    canLeave: Boolean, control: (String) -> Unit, draw: (String) -> Unit, onResign: () -> Unit, onLobby: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(p.bottom).border(
        1.dp, p.line.copy(alpha = .4f), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (game.status == "playing") {
            val offer = game.drawOffer?.str("offered_by")
            when {
                offer == null -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChessAction("提议和棋", p, { draw("offer") }, Modifier.weight(1f), canWrite, primary = false)
                    ChessAction("认输", p, onResign, Modifier.weight(1f), canWrite, primary = false, danger = true)
                }
                offer == owner -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("等待对方处理和棋申请。", Modifier.weight(1f), color = p.muted,
                        style = MaterialTheme.typography.bodySmall)
                    ChessAction("认输", p, onResign, enabled = canWrite, primary = false, danger = true)
                }
                else -> {
                    Text("对方提议和棋", color = p.accent, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChessAction("同意和棋", p, { draw("accept") }, Modifier.weight(1f), canWrite)
                        ChessAction("继续下棋", p, { draw("decline") }, Modifier.weight(1f), canWrite, primary = false)
                    }
                    ChessAction("认输", p, onResign, Modifier.fillMaxWidth(), canWrite, primary = false, danger = true)
                }
            }
        }
        if (game.status == "pending") {
            if (owner == game.invitee) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChessAction("接受邀请", p, { control("accept") }, Modifier.weight(1f), canWrite)
                ChessAction("拒绝邀请", p, { control("decline") }, Modifier.weight(1f), canWrite, primary = false)
            } else if (owner == game.inviter) ChessAction("撤回邀请", p, { control("cancel") },
                Modifier.fillMaxWidth(), canWrite, primary = false)
        }
        ChessAction("返回棋馆", p, onLobby, Modifier.fillMaxWidth(), canLeave, primary = game.status == "finished")
    }
}

/** One shared layout for the chess lobby. Rank remains ahead of potentially
 * long search/history lists, and only visible rows compose on entry. */
@Composable
internal fun ChessLobbyListLayout(
    state: LazyListState,
    modifier: Modifier = Modifier,
    rankEntry: @Composable () -> Unit,
    beforeRank: LazyListScope.() -> Unit,
    afterRank: LazyListScope.() -> Unit,
) {
    LazyColumn(modifier.testTag("chess-lobby-list"),
        state = state, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        beforeRank()
        item(key = "rank-entry") { rankEntry() }
        afterRank()
    }
}

private fun LazyListScope.chessStandingItems(data: JsonObject, p: ChessPalette) {
    item(key = "standings-heading") {
        ChessSectionTitle("赛季排行榜", data.str("season").orEmpty(), p)
    }
    data.objects("boards").take(3).forEachIndexed { boardIndex, board ->
        item(key = "board:$boardIndex") {
            ChessSectionTitle(board.str("label").orEmpty(),
                board.integer("my_rank")?.let { "我的排名 · 第 $it 名" } ?: "当前赛季战绩", p)
        }
        val rows = board.objects("items").take(50)
        if (rows.isEmpty()) item(key = "board-empty:$boardIndex") {
            Text("本榜暂无符合条件的棋手。", color = p.muted, style = MaterialTheme.typography.bodyMedium)
        }
        rows.forEachIndexed { index, rank ->
            item(key = "rank:$boardIndex:${rank.str("user_id").orEmpty()}:$index") {
                val position = rank.integer("rank")
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (position != null && position in 1..3) p.accent.copy(alpha = .11f) else p.panel.copy(alpha = .56f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(position?.toString() ?: "·", color = if (position != null && position in 1..3) p.accent else p.muted,
                        fontWeight = FontWeight.Black, modifier = Modifier.widthIn(min = 30.dp))
                    Text(rank.str("nickname").orEmpty(), Modifier.weight(1f), color = p.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${rank.integer("wins") ?: 0} 胜", color = p.muted, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun DrawScope.drawStone(xy: Offset, r: Float, white: Boolean) {
    val stops = if (white) listOf(Color(0xFFFFFFFF), Color(0xFFF4F2E7), Color(0xFFBEBCAE))
        else listOf(Color(0xFF707B77), Color(0xFF2D3433), Color(0xFF111817))
    drawCircle(Color(0x50502E20), r, xy + Offset(0f, r*.12f))
    drawCircle(Brush.radialGradient(stops, xy - Offset(r*.35f, r*.35f), r*1.55f), r, xy)
    drawCircle(if (white) Color(0xFFAAA798) else Color(0xFF23342D), r, xy, style = Stroke(r*.045f))
}

@Composable
private fun NativeChessBoard(game: NativeChessMatch, owner: String, selected: ChessPoint?, enabled: Boolean,
    p: ChessPalette, maxBoardWidth: androidx.compose.ui.unit.Dp = 520.dp, onPoint: (ChessPoint) -> Unit) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true } }
    val action by rememberUpdatedState(onPoint)
    val kind = game.kind
    val rotate = game.rotated(owner)
    val touch = if (enabled) Modifier.pointerInput(kind, rotate) {
        detectTapGestures { tap ->
            ChessBoardGeometry(kind, size.width.toFloat(), size.height.toFloat())
                .hit(tap.x, tap.y, rotate)?.let(action)
        }
    } else Modifier
    val motionAllowed = rememberThemeMotionAllowed()
    val wideBoard = top.deepcommunity.app.ui.navigation.LocalTabletWindow.current.let { it.gameWorkspace || it.landscapeGameWorkspace }
    // A resize or a change of workspace must not replay an already visible
    // last move. New sequences still animate normally while playing.
    var lastSequence by remember(game.id) { mutableStateOf(if (wideBoard) game.sequence else null) }
    val arrival = remember(game.id) { Animatable(1f) }
    LaunchedEffect(game.id, game.sequence, motionAllowed) {
        val isNewMove = !wideBoard || lastSequence != game.sequence
        lastSequence = game.sequence
        if (isNewMove && game.last != null && motionAllowed) {
            arrival.snapTo(0f)
            arrival.animateTo(1f, tween(280, easing = DeepMotion.glide))
        } else arrival.snapTo(1f)
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = maxBoardWidth).fillMaxWidth().clip(RoundedCornerShape(13.dp))
            .background(Brush.verticalGradient(listOf(p.rimLight, p.rim)))
            .border(1.dp, p.rimLight, RoundedCornerShape(13.dp)).padding(5.dp)) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(kind.columns.toFloat()/kind.rows)
                .clip(RoundedCornerShape(8.dp)).then(touch)
                .semantics { contentDescription = "${kind.title}棋盘，共 ${game.cells.size} 枚棋子；棋子位于横纵线交叉点" }) {
                val geom = ChessBoardGeometry(kind, size.width, size.height)
                val unit = geom.unit
                fun offset(x: Int, y: Int) = Offset(geom.x(x), geom.y(y))
                drawRect(Brush.verticalGradient(listOf(p.boardTop, p.boardBottom, p.boardTop)))
                // Sparse grain on the table; no textures or animated blur.
                repeat(10) { row ->
                    val y = size.height * (row+1)/11
                    drawLine(p.grid.copy(alpha = .065f), Offset(0f,y), Offset(size.width,y + unit*.08f), 1.dp.toPx())
                }
                val line = p.grid
                val stroke = maxOf(1f, unit*.027f)
                for (y in 0 until kind.rows) drawLine(line, offset(0,y), offset(kind.columns-1,y), stroke)
                for (x in 0 until kind.columns) {
                    if (kind == ChessKind.Xiangqi && x in 1..7) {
                        drawLine(line,offset(x,0),offset(x,4),stroke)
                        drawLine(line,offset(x,5),offset(x,9),stroke)
                    } else drawLine(line,offset(x,0),offset(x,kind.rows-1),stroke)
                }
                val inset = unit*.13f
                drawRect(line.copy(alpha=.65f), offset(0,0)-Offset(inset,inset),
                    Size(geom.x(kind.columns-1)-geom.x(0)+inset*2, geom.y(kind.rows-1)-geom.y(0)+inset*2),
                    style = Stroke(stroke*.68f))
                if (kind == ChessKind.Xiangqi) {
                    for (y in listOf(0,7)) {
                        drawLine(line,offset(3,y),offset(5,y+2),stroke)
                        drawLine(line,offset(5,y),offset(3,y+2),stroke)
                    }
                    val marked = buildList {
                        for (y in listOf(2,7)) for (x in listOf(1,7)) add(ChessPoint(x,y))
                        for (y in listOf(3,6)) for (x in 0..8 step 2) add(ChessPoint(x,y))
                    }
                    for (position in marked) {
                        val at = offset(position.x,position.y)
                        for (sx in listOf(-1,1)) for (sy in listOf(-1,1)) {
                            if ((position.x == 0 && sx < 0) || (position.x == 8 && sx > 0)) continue
                            val a = at + Offset(sx*unit*.13f,sy*unit*.13f)
                            drawLine(line,a,a+Offset(sx*unit*.10f,0f),stroke*.75f)
                            drawLine(line,a,a+Offset(0f,sy*unit*.10f),stroke*.75f)
                        }
                    }
                    drawIntoCanvas { canvas ->
                        paint.color = Color(0xFF8D593B).toArgb()
                        paint.textSize = unit*.50f
                        val baseline = (geom.y(4)+geom.y(5))*.5f - (paint.ascent()+paint.descent())/2f
                        canvas.nativeCanvas.drawText("楚 河", size.width*.29f, baseline, paint)
                        canvas.nativeCanvas.drawText("漢 界", size.width*.71f, baseline, paint)
                    }
                } else {
                    for (x in 3..11 step 4) for (y in 3..11 step 4)
                        drawCircle(line,unit*.082f,offset(x,y))
                }
                val radius = unit*.43f
                for ((point,piece) in game.cells) {
                    val display = kind.orient(point,rotate)
                    val xy = offset(display.x,display.y)
                    val last = point == game.last
                    val progress = if (last) arrival.value else 1f
                    val r = radius*(.88f + .12f*progress)
                    if (kind == ChessKind.Gomoku) drawStone(xy,r,piece == "2")
                    else {
                        val red = piece.startsWith('r')
                        val ink = if (red) Color(0xFFAA2727) else Color(0xFF22201E)
                        drawCircle(Color(0x55422C1F),r,xy + Offset(0f,unit*.055f))
                        drawCircle(Color(0xFF8B5938),r,xy)
                        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF5D9),Color(0xFFE9BC80)),
                            xy - Offset(r*.3f,r*.3f), r*1.5f),r*.94f,xy)
                        drawCircle(ink,r*.80f,xy,style = Stroke(unit*.022f))
                        val glyph = when (piece.last()) {
                            'K' -> if (red) "帥" else "將"; 'A' -> if (red) "仕" else "士"; 'E' -> if (red) "相" else "象"
                            'H' -> "馬"; 'R' -> "車"; 'C' -> if (red) "炮" else "砲"; else -> if (red) "兵" else "卒"
                        }
                        drawIntoCanvas { canvas ->
                            paint.color = ink.toArgb()
                            paint.textSize = r*1.24f
                            canvas.nativeCanvas.drawText(glyph,xy.x,xy.y-(paint.ascent()+paint.descent())/2f,paint)
                        }
                    }
                    if (last) {
                        val dot = xy + Offset(r*.62f,-r*.62f)
                        drawCircle(Color(0xFFFFF6D1),unit*.116f,dot)
                        drawCircle(if (kind == ChessKind.Gomoku) Color(0xFF246B55) else Color(0xFFC84432),unit*.074f,dot)
                    }
                    if (selected == point) {
                        drawCircle(Color(0xFFFFF4CF),radius + unit*.047f,xy,style = Stroke(unit*.046f))
                        drawCircle(Color(0xFF246B55),radius + unit*.047f,xy,style = Stroke(unit*.028f))
                    }
                }
            }
        }
    }
}
