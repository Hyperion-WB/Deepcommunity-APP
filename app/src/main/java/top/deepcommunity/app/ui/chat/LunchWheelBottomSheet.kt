package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.LunchSpinResponse
import top.deepcommunity.app.data.model.LunchWheelStateDto
import top.deepcommunity.app.data.repository.ChatRepository

/**
 * 群内原生午餐转盘（今天吃什么）弹窗
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LunchWheelBottomSheet(
    roomId: String,
    chatRepository: ChatRepository,
    onSendResultToGroup: (String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var wheelState by remember { mutableStateOf<LunchWheelStateDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadIssue by remember { mutableStateOf(false) }
    var isSpinning by remember { mutableStateOf(false) }
    var spinResult by remember { mutableStateOf<LunchSpinResponse?>(null) }
    var newDishInput by remember { mutableStateOf("") }
    var isAddingDish by remember { mutableStateOf(false) }
    val wheelRotation = remember { Animatable(0f) }

    fun loadWheel() {
        scope.launch {
            isLoading = wheelState == null
            loadIssue = false
            chatRepository.getLunchWheel(roomId).collect { res ->
                when (res) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> { wheelState = res.data; isLoading = false }
                    is Resource.Error -> { isLoading = false; loadIssue = true }
                }
            }
        }
    }

    LaunchedEffect(roomId) {
        loadWheel()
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

            val groupPool = wheelState?.group
            Text(
                text = "今天吃什么 · 午餐转盘",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (groupPool != null) {
                    "本群菜盘共 ${groupPool.dishes.size} 道菜 · 今日剩余 ${groupPool.spinLeft} 次"
                } else if (loadIssue) "暂时无法读取群菜盘" else "正在加载群菜盘…",
                fontSize = 12.sp,
                color = DeepTheme.extended.textTertiary
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (loadIssue) GroupGameLoadIssue("群菜盘没加载出来", ::loadWheel)
            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    GlassWaitingMark(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                }
            } else if (wheelState != null) {
                // 转盘可视区
                val dishCount = groupPool?.dishes?.size?.coerceAtLeast(1) ?: 6
                val sliceColors = remember {
                    listOf(
                        Color(0xFF1F2937), Color(0xFF374151), Color(0xFF4B5563),
                        Color(0xFF6B7280), Color(0xFF9CA3AF), Color(0xFFD1D5DB)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                        Canvas(
                            modifier = Modifier
                                .size(154.dp)
                                .rotate(wheelRotation.value)
                        ) {
                            val sweep = 360f / dishCount
                            for (i in 0 until dishCount) {
                                drawArc(
                                    color = sliceColors[i % sliceColors.size],
                                    startAngle = i * sweep - 90f,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width, size.height)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background)
                                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = spinResult?.dish?.take(2) ?: "开转",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                spinResult?.let { result ->
                    GlassBox(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "🍽️ 今日推荐：${result.dish}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (result.intro.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(result.intro, fontSize = 12.sp, color = DeepTheme.extended.textSecondary)
                            }
                            if (result.message.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("“${result.message}”", fontSize = 11.sp, color = DeepTheme.extended.textTertiary)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            DeepButton(
                                text = "分享结果到群聊",
                                height = 38.dp,
                                isPrimary = false,
                                onClick = {
                                    onSendResultToGroup("🍽️ 我转了群午餐转盘，今天吃【${result.dish}】！${result.message}")
                                    onDismissRequest()
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                DeepButton(
                    text = if (isSpinning) "转盘旋转中…" else "转动午餐转盘",
                    isLoading = isSpinning,
                    enabled = !isSpinning && (groupPool?.dishes?.isNotEmpty() == true),
                    onClick = {
                        ThemeManager.hapticIfEnabled(haptic)
                        scope.launch {
                            isSpinning = true
                            chatRepository.spinLunchWheel(roomId).collect { res ->
                                when (res) {
                                    is Resource.Loading -> Unit
                                    is Resource.Success -> {
                                        val r = res.data
                                        val count = r.options.size.coerceAtLeast(1)
                                        val slice = 360f / count
                                        val targetAngle = wheelRotation.value + 1080f + (360f - r.index * slice - slice / 2f)
                                        wheelRotation.animateTo(
                                            targetValue = targetAngle,
                                            animationSpec = tween(durationMillis = 1600, easing = FastOutSlowInEasing)
                                        )
                                        isSpinning = false
                                        spinResult = r
                                        loadWheel()
                                    }
                                    is Resource.Error -> {
                                        isSpinning = false
                                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 本群菜盘管理
                if (groupPool != null) {
                    Text(
                        text = if (groupPool.status == "frozen") "今日菜盘已冻结" else "本群菜盘 (${groupPool.dishes.size}/${groupPool.cap})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (groupPool.status != "frozen") {
                        val editorVisibility = rememberGameEditorVisibility()
                        Row(
                            modifier = Modifier.fillMaxWidth().then(editorVisibility.row),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newDishInput,
                                onValueChange = { newDishInput = it },
                                placeholder = { Text("输入你想加的菜名…", fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).then(editorVisibility.field)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            GlassIconButton(
                                enabled = !isAddingDish && newDishInput.trim().length >= 2,
                                onClick = {
                                    val name = newDishInput.trim()
                                    scope.launch {
                                        isAddingDish = true
                                        chatRepository.addLunchDish(roomId, name).collect { res ->
                                            if (res !is Resource.Loading) isAddingDish = false
                                            if (res is Resource.Success) {
                                                newDishInput = ""
                                                loadWheel()
                                            } else if (res is Resource.Error) {
                                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "加菜",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        groupPool.dishes.forEach { dish ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DeepTheme.extended.surfaceElevated)
                                    .border(0.6.dp, DeepTheme.extended.border, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(dish.name, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                if (dish.mine && groupPool.status != "frozen") {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "移除",
                                        tint = DeepTheme.extended.textTertiary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable {
                                                scope.launch {
                                                    chatRepository.removeLunchDish(roomId, dish.id).collect { res ->
                                                        if (res is Resource.Success) loadWheel()
                                                    }
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
