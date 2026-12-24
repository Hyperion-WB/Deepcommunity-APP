package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.common.Pulse
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import android.widget.Toast
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.theme.LocalExtendedColors
import top.deepcommunity.app.data.model.IdiomChainStateDto
import top.deepcommunity.app.data.model.IdiomSubmission
import top.deepcommunity.app.data.model.IdiomVerifyRequest
import top.deepcommunity.app.data.model.idiomAnswerFor
import top.deepcommunity.app.data.repository.ChatRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdiomChainBottomSheet(
    roomId: String,
    chatRepository: ChatRepository,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val resultHaptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val extColors = LocalExtendedColors.current

    var chainState by remember(roomId) { mutableStateOf<IdiomChainStateDto?>(null) }
    var isLoading by remember(roomId) { mutableStateOf(true) }
    var inputWord by remember(roomId) { mutableStateOf("") }
    var isSubmitting by remember(roomId) { mutableStateOf(false) }
    var verifying by remember(roomId) { mutableStateOf(false) }
    var cooldown by remember(roomId) { mutableStateOf<IdiomCooldown?>(null) }
    var verificationHint by remember(roomId) { mutableStateOf<String?>(null) }
    var needsReconcile by remember(roomId) { mutableStateOf(false) }

    var loadError by remember(roomId) { mutableStateOf<String?>(null) }
    var refreshGeneration by remember(roomId) { mutableStateOf(0) }
    fun loadState() { refreshGeneration++ }

    // Suspend ordinary polling while a local mutation is in flight: its
    // delayed snapshot must not restore an old cooldown after verification.
    LaunchedEffect(roomId, refreshGeneration, isSubmitting, verifying) {
        if (isSubmitting || verifying) return@LaunchedEffect
        while (true) {
            chatRepository.getIdiomChainState(roomId).collect { res ->
                if (isSubmitting || verifying) return@collect
                if (res !is Resource.Loading) isLoading = false
                when (res) {
                    is Resource.Success -> {
                        chainState = res.data
                        loadError = null
                        needsReconcile = false
                        val previous = cooldown
                        cooldown = if (res.data.active) applyIdiomFairPlay(
                            previous, res.data.gameId, res.data.fairPlay,
                            SystemClock.elapsedRealtime()
                        ) else null
                        if (cooldown == null || previous?.gameId != cooldown?.gameId ||
                            (cooldown?.challengeId != null && previous?.challengeId != cooldown?.challengeId)) {
                            verificationHint = null
                        }
                    }
                    is Resource.Error -> {
                        if (chainState == null || needsReconcile) loadError = res.message
                    }
                    else -> Unit
                }
            }
            if (chainState == null) break
            delay(4_000)
        }
    }

    LaunchedEffect(roomId, cooldown?.gameId, cooldown?.deadlineMs) {
        val guard = cooldown ?: return@LaunchedEffect
        delay(guard.remainingMs(SystemClock.elapsedRealtime()) + 20L)
        if (cooldown?.gameId == guard.gameId && cooldown?.deadlineMs == guard.deadlineMs &&
            cooldown?.active(SystemClock.elapsedRealtime()) == false) {
            cooldown = null
            verificationHint = null
            loadState()
        }
    }

    fun verifyChallenge(challengeId: String, value: String) {
        val guard = cooldown ?: return
        val answer = normalizeIdiomChallengeAnswer(value)
        if (verifying || isSubmitting || answer.length != 5 ||
            guard.validChallenge(SystemClock.elapsedRealtime()) != challengeId ||
            chainState?.gameId != guard.gameId) return
        verifying = true
        verificationHint = null
        scope.launch {
            try {
                chatRepository.verifyIdiomChallenge(roomId, IdiomVerifyRequest(guard.gameId, challengeId, answer)).collect { result ->
                    if (chainState?.gameId != guard.gameId || cooldown?.challengeId != challengeId) return@collect
                    when (result) {
                        is Resource.Success -> {
                            cooldown = applyIdiomVerified(
                                cooldown, guard.gameId, result.data.verified,
                                result.data.fairPlay, SystemClock.elapsedRealtime()
                            )
                            if (result.data.verified) {
                                resultHaptic.givePulse(Pulse.Confirm)
                                Toast.makeText(context, "验证通过", Toast.LENGTH_SHORT).show()
                                verificationHint = null
                            } else {
                                verificationHint = "暂未通过，可以再次验证或等待冷却结束。"
                            }
                            loadState()
                        }
                        is Resource.Error -> {
                            verificationHint = "校验暂不可用，冷却结束后仍可继续。"
                            loadState()
                        }
                        Resource.Loading -> Unit
                    }
                }
            } finally {
                verifying = false
            }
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(extColors.border)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "成语接龙",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (chainState?.active == true) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                else extColors.surfaceElevated
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (chainState?.active == true) "进行中 · 第${chainState?.state?.round ?: 1}轮" else "未开始",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (chainState?.active == true) MaterialTheme.colorScheme.primary else extColors.textTertiary
                        )
                    }
                }

                if (chainState?.canManage == true && chainState?.active == true) {
                    Text(
                        text = "结束接龙",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                scope.launch {
                                    chatRepository.endIdiomChain(roomId).collect { res ->
                                        if (res is Resource.Success) {
                                            Toast.makeText(context, "接龙已结束", Toast.LENGTH_SHORT).show()
                                            loadState()
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            } else if (chainState == null && loadError != null) {
                Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error)
                DeepButton("重新加载", { isLoading = true; loadError = null; loadState() }, isPrimary = false)
            } else {
                val shownGameId = chainState?.gameId
                val state = chainState?.state
                if (chainState?.active == true && state != null) {
                    // 进行中的接龙卡片
                    GlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (state.currentSound.isNullOrBlank())
                                    "请接以「${state.currentChar}」开头的四字成语"
                                else "请接以「${state.currentChar}」或同音字开头的四字成语",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // 历史词汇横向浏览
                            if (state.used.isNotEmpty()) {
                                Text(
                                    text = "本局已使用 ${state.used.size} 个成语：",
                                    fontSize = 11.sp,
                                    color = extColors.textTertiary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(state.used.reversed()) { word ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(extColors.surfaceElevated)
                                                .border(0.8.dp, extColors.border, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(text = word, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 接龙输入提交行
                    val editorVisibility = rememberGameEditorVisibility()
                    Row(
                        modifier = Modifier.fillMaxWidth().then(editorVisibility.row),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputWord,
                            onValueChange = { inputWord = it.trim() },
                            placeholder = { Text("输入以「${state.currentChar}」开头的四字成语", fontSize = 13.sp, color = extColors.textTertiary) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).then(editorVisibility.field),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = extColors.border
                            )
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        GlassIconButton(
                            onClick = {
                                if (inputWord.isBlank() || isSubmitting || verifying || needsReconcile ||
                                    cooldown?.active(SystemClock.elapsedRealtime()) == true) return@GlassIconButton
                                val request = chainState?.idiomAnswerFor(inputWord, shownGameId, state.round)
                                if (request == null) {
                                    Toast.makeText(context, "接龙轮次已变化，请按新的提示作答", Toast.LENGTH_SHORT).show()
                                    loadState()
                                    return@GlassIconButton
                                }
                                isSubmitting = true
                                scope.launch {
                                    try {
                                        chatRepository.answerIdiomChain(roomId, request).collect { res ->
                                            when (res) {
                                                is IdiomSubmission.Accepted -> {
                                                    val answerRes = res.answer
                                                    val current = chainState
                                                    val acknowledged = answerRes.state
                                                    if (current != null && current.gameId == request.gameId &&
                                                        current.state?.round == request.round && acknowledged != null
                                                    ) chainState = current.copy(state = acknowledged)
                                                    if (answerRes.ok) {
                                                        resultHaptic.givePulse(Pulse.Confirm)
                                                        Toast.makeText(context, "接得漂亮！已记录", Toast.LENGTH_SHORT).show()
                                                        // Don't erase text the player edited while submitting.
                                                        if (inputWord.trim() == request.word) inputWord = ""
                                                    } else {
                                                        resultHaptic.givePulse(Pulse.Reject)
                                                        Toast.makeText(context, answerRes.reason ?: "接龙不合规则", Toast.LENGTH_SHORT).show()
                                                    }
                                                    loadState()
                                                }
                                                is IdiomSubmission.Rejected -> {
                                                    if (res.code == 429) {
                                                        cooldown = applyIdiomRetryAfter(
                                                            cooldown, request.gameId, res.retryAfterSeconds,
                                                            SystemClock.elapsedRealtime()
                                                        )
                                                        verificationHint = null
                                                        // A throttled submission is not a wrong answer;
                                                        // retain the draft and fetch any challenge promptly.
                                                        loadState()
                                                    } else if (res.uncertain) {
                                                        needsReconcile = true
                                                        loadState()
                                                        Toast.makeText(context, "提交结果待确认，正在核对本局进度", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                        if (res.code == 409) loadState()
                                                    }
                                                }
                                                IdiomSubmission.Loading -> Unit
                                            }
                                        }
                                    } finally {
                                        isSubmitting = false
                                    }
                                }
                            },
                            enabled = !isSubmitting && !verifying && !needsReconcile &&
                                cooldown?.active(SystemClock.elapsedRealtime()) != true && inputWord.isNotBlank(),
                            clickPulse = false,
                        ) {
                            if (isSubmitting) {
                                GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = if (cooldown?.active(SystemClock.elapsedRealtime()) == true) "接龙冷却中" else "发送接龙",
                                    tint = if (inputWord.isNotBlank() && !verifying && !needsReconcile &&
                                        cooldown?.active(SystemClock.elapsedRealtime()) != true
                                    ) MaterialTheme.colorScheme.primary else extColors.textTertiary
                                )
                            }
                        }
                    }
                    cooldown?.takeIf { it.active(SystemClock.elapsedRealtime()) }?.let { guard ->
                        Spacer(modifier = Modifier.height(12.dp))
                        IdiomFairPlayPanel(
                            roomId = roomId,
                            cooldown = guard,
                            chatRepository = chatRepository,
                            verifying = verifying,
                            verificationHint = verificationHint,
                            onVerify = { id, answer -> verifyChallenge(id, answer) }
                        )
                    }
                    if (needsReconcile) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "上一次提交结果待确认。核对完成前先保留答案，请勿重复提交。",
                            fontSize = 12.sp,
                            color = extColors.textSecondary
                        )
                        if (loadError != null) DeepButton(
                            text = "重新核对",
                            onClick = { loadState() },
                            isPrimary = false,
                            height = 40.dp
                        )
                    }
                } else {
                    // 未开始接龙
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "龙",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "当前没有进行中的接龙游戏",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "点击下方按钮即可一键在群内开启成语对决",
                            fontSize = 12.sp,
                            color = extColors.textSecondary
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        DeepButton(
                            text = "立即开局",
                            onClick = {
                                scope.launch {
                                    chatRepository.startIdiomChain(roomId).collect { res ->
                                        if (res is Resource.Success) {
                                            Toast.makeText(context, "成语接龙已开局！", Toast.LENGTH_SHORT).show()
                                            loadState()
                                        } else if (res is Resource.Error) {
                                            Toast.makeText(context, res.message ?: "开局失败", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.width(160.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
