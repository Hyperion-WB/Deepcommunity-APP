package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.common.Pulse
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.DrawGuessBoardStateDto
import top.deepcommunity.app.data.model.DrawGuessBoardSummaryDto
import top.deepcommunity.app.data.model.DrawPointDto
import top.deepcommunity.app.data.repository.ChatRepository

private val DRAW_PALETTE = listOf(
    "#111827", "#EF4444", "#F59E0B", "#10B981", "#3B82F6", "#8B5CF6"
)

private fun parseHexColor(hex: String): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(Color.Black)
}

/**
 * 群内原生「你画我猜」游戏弹窗（支持手绘笔画同步、撤销清空、实时猜词）
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DrawGuessBottomSheet(
    roomId: String,
    chatRepository: ChatRepository,
    onDismissRequest: () -> Unit,
    resumePoint: GroupGameResumePoint? = null,
    onReturnToChat: ((GroupGameResumePoint) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resultHaptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var boards by remember { mutableStateOf<List<DrawGuessBoardSummaryDto>>(emptyList()) }
    var pendingResume by remember(roomId) {
        mutableStateOf(resumePoint?.takeIf { it.kind == GroupGameResumeKind.DrawGuess && it.gameId.isNotBlank() })
    }
    var activeBoardId by remember(roomId) { mutableStateOf(pendingResume?.gameId) }
    var resumeUnavailable by remember(roomId) { mutableStateOf(false) }
    var returningToChat by remember(roomId) { mutableStateOf(false) }
    var pendingBoardWrites by remember(roomId) { mutableStateOf(0) }
    var boardState by remember { mutableStateOf<DrawGuessBoardStateDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }

    var selectedColor by remember { mutableStateOf(DRAW_PALETTE.first()) }
    var selectedWidth by remember { mutableFloatStateOf(6f) }
    var isSubmittingGuess by remember(roomId) { mutableStateOf(false) }
    var guessInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var failure by remember(roomId) { mutableStateOf<String?>(null) }
    var reload by remember(roomId) { mutableStateOf(0) }
    var writeRevision by remember(roomId) { mutableStateOf(0) }
    var countdownDeadline by remember(roomId) { mutableStateOf(0L) }
    var secondsLeft by remember(roomId) { mutableStateOf(0L) }

    fun accept(state: DrawGuessBoardStateDto) {
        if (boardState?.roundId != state.roundId) guessInput = ""
        boardState = state
        failure = null
        val remaining = if (state.status == "drawing") validDrawGuessRemainingMillis(state.endsAt, state.serverTime) else 0L
        countdownDeadline = SystemClock.elapsedRealtime() + remaining
        secondsLeft = (remaining + 999L) / 1000L
    }

    val activeStrokePoints = remember { mutableStateListOf<DrawPointDto>() }
    fun trackBoardWrite(block: suspend () -> Unit) {
        if (returningToChat) return
        pendingBoardWrites++
        writeRevision++
        scope.launch {
            try { block() } finally { pendingBoardWrites-- }
        }
    }

    fun loadBoards() {
        scope.launch {
            chatRepository.getDrawGuessBoards(roomId).collect { res ->
                if (res !is Resource.Loading) isLoading = false
                when (res) {
                    is Resource.Success -> { boards = res.data; failure = null }
                    is Resource.Error -> failure = res.message ?: "画板列表暂不可用"
                    else -> Unit
                }
            }
        }
    }

    LaunchedEffect(roomId, activeBoardId, reload) {
        val bid = activeBoardId
        if (bid == null) {
            loadBoards()
        } else {
            while (activeBoardId == bid) {
                val revision = writeRevision
                if (!isBusy && pendingBoardWrites == 0 && !isSubmittingGuess) chatRepository.getDrawGuessState(roomId, bid).collect { res ->
                    if (activeBoardId != bid || isBusy || writeRevision != revision || isSubmittingGuess || returningToChat) return@collect
                    when (res) {
                        is Resource.Success -> {
                            val state = res.data
                            val saved = pendingResume
                            if (saved != null &&
                                (!matchesResumeGame(saved.gameId, state.boardId) ||
                                    (state.status == "drawing" && !(state.joined || state.isDrawer)))) {
                                pendingResume = null
                                failure = "这块画板已结束或不可进入，可回大厅查看。"
                                resumeUnavailable = true
                                return@collect
                            }
                            accept(state)
                            if (saved != null) {
                                guessInput = saved.safeDraft(state.roundId,
                                    state.status == "drawing" && state.joined && !state.myGuessed && !state.isDrawer)
                                pendingResume = null
                            }
                        }
                        is Resource.Error -> if (boardState == null) {
                            if (pendingResume != null && groupGameResumeDefinitelyUnavailable(res.code)) {
                                pendingResume = null
                                failure = "这块画板已结束或不可进入，可回大厅查看。"
                                resumeUnavailable = true
                            } else {
                                failure = res.message.ifBlank { "无法读取画板" }
                            }
                        }
                        else -> Unit
                    }
                }
                if (resumeUnavailable || (pendingResume != null && failure != null)) break
                delay(2_000)
            }
        }
    }
    LaunchedEffect(countdownDeadline) {
        while (true) {
            secondsLeft = matchSecondsRemaining(countdownDeadline, SystemClock.elapsedRealtime())
            if (secondsLeft == 0L) break
            delay(250)
        }
    }

    fun nextRound(st: DrawGuessBoardStateDto, role: String) {
        if (isBusy || pendingBoardWrites > 0 || returningToChat) return
        isBusy = true
        writeRevision++
        scope.launch {
            try {
                chatRepository.nextDrawGuessRound(roomId, st.boardId, st.roundId, role).collect { res ->
                    if (activeBoardId != st.boardId) return@collect
                    when (res) {
                        is Resource.Success -> accept(res.data)
                        is Resource.Error -> Toast.makeText(context, res.message ?: "开启下一轮失败", Toast.LENGTH_SHORT).show()
                        else -> Unit
                    }
                }
            } finally { isBusy = false }
        }
    }

    GlassBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .heightIn(max = 720.dp)
                .featheredVerticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(DeepTheme.extended.border)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            val st = boardState
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "你画我猜",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (st != null) {
                            if (st.isDrawer) "你的题目：【${st.answer ?: ""}】"
                            else "提示：${st.answerMask} (${st.answerLength}字)"
                        } else "创建画板或加入群友画作猜词",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (activeBoardId != null) {
                    Text(
                        text = "返回大厅",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isBusy && !isSubmittingGuess && pendingBoardWrites == 0 && !returningToChat) {
                                pendingResume = null
                                resumeUnavailable = false
                                failure = null
                                isLoading = true
                                activeBoardId = null
                                boardState = null
                                guessInput = ""
                                activeStrokePoints.clear()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (st != null && st.boardId.isNotBlank() && st.roundId.isNotBlank() &&
                st.status == "drawing" && (st.joined || st.isDrawer) && onReturnToChat != null) {
                val canReturn = !isBusy && !isSubmittingGuess && pendingBoardWrites == 0 &&
                    activeStrokePoints.isEmpty() && !returningToChat
                DeepButton("回到聊天", onClick = {
                    if (!returningToChat && !isBusy && !isSubmittingGuess &&
                        pendingBoardWrites == 0 && activeStrokePoints.isEmpty()) {
                        returningToChat = true
                        val point = GroupGameResumePoint(GroupGameResumeKind.DrawGuess, st.boardId, st.roundId,
                            if (!st.isDrawer && !st.myGuessed) guessInput else "")
                        scope.launch { sheetState.hide(); onReturnToChat(point) }
                    }
                }, enabled = canReturn, isPrimary = false, height = 44.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text("保留在当前画板，回聊后可以继续。", color = DeepTheme.extended.textSecondary, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (activeBoardId != null && st == null) {
                Text(failure ?: "正在读取画板…", fontSize = 13.sp)
                if (failure != null && !resumeUnavailable) DeepButton("重试", { failure = null; reload++ }, isPrimary = false)
            } else if (activeBoardId == null) {
                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                        GlassWaitingMark(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    // 开新画板主题
                    Text("开新画板主题", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(null to "随机", "everyday" to "日常", "nature" to "自然", "adventure" to "探险").forEach { (key, label) ->
                            val selected = selectedCategory == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else DeepTheme.extended.surfaceElevated)
                                    .clickable { selectedCategory = key }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    DeepButton(
                        text = "创建画板并当画手",
                        isLoading = isBusy,
                        onClick = {
                            scope.launch {
                                isBusy = true
                                chatRepository.createDrawGuessBoard(roomId, category = selectedCategory).collect { res ->
                                    if (res !is Resource.Loading) isBusy = false
                                    when (res) {
                                        is Resource.Success -> {
                                            accept(res.data)
                                            activeBoardId = res.data.boardId
                                        }
                                        is Resource.Error -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                        else -> Unit
                                    }
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("群内画板列表 (${boards.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (failure != null) {
                        Text(failure.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        DeepButton("重试列表", { failure = null; isLoading = true; reload++ }, isPrimary = false)
                    } else if (boards.isEmpty()) {
                        Text("暂无画板，快开一个当画手吧", fontSize = 12.sp, color = DeepTheme.extended.textTertiary)
                    } else {
                        boards.forEach { b ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DeepTheme.extended.surfaceElevated)
                                    .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(12.dp))
                                    .clickable {
                                        scope.launch {
                                            chatRepository.joinDrawGuessBoard(roomId, b.boardId).collect { res ->
                                                if (res is Resource.Success) {
                                                    accept(res.data)
                                                    activeBoardId = b.boardId
                                                } else if (res is Resource.Error) {
                                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("画手：${b.drawerName}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${b.participantCount} 人参与", fontSize = 11.sp, color = DeepTheme.extended.textTertiary)
                                }
                                Text(
                                    text = if (b.status == "drawing") "绘画中 · 进入" else "已结束 · 查看",
                                    fontSize = 12.sp,
                                    color = if (b.status == "drawing") MaterialTheme.colorScheme.primary else DeepTheme.extended.textTertiary
                                )
                            }
                        }
                    }
                }
            } else if (st != null) {
                // 画布区域（统一白色画布底）
                val canDraw = st.isDrawer && st.status == "drawing"
                val label = if (st.status == "drawing") {
                    if (secondsLeft > 0) "第 ${st.roundNo} 轮 · 剩余 ${secondsLeft / 60}:${(secondsLeft % 60).toString().padStart(2, '0')}"
                    else "正在确认本轮状态…"
                } else {
                    when (st.endedReason) {
                        "timeout" -> "时间到"
                        "all_guessed" -> "全员猜中"
                        else -> "本轮已结束"
                    } + (st.winnerName?.let { " · 首位猜中：$it" } ?: "")
                }
                Text(label, color = DeepTheme.extended.textSecondary, fontSize = 12.sp)
                if (st.status != "drawing") st.answer?.takeIf { it.isNotBlank() }?.let {
                    Text("答案：$it", fontWeight = FontWeight.SemiBold)
                }
                if (st.hint.isNotBlank() && !st.isDrawer) Text("画手提示：${st.hint}", fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.25f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.dp, DeepTheme.extended.border, RoundedCornerShape(16.dp))
                        .pointerInput(canDraw, st.roundId, st.canvasVersion, selectedColor, selectedWidth) {
                            if (!canDraw) return@pointerInput
                            detectDragGestures(
                                onDragStart = { offset ->
                                    activeStrokePoints.clear()
                                    activeStrokePoints.add(
                                        DrawPointDto(
                                            x = (offset.x / size.width).coerceIn(0f, 1f),
                                            y = (offset.y / size.height).coerceIn(0f, 1f)
                                        )
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (activeStrokePoints.size < 120) {
                                        val pt = DrawPointDto(
                                            x = (change.position.x / size.width).coerceIn(0f, 1f),
                                            y = (change.position.y / size.height).coerceIn(0f, 1f)
                                        )
                                        activeStrokePoints.add(pt)
                                    }
                                },
                                onDragEnd = {
                                    val pts = activeStrokePoints.toList()
                                    activeStrokePoints.clear()
                                    if (pts.isNotEmpty()) {
                                        trackBoardWrite {
                                            chatRepository.sendDrawGuessStroke(
                                                roomId = roomId,
                                                boardId = st.boardId,
                                                roundId = st.roundId,
                                                canvasVersion = st.canvasVersion,
                                                color = selectedColor,
                                                width = selectedWidth,
                                                points = pts
                                            ).collect { res ->
                                                if (res is Resource.Success) accept(res.data)
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    activeStrokePoints.clear()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // 渲染服务端已落库笔触
                        st.strokes.forEach { stroke ->
                            if (stroke.points.isNotEmpty()) {
                                val path = Path().apply {
                                    val first = stroke.points.first()
                                    moveTo(first.x * size.width, first.y * size.height)
                                    for (i in 1 until stroke.points.size) {
                                        val p = stroke.points[i]
                                        lineTo(p.x * size.width, p.y * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = parseHexColor(stroke.color),
                                    style = Stroke(
                                        width = stroke.width,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                        // 渲染当前正在绘制的笔触
                        if (activeStrokePoints.isNotEmpty()) {
                            val path = Path().apply {
                                val first = activeStrokePoints.first()
                                moveTo(first.x * size.width, first.y * size.height)
                                for (i in 1 until activeStrokePoints.size) {
                                    val p = activeStrokePoints[i]
                                    lineTo(p.x * size.width, p.y * size.height)
                                }
                            }
                            drawPath(
                                path = path,
                                color = parseHexColor(selectedColor),
                                style = Stroke(
                                    width = selectedWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 画手工具条
                if (canDraw) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DRAW_PALETTE.forEach { hex ->
                                val isChosen = selectedColor == hex
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(hex))
                                        .border(
                                            width = if (isChosen) 2.5.dp else 1.dp,
                                            color = if (isChosen) MaterialTheme.colorScheme.primary else Color.LightGray,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColor = hex }
                                )
                            }
                        }
                        Row {
                            if (st.canRevealHint) {
                                GlassIconButton(onClick = {
                                    trackBoardWrite {
                                        chatRepository.revealDrawGuessHint(roomId, st.boardId, st.roundId).collect {
                                            if (it is Resource.Success) accept(it.data)
                                        }
                                    }
                                }) {
                                    Icon(Icons.Outlined.Lightbulb, contentDescription = "提示", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            GlassIconButton(onClick = {
                                trackBoardWrite {
                                    chatRepository.undoDrawGuessBoard(roomId, st.boardId, st.roundId, st.canvasVersion).collect {
                                        if (it is Resource.Success) accept(it.data)
                                    }
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "撤销")
                            }
                            GlassIconButton(onClick = {
                                trackBoardWrite {
                                    chatRepository.clearDrawGuessBoard(roomId, st.boardId, st.roundId, st.canvasVersion).collect {
                                        if (it is Resource.Success) accept(it.data)
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "清空")
                            }
                        }
                    }
                } else if (st.status == "drawing" && !st.myGuessed) {
                    // 猜词区
                    val editor = rememberGameEditorVisibility()
                    Row(
                        modifier = Modifier.fillMaxWidth().then(editor.row),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = guessInput,
                            onValueChange = { guessInput = it },
                            placeholder = { Text("输入你的猜测答案…", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).then(editor.field)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        if (st.canRequestHint) {
                            GlassIconButton(onClick = {
                                trackBoardWrite {
                                    chatRepository.requestDrawGuessHint(roomId, st.boardId, st.roundId).collect {
                                        if (it is Resource.Success) {
                                            accept(it.data)
                                            Toast.makeText(context, "已向画手请求提示", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.Lightbulb, contentDescription = "求提示")
                            }
                        }
                        GlassIconButton(
                            enabled = !isSubmittingGuess && guessInput.isNotBlank(),
                            clickPulse = false,
                            onClick = {
                                val text = guessInput.trim()
                                if (isSubmittingGuess || returningToChat || text.isEmpty()) return@GlassIconButton
                                isSubmittingGuess = true
                                writeRevision++
                                val previouslyGuessed = st.myGuessed
                                scope.launch {
                                    try {
                                        chatRepository.submitDrawGuess(roomId, st.boardId, st.roundId, text).collect { res ->
                                            if (res is Resource.Success) {
                                                guessInput = ""
                                                accept(res.data)
                                                if (!previouslyGuessed && res.data.myGuessed) {
                                                    resultHaptic.givePulse(Pulse.Confirm)
                                                    Toast.makeText(context, "恭喜你猜中了！🎉", Toast.LENGTH_SHORT).show()
                                                }
                                            } else if (res is Resource.Error) {
                                                resultHaptic.givePulse(Pulse.Reject)
                                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } finally {
                                        isSubmittingGuess = false
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "猜词",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                // 猜词记录与状态
                if (st.guesses.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassBox(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("猜词记录", fontSize = 11.sp, color = DeepTheme.extended.textTertiary)
                            Spacer(modifier = Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(st.guesses.takeLast(10).reversed()) { g ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (g.correct) Color(0xFF10B981).copy(alpha = 0.14f)
                                                else DeepTheme.extended.surfaceElevated
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (g.correct) "${g.name} 猜中了!" else "${g.name}: ${g.text}",
                                            fontSize = 11.sp,
                                            color = if (g.correct) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (st.status != "drawing") {
                    Spacer(Modifier.height(10.dp))
                    if (st.scores.isNotEmpty()) {
                        Text("积分榜", fontWeight = FontWeight.SemiBold)
                        st.scores.take(5).forEachIndexed { index, score ->
                            Text("${index + 1}. ${score.name} · ${score.score} 分", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    DeepButton(
                        text = if (st.isDrawer) "继续画" else "换我画",
                        onClick = { nextRound(st, "drawer") },
                        enabled = !isBusy, height = 40.dp,
                    )
                    if (!st.isDrawer) DeepButton(
                        text = "继续猜（保留画手）",
                        onClick = { nextRound(st, "guesser") },
                        enabled = !isBusy, height = 40.dp, isPrimary = false,
                    )
                }
                if (st.canEnd && st.status == "drawing") {
                    Spacer(modifier = Modifier.height(10.dp))
                    DeepButton(
                        text = "结束本轮绘画",
                        isPrimary = false,
                        height = 40.dp,
                        onClick = {
                            trackBoardWrite {
                                chatRepository.endDrawGuessBoard(roomId, st.boardId, st.roundId).collect { res ->
                                    if (res is Resource.Success) accept(res.data)
                                }
                            }
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
