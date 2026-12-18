package top.deepcommunity.app.ui.chat

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.data.model.UndercoverHistoryGameDto
import top.deepcommunity.app.data.model.UndercoverMatchDto
import top.deepcommunity.app.data.model.UndercoverMatchRequest
import top.deepcommunity.app.data.model.UndercoverStateDto
import top.deepcommunity.app.data.repository.ChatRepository

internal fun matchSecondsRemaining(deadlineMs: Long, nowMs: Long): Long =
    ((deadlineMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L

internal fun matchSnapshotIsValid(snapshot: UndercoverMatchDto): Boolean {
    if (snapshot.min !in 2..10 || snapshot.target !in snapshot.min..10 ||
        snapshot.count !in 0..snapshot.target || snapshot.remainingSeconds < 0) return false
    return when (snapshot.phase) {
        "idle" -> !snapshot.joined
        "searching" -> snapshot.remainingSeconds <= 180 && !snapshot.roundId.isNullOrBlank()
        "retry" -> snapshot.remainingSeconds <= 10 && !snapshot.roundId.isNullOrBlank()
        "matched" -> snapshot.joined && !snapshot.gameId.isNullOrBlank() && !snapshot.roundId.isNullOrBlank()
        else -> false
    }
}

@Composable
internal fun UndercoverMobileMatch(
    roomId: String,
    repository: ChatRepository,
    onEnter: (String) -> Unit,
) {
    var snapshot by remember(roomId) { mutableStateOf<UndercoverMatchDto?>(null) }
    var deadline by remember(roomId) { mutableStateOf(0L) }
    var now by remember(roomId) { mutableStateOf(0L) }
    var error by remember(roomId) { mutableStateOf<String?>(null) }
    var unsupported by remember(roomId) { mutableStateOf(false) }
    var busy by remember(roomId) { mutableStateOf(false) }
    var attempt by remember(roomId) { mutableStateOf(0) }
    val mutex = remember(roomId) { Mutex() }
    val scope = rememberCoroutineScope()
    fun accept(state: UndercoverMatchDto) {
        if (!matchSnapshotIsValid(state)) {
            snapshot = null
            error = "匹配返回的状态无效"
            return
        }
        val received = SystemClock.elapsedRealtime()
        now = received
        snapshot = state
        deadline = received + 1000L * state.remainingSeconds.coerceAtLeast(0)
        error = null
    }
    fun act(action: String) {
        if (busy) return
        val roundId = snapshot?.roundId
        busy = true
        scope.launch {
            try {
                mutex.withLock {
                    repository.changeUndercoverMatch(roomId, UndercoverMatchRequest(action, roundId)).collect { res ->
                        when (res) {
                            is Resource.Success -> accept(res.data)
                            is Resource.Error -> error = res.message.ifBlank { "操作未完成，请重试" }
                            else -> Unit
                        }
                    }
                }
            } finally {
                busy = false
                // The poll remains active; let it reconcile the next transition.
            }
        }
    }
    LaunchedEffect(roomId, attempt) {
        while (true) {
            mutex.withLock {
                repository.getUndercoverMatch(roomId).collect { res ->
                    when (res) {
                        is Resource.Success -> accept(res.data)
                        is Resource.Error -> {
                            if (res.code == 404 || res.code == 405 || res.code == 501) {
                                unsupported = true
                                snapshot = null
                            } else if (snapshot == null) error = res.message.ifBlank { "暂时无法读取匹配" }
                        }
                        else -> Unit
                    }
                }
            }
            if (snapshot == null) break
            delay(if (snapshot?.phase == "retry" || matchSecondsRemaining(deadline, SystemClock.elapsedRealtime()) <= 5L && snapshot?.joined == true) 1_000 else if (snapshot?.joined == true) 2_000 else 5_000)
        }
    }
    LaunchedEffect(deadline) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            if (deadline <= now) break
            delay(250)
        }
    }

    if (unsupported) return
    val match = snapshot
    val seconds = matchSecondsRemaining(deadline, now)
    GlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("自动匹配", fontWeight = FontWeight.SemiBold)
            val detail = when (match?.phase) {
                "searching" -> if (seconds > 0) "${match.count}/${match.target} 人 · 剩余 ${seconds} 秒"
                    else "等待服务器确认本轮结果…"
                "retry" -> if (!match.joined) "本轮人数不足，正在等待下一轮"
                    else if (seconds == 0L) "正在确认下一轮…"
                    else if (match.confirmed) "已确认继续 · 剩余 ${seconds} 秒"
                    else "本轮人数不足 · ${seconds} 秒内选择是否继续"
                "matched" -> "已匹配 ${match.count} 人，可以进入对局"
                "idle" -> "${match.target} 人立即开局，计时结束至少 ${match.min} 人开局"
                else -> if (error == null) "正在检查匹配状态…" else "匹配暂不可用，仍可手动组局"
            }
            Text(detail, style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            when {
                match == null && error != null -> DeepButton("重试匹配状态", { error = null; attempt++ }, height = 40.dp, isPrimary = false)
                match == null -> Unit
                match.phase == "matched" -> match.gameId?.takeIf { it.isNotBlank() }?.let { id ->
                    DeepButton("进入游戏", { onEnter(id) }, height = 40.dp)
                }
                match.phase == "retry" && match.joined -> {
                    if (!match.confirmed) {
                        DeepButton("继续匹配", { act("continue") }, height = 40.dp, enabled = !busy && seconds > 0)
                    }
                    DeepButton("退出匹配", { act("leave") }, height = 40.dp, enabled = !busy, isPrimary = false)
                }
                match.phase == "retry" -> Unit
                match.joined -> DeepButton("退出匹配", { act("leave") }, height = 40.dp, enabled = !busy, isPrimary = false)
                match.phase == "idle" || match.phase == "searching" -> DeepButton("加入匹配", { act("join") }, height = 40.dp,
                    enabled = !busy && (match.phase == "idle" || seconds > 0))
            }
        }
    }
}

@Composable
internal fun UndercoverMobileHistory(roomId: String, repository: ChatRepository) {
    var page by remember(roomId) { mutableStateOf(0) }
    var hasMore by remember(roomId) { mutableStateOf(false) }
    var games by remember(roomId) { mutableStateOf<List<UndercoverHistoryGameDto>>(emptyList()) }
    var selected by remember(roomId) { mutableStateOf<UndercoverStateDto?>(null) }
    var busy by remember(roomId) { mutableStateOf(false) }
    var error by remember(roomId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun request(nextPage: Int) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                repository.getUndercoverHistory(roomId, nextPage).collect { res ->
                    when (res) {
                        is Resource.Success -> {
                            val result = res.data
                            page = result.page
                            hasMore = result.hasMore
                            games = if (nextPage == 1) result.items else (games + result.items).distinctBy { it.id }
                        }
                        is Resource.Error -> error = if (res.code == 404 || res.code == 405) "当前服务暂未提供今日战绩" else res.message.ifBlank { "历史战绩暂不可用" }
                        else -> Unit
                    }
                }
            } finally { busy = false }
        }
    }
    fun open(id: String) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                repository.getUndercoverState(roomId, id).collect { res ->
                    when (res) {
                        is Resource.Success -> if (res.data.id == id && res.data.phase == "finished") {
                            selected = res.data
                        } else { error = "未找到该历史战局" }
                        is Resource.Error -> error = res.message.ifBlank { "战局详情加载失败" }
                        else -> Unit
                    }
                }
            } finally { busy = false }
        }
    }
    LaunchedEffect(roomId) { request(1) }
    val detail = selected
    GlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("今日战绩", fontWeight = FontWeight.SemiBold)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (detail != null) {
                Text("第 ${detail.round} 轮结束 · ${winnerTitle(detail.winner)}")
                detail.reason?.let { Text(it) }
                detail.solution?.let { Text("平民词：${it.civilian}  ·  卧底词：${it.undercoverWord}") }
                Text("玩家：${detail.players.joinToString("、") { it.name }}", style = MaterialTheme.typography.bodySmall)
                DeepButton("返回战绩列表", { selected = null }, height = 40.dp, isPrimary = false)
            } else {
                if (page == 0 && error == null) Text("正在读取战绩…")
                if (page > 0 && games.isEmpty()) Text("今天还没有完成的战局")
                games.forEach { game ->
                    DeepButton(
                        text = "${winnerTitle(game.winner)} · ${game.players.size} 人 · ${game.round} 轮",
                        onClick = { open(game.id) },
                        height = 40.dp, enabled = !busy, isPrimary = false,
                    )
                }
                if (hasMore || page == 0 && error != null) {
                    DeepButton(if (page == 0) "重试" else "更多战绩", { request(page + 1) },
                        height = 40.dp, enabled = !busy, isPrimary = false)
                }
            }
        }
    }
}

private fun winnerTitle(winner: String?): String = when (winner) {
    "civilians" -> "平民获胜"
    "undercover" -> "卧底获胜"
    "cancelled" -> "对局已取消"
    else -> "对局结束"
}
