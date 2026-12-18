package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.common.Pulse
import androidx.compose.ui.platform.LocalHapticFeedback
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import android.os.SystemClock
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.theme.LocalExtendedColors
import top.deepcommunity.app.data.model.FeihuaStateDto
import top.deepcommunity.app.data.repository.ChatRepository

/**
 * 群内飞花令互动弹窗
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FeihuaBottomSheet(
    roomId: String,
    chatRepository: ChatRepository,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val resultHaptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val extColors = LocalExtendedColors.current

    var feihuaState by remember { mutableStateOf<FeihuaStateDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadIssue by remember { mutableStateOf(false) }
    var deadlineMs by remember { mutableLongStateOf(0L) }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var inputVerse by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var selectedFlag by remember { mutableStateOf("") }
    var selectedMinutes by remember { mutableIntStateOf(10) }

    fun loadState() {
        scope.launch {
            isLoading = feihuaState == null
            loadIssue = false
            chatRepository.getFeihuaState(roomId).collect { res ->
                when (res) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> {
                        feihuaState = res.data
                        secondsLeft = res.data.remainingSeconds.coerceIn(0, 86_400)
                        deadlineMs = if (res.data.active && secondsLeft > 0) {
                            SystemClock.elapsedRealtime() + secondsLeft * 1_000L
                        } else 0L
                        if (selectedMinutes !in res.data.presets && res.data.presets.isNotEmpty()) {
                            selectedMinutes = res.data.presets.first()
                        }
                        isLoading = false
                    }
                    is Resource.Error -> {
                        isLoading = false
                        loadIssue = true
                    }
                }
            }
        }
    }

    LaunchedEffect(roomId) { loadState() }
    LaunchedEffect(deadlineMs) {
        val deadline = deadlineMs
        if (deadline == 0L) return@LaunchedEffect
        while (true) {
            val remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            secondsLeft = ((remaining + 999L) / 1_000L).toInt()
            if (remaining == 0L) {
                loadState()
                break
            }
            delay((remaining % 1_000L).takeIf { it > 0L } ?: 1_000L)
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
            // 顶部拖拽条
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

            // 标题栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "诗词飞花令",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "对出含令字的诗句，答对可得群经验",
                        fontSize = 12.sp,
                        color = extColors.textTertiary
                    )
                }

                if (feihuaState?.active == true && feihuaState?.canManage == true) {
                    Text(
                        text = "结束本局",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                scope.launch {
                                    chatRepository.endFeihua(roomId).collect { res ->
                                        if (res is Resource.Success) {
                                            Toast.makeText(context, "飞花令已结束", Toast.LENGTH_SHORT).show()
                                            loadState()
                                        } else if (res is Resource.Error) {
                                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (loadIssue) GroupGameLoadIssue("飞花令状态没加载出来", ::loadState)
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassWaitingMark(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                }
            } else if (feihuaState != null) {
                val state = feihuaState
                if (state?.active == true && state.state != null) {
                    val detail = state.state
                    val remainMin = secondsLeft / 60
                    val remainSec = secondsLeft % 60

                    // 当前令字展示卡
                    GlassBox(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = detail.flag.ifBlank { "诗" },
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "当前令字「${detail.flag}」",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (detail.flagMode == "strict") "诗库 ${detail.libraryCount} 句可答" else "自由模式（含令字即可）",
                                            fontSize = 11.sp,
                                            color = extColors.textSecondary
                                        )
                                    }
                                }

                                Text(
                                    text = String.format(java.util.Locale.getDefault(), "%02d:%02d", remainMin, remainSec),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = extColors.textSecondary
                                )
                            }

                            if (detail.used.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "已对出诗句 (${detail.used.size})",
                                    fontSize = 11.sp,
                                    color = extColors.textTertiary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(detail.used.takeLast(12).reversed()) { verse ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(extColors.surfaceElevated)
                                                .border(0.6.dp, extColors.border, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = verse,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 提交诗句输入框
                    val editorVisibility = rememberGameEditorVisibility()
                    Row(
                        modifier = Modifier.fillMaxWidth().then(editorVisibility.row),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputVerse,
                            onValueChange = { inputVerse = it },
                            modifier = Modifier.weight(1f).then(editorVisibility.field),
                            placeholder = { Text("输入含「${detail.flag}」的诗句…", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = extColors.border
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        GlassIconButton(
                            enabled = !isSubmitting && secondsLeft > 0 && inputVerse.isNotBlank(),
                            clickPulse = false,
                            onClick = {
                                val verse = inputVerse.trim()
                                scope.launch {
                                    isSubmitting = true
                                    chatRepository.answerFeihua(roomId, verse, state.gameId).collect { res ->
                                        when (res) {
                                            is Resource.Loading -> Unit
                                            is Resource.Success -> {
                                                isSubmitting = false
                                                if (res.data.ok) {
                                                    resultHaptic.givePulse(Pulse.Confirm)
                                                    inputVerse = ""
                                                    val expHint = res.data.expGained?.takeIf { it > 0 }?.let { " (+$it 群经验)" } ?: ""
                                                    Toast.makeText(context, "对诗成功$expHint", Toast.LENGTH_SHORT).show()
                                                    loadState()
                                                } else {
                                                    resultHaptic.givePulse(Pulse.Reject)
                                                    Toast.makeText(context, res.data.reason ?: "未通过校验", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            is Resource.Error -> {
                                                isSubmitting = false
                                                resultHaptic.givePulse(Pulse.Reject)
                                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        ) {
                            if (isSubmitting) {
                                GlassWaitingMark(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "提交",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    // 未开局状态：选择令字与时长
                    GlassBox(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "选择令字（留空则随机）",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            val flagOptions = state?.flags?.take(12) ?: emptyList()
                            if (flagOptions.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    flagOptions.forEach { item ->
                                        val isSelected = selectedFlag == item.flag
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary
                                                    else extColors.surfaceElevated
                                                )
                                                .clickable {
                                                    selectedFlag = if (isSelected) "" else item.flag
                                                }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = item.flag,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            Text(
                                text = "对局时长",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val presets = state?.presets?.ifEmpty { listOf(5, 10, 15, 30) } ?: listOf(5, 10, 15, 30)
                                presets.forEach { min ->
                                    val isSelected = selectedMinutes == min
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else extColors.surfaceElevated
                                            )
                                            .clickable { selectedMinutes = min }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "${min}分钟",
                                            fontSize = 12.sp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            DeepButton(
                                text = "开启新一局飞花令",
                                isLoading = isSubmitting,
                                onClick = {
                                    scope.launch {
                                        isSubmitting = true
                                        chatRepository.startFeihua(
                                            roomId = roomId,
                                            flag = selectedFlag.ifBlank { null },
                                            durationMinutes = selectedMinutes
                                        ).collect { res ->
                                            when (res) {
                                                is Resource.Loading -> Unit
                                                is Resource.Success -> {
                                                    isSubmitting = false
                                                    Toast.makeText(context, "飞花令已开局", Toast.LENGTH_SHORT).show()
                                                    loadState()
                                                }
                                                is Resource.Error -> {
                                                    isSubmitting = false
                                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
