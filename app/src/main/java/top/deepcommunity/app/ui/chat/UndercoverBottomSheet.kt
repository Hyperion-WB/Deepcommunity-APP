package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.common.Pulse
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import top.deepcommunity.app.data.model.UndercoverActionRequest
import top.deepcommunity.app.data.model.UndercoverStateDto
import top.deepcommunity.app.data.repository.ChatRepository

/**
 * 群内原生「谁是卧底」游戏弹窗
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UndercoverBottomSheet(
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

    var gameState by remember { mutableStateOf<UndercoverStateDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isActing by remember { mutableStateOf(false) }
    var wordHidden by remember { mutableStateOf(false) }
    var speechInput by remember { mutableStateOf("") }
    var pendingResume by remember(roomId) {
        mutableStateOf(resumePoint?.takeIf { it.kind == GroupGameResumeKind.Undercover && it.gameId.isNotBlank() })
    }
    var activeGameId by remember(roomId) { mutableStateOf(pendingResume?.gameId) }
    var resumeUnavailable by remember(roomId) { mutableStateOf(false) }
    var returningToChat by remember(roomId) { mutableStateOf(false) }
    var showHistory by remember(roomId) { mutableStateOf(false) }
    var loadError by remember(roomId) { mutableStateOf<String?>(null) }
    var readAttempt by remember(roomId) { mutableStateOf(0) }
    var writeRevision by remember(roomId) { mutableStateOf(0) }

    suspend fun refreshState() {
        val requestedId = activeGameId
        val revision = writeRevision
        chatRepository.getUndercoverState(roomId, requestedId).collect { res ->
            if (activeGameId != requestedId || revision != writeRevision || isActing) return@collect
            if (res !is Resource.Loading) isLoading = false
            when (res) {
                is Resource.Success -> {
                    val state = res.data
                    pendingResume?.let { saved ->
                        if (!matchesResumeGame(saved.gameId, state.id) ||
                            (state.phase != "finished" && (!state.joined || !state.phase.isUndercoverResumablePhase()))) {
                            pendingResume = null
                            resumeUnavailable = true
                            loadError = "这局已结束或暂时无法加入，可回大厅查看。"
                            return@collect
                        }
                        speechInput = saved.safeDraft(state.resumeRoundKey(), state.canSpeak && state.joined)
                        pendingResume = null
                    }
                    gameState = state
                    loadError = null
                    if (state.id != null) activeGameId = state.id
                }
                is Resource.Error -> if (gameState == null) {
                    if (pendingResume != null && groupGameResumeDefinitelyUnavailable(res.code)) {
                        pendingResume = null
                        resumeUnavailable = true
                        loadError = "这局已结束或暂时无法加入，可回大厅查看。"
                    } else {
                        loadError = res.message.ifBlank { "对局暂不可用" }
                    }
                }
                else -> Unit
            }
        }
    }

    fun sendAction(request: UndercoverActionRequest, onDone: (() -> Unit)? = null) {
        if (isActing || returningToChat) return
        isActing = true
        writeRevision++
        scope.launch {
            chatRepository.undercoverAction(roomId, request).collect { res ->
                if (res !is Resource.Loading) isActing = false
                when (res) {
                    is Resource.Success -> {
                        gameState = res.data
                        if (res.data.id != null) activeGameId = res.data.id
                        if (request.action == "vote") resultHaptic.givePulse(Pulse.Confirm)
                        onDone?.invoke()
                    }
                    is Resource.Error -> {
                        if (request.action == "vote") resultHaptic.givePulse(Pulse.Reject)
                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                    }
                    else -> Unit
                }
            }
        }
    }

    LaunchedEffect(roomId, activeGameId, readAttempt) {
        while (true) {
            if (!isActing && !returningToChat) refreshState()
            if (resumeUnavailable || (pendingResume != null && loadError != null)) break
            delay(3_000)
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
                .heightIn(max = 680.dp)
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

            val st = gameState
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "谁是卧底",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val phaseLabel = when (st?.phase) {
                        "lobby" -> "等待玩家加入 (${st.players.size}/${st.maxPlayers})"
                        "speaking", "tie_speaking" -> "第 ${st.round} 轮 · 描述发言中"
                        "voting", "tie_voting" -> "第 ${st.round} 轮 · 投票指认中"
                        "finished" -> "对局已结束"
                        else -> "组局中（需至少 ${st?.minPlayers ?: 3} 人）"
                    }
                    Text(phaseLabel, fontSize = 12.sp, color = DeepTheme.extended.textTertiary)
                }

                if (st != null && st.phase !in setOf("idle", "finished") && st.canManage) {
                    Text(
                        text = "结束对局",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                sendAction(UndercoverActionRequest(action = "end", gameId = st.id))
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (st?.id != null && st.joined && st.phase.isUndercoverResumablePhase() && onReturnToChat != null) {
                DeepButton("回到聊天", onClick = {
                    if (!returningToChat && !isActing) {
                        returningToChat = true
                        val point = GroupGameResumePoint(GroupGameResumeKind.Undercover, st.id,
                            st.resumeRoundKey(), if (st.canSpeak) speechInput else "")
                        scope.launch { sheetState.hide(); onReturnToChat(point) }
                    }
                }, enabled = !isActing && !returningToChat, isPrimary = false, height = 44.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text("不退出对局，回聊后可以继续。", color = DeepTheme.extended.textSecondary, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(14.dp))

            if (st == null && loadError != null) {
                Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                DeepButton(if (resumeUnavailable) "返回大厅" else "重新加载对局", {
                    if (resumeUnavailable) {
                        resumeUnavailable = false
                        activeGameId = null
                    }
                    loadError = null
                    isLoading = true
                    readAttempt++
                }, isPrimary = false)
            } else if (isLoading || st == null) {
                Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    GlassWaitingMark(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                }
            } else {
                val playerMap = st.players.associateBy { it.id }

                if (!st.joined || st.phase in setOf("idle", "finished", "lobby")) {
                    UndercoverMobileMatch(roomId, chatRepository) { id ->
                        if (id != activeGameId && !isActing) {
                            gameState = null
                            isLoading = true
                            activeGameId = id
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    DeepButton(
                        text = if (showHistory) "收起今日战绩" else "查看今日战绩",
                        onClick = { showHistory = !showHistory },
                        height = 40.dp, isPrimary = false,
                    )
                    if (showHistory) UndercoverMobileHistory(roomId, chatRepository)
                    Spacer(modifier = Modifier.height(12.dp))
                }

                when (st.phase) {
                    "idle", "finished" -> {
                        if (st.phase == "finished") {
                            GlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    val winText = when (st.winner) {
                                        "civilians" -> "🎉 平民阵营获胜！"
                                        "undercover" -> "🕵️ 卧底阵营获胜！"
                                        else -> "本局已取消"
                                    }
                                    Text(winText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    st.reason?.let {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(it, fontSize = 12.sp, color = DeepTheme.extended.textSecondary)
                                    }
                                    st.solution?.let { sol ->
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "平民词：【${sol.civilian}】 · 卧底词：【${sol.undercoverWord}】",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        if (st.activeGames.isNotEmpty()) {
                            Text("当前群内进行中的房间", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(8.dp))
                            st.activeGames.forEach { session ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DeepTheme.extended.surfaceElevated)
                                        .clickable {
                                            if (!isActing && session.id != activeGameId) {
                                                gameState = null
                                                isLoading = true
                                                activeGameId = session.id
                                            }
                                        }
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("房主 ${session.host} · ${session.players} 人", fontSize = 13.sp)
                                    Text(
                                        text = if (session.joined) "回到房间" else "查看",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        DeepButton(
                            text = "创建新一局谁是卧底",
                            isLoading = isActing,
                            onClick = {
                                sendAction(UndercoverActionRequest(action = "create", mode = "free"))
                            }
                        )
                    }

                    "lobby" -> {
                        GlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "已加入玩家 (${st.players.size}/${st.maxPlayers})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    st.players.forEach { p ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(DeepTheme.extended.surfaceElevated)
                                                .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(p.name, fontSize = 12.sp)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!st.joined) {
                                        DeepButton(
                                            text = "加入本局",
                                            isLoading = isActing,
                                            onClick = { sendAction(UndercoverActionRequest(action = "join", gameId = st.id)) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        DeepButton(
                                            text = "离开房间",
                                            isPrimary = false,
                                            isLoading = isActing,
                                            onClick = { sendAction(UndercoverActionRequest(action = "leave", gameId = st.id)) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (st.canManage) {
                                        DeepButton(
                                            text = "开始发词",
                                            enabled = st.players.size >= st.minPlayers,
                                            isLoading = isActing,
                                            onClick = { sendAction(UndercoverActionRequest(action = "start", gameId = st.id)) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // 游戏进行中（发言 / 投票）
                        if (!st.myWord.isNullOrBlank()) {
                            GlassBox(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { wordHidden = !wordHidden }
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("我的词语（点击隐藏防偷看）", fontSize = 11.sp, color = DeepTheme.extended.textTertiary)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = if (wordHidden) "••••••" else st.myWord,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Icon(
                                        imageVector = if (wordHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = null,
                                        tint = DeepTheme.extended.textTertiary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // 发言输入框
                        if (st.canSpeak) {
                            val editor = rememberGameEditorVisibility()
                            Row(
                                modifier = Modifier.fillMaxWidth().then(editor.row),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = speechInput,
                                    onValueChange = { speechInput = it },
                                    placeholder = { Text("输入你的词语描述（勿直接写出原词）", fontSize = 12.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).then(editor.field)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                GlassIconButton(
                                    enabled = !isActing && speechInput.isNotBlank(),
                                    onClick = {
                                        val txt = speechInput.trim()
                                        sendAction(
                                            UndercoverActionRequest(
                                                action = "speak",
                                                gameId = st.id,
                                                round = st.round,
                                                turn = st.turn,
                                                text = txt
                                            )
                                        ) { speechInput = "" }
                                    },
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "发送描述",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }

                        // 投票环节
                        if (st.phase in setOf("voting", "tie_voting") && st.alive && st.myVote == null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("点击淘汰疑似卧底的玩家：", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                st.voteTargets.forEach { targetId ->
                                    val targetName = playerMap[targetId]?.name ?: "玩家"
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                            .border(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                            .clickable(enabled = !isActing) {
                                                sendAction(
                                                    UndercoverActionRequest(
                                                        action = "vote",
                                                        gameId = st.id,
                                                        round = st.round,
                                                        turn = st.turn,
                                                        target = targetId
                                                    )
                                                )
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text("投 $targetName", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        } else if (st.myVote != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "你已投票给：${playerMap[st.myVote]?.name ?: "玩家"}（等待其他玩家投票…）",
                                fontSize = 12.sp,
                                color = DeepTheme.extended.textSecondary
                            )
                        }

                        // 玩家状态与本轮发言
                        if (st.speeches.isNotEmpty()) {
                            Text("本轮描述发言", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            st.speeches.forEach { sp ->
                                val speakerName = playerMap[sp.id]?.name ?: "玩家"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(DeepTheme.extended.surfaceElevated)
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("$speakerName：", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(sp.text, fontSize = 12.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

private fun UndercoverStateDto.resumeRoundKey() = "$round:$phase:${turn.orEmpty()}"
