package top.deepcommunity.app.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.DrawGuessBoardSummaryDto
import top.deepcommunity.app.data.model.UndercoverMatchDto
import top.deepcommunity.app.data.model.UndercoverStateDto
import top.deepcommunity.app.data.repository.ChatRepository

internal enum class GameHintLane { Match, Undercover, Draw }

internal data class GroupGameHint(
    val activity: GroupActivity,
    val label: String,
    val detail: String,
    val priority: Int,
    val expiresInMs: Long,
)

internal fun groupGameFrameLane(raw: String, roomId: String, activeDraw: Boolean): GameHintLane? {
    if (!raw.contains("undercover_") && !raw.contains("draw_update")) return null
    return runCatching {
        val event = Json.parseToJsonElement(raw).jsonObject
        fun field(name: String) = event[name]?.jsonPrimitive?.takeIf { it.isString }?.contentOrNull
        if (field("room_id") != roomId) return@runCatching null
        when (field("type")) {
            "undercover_match_updated", "undercover_match_notice" -> GameHintLane.Match
            "undercover_update" -> GameHintLane.Undercover
            "draw_update" -> when {
                field("update_kind") == "canvas" -> null
                field("update_kind") == "created" || field("status") == "finished" -> GameHintLane.Draw
                !activeDraw && field("update_kind") == "state" && field("status") == "drawing" -> GameHintLane.Draw
                else -> null
            }
            else -> null
        }
    }.getOrNull()
}

internal fun queueGameHint(queue: UndercoverMatchDto): GroupGameHint? {
    if (!matchSnapshotIsValid(queue)) return null
    val target = GroupActivity.Undercover
    val remaining = queue.remainingSeconds * 1000L
    return when {
        queue.phase == "matched" && queue.joined -> GroupGameHint(target, "已开局", "匹配成功 · 点这里进入游戏", 6, 45_000L)
        queue.phase == "retry" && queue.joined && remaining > 0L ->
            GroupGameHint(target, "待确认", "人数不足 · 选择继续匹配或退出", 6, remaining)
        queue.phase == "searching" && queue.count > 0 && remaining > 0L -> GroupGameHint(
            target, if (queue.joined) "匹配中" else "可加入",
            "谁是卧底匹配 · ${queue.count}/${queue.target} 人", if (queue.joined) 4 else 2, remaining,
        )
        else -> null
    }
}

internal fun undercoverGameHint(state: UndercoverStateDto): GroupGameHint? {
    val target = GroupActivity.Undercover
    val activePhases = setOf("lobby", "speaking", "tie_speaking", "voting", "tie_voting")
    val remaining = state.deadline?.let { (it - state.serverTime).coerceIn(0L, 3600L) * 1_000L } ?: 0
    if (state.joined && state.alive && remaining > 0L) {
        if (state.canSpeak && state.currentSpeaker != null && state.currentSpeaker == state.viewerId) {
            return GroupGameHint(target, "轮到你", "谁是卧底 · 轮到你发言", 7, remaining)
        }
        if (state.phase in setOf("voting", "tie_voting") && state.myVote.isNullOrBlank() && state.voteTargets.isNotEmpty()) {
            return GroupGameHint(target, "待投票", "谁是卧底 · 等你投票", 7, remaining)
        }
    }
    if (state.activeGames.any { it.phase in activePhases && it.joined } ||
        state.joined && state.phase in activePhases) {
        return GroupGameHint(target, "进行中", "谁是卧底 · 返回你的战局", 3, 180_000L)
    }
    if (state.activeGames.any { it.phase == "lobby" }) {
        return GroupGameHint(target, "可加入", "谁是卧底 · 有房间等待玩家", 1, 120_000L)
    }
    if (state.activeGames.any { it.phase in activePhases && it.phase != "lobby" }) {
        return GroupGameHint(target, "可围观", "谁是卧底 · 有战局正在进行", 1, 120_000L)
    }
    return null
}

internal fun drawGameHint(boards: List<DrawGuessBoardSummaryDto>, nowMs: Long): GroupGameHint? {
    val remaining = boards.asSequence().filter { it.status == "drawing" && it.boardId.isNotBlank() }
        .map { validDrawGuessRemainingMillis(it.endsAt, nowMs) }
        .filter { it > 0L }.maxOrNull() ?: return null
    return GroupGameHint(GroupActivity.DrawGuess, "可加入", "你画我猜 · 有画局进行中", 1, remaining)
}

@Composable
internal fun rememberGroupGameHints(
    roomId: String,
    repository: ChatRepository,
    lifecycle: Lifecycle,
    enabled: Boolean,
    readingGame: Boolean,
): List<GroupGameHint> {
    val result = remember(roomId, enabled) { mutableStateOf(emptyList<GroupGameHint>()) }
    LaunchedEffect(roomId, lifecycle, repository, enabled, readingGame) {
        if (!enabled) return@LaunchedEffect
        if (readingGame) return@LaunchedEffect // Its sheet already keeps shared state up to date.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val watchScope = this
            val wakes = Channel<Unit>(Channel.CONFLATED)
            val pending = GameHintLane.entries.toMutableSet()
            val current = mutableMapOf<GameHintLane, GroupGameHint>()
            val expirations = mutableMapOf<GameHintLane, kotlinx.coroutines.Job>()
            fun publish() {
                result.value = current.values.sortedByDescending { it.priority }.distinctBy { it.activity }
            }
            val firstStamp = repository.openedChatConnections.value
            launch {
                repository.openedChatConnections.collect { stamp ->
                    if (stamp != null && stamp != firstStamp) {
                        pending += GameHintLane.entries
                        wakes.trySend(Unit)
                    }
                }
            }
            launch {
                repository.incomingRealtime.collect { raw ->
                    groupGameFrameLane(raw, roomId, current.containsKey(GameHintLane.Draw))?.let {
                        pending += it
                        wakes.trySend(Unit)
                    }
                }
            }
            wakes.trySend(Unit)
            var initial = true
            try {
                for (ignored in wakes) {
                    delay(260) // Coalesce concurrent socket events from the same action.
                    val lanes = pending.toList()
                    pending.clear()
                    val firstRefresh = initial
                    initial = false
                    coroutineScope {
                        lanes.forEach { lane ->
                            launch {
                                // The board list is cached for two seconds on the server.
                                // Reconcile once after expiry instead of announcing stale results or polling.
                                if (lane == GameHintLane.Draw && !firstRefresh) delay(2_050)
                                val hint = when (lane) {
                                    GameHintLane.Match -> repository.getUndercoverMatch(roomId).snapshotOrNull()?.let(::queueGameHint)
                                    GameHintLane.Undercover -> repository.getUndercoverState(roomId).snapshotOrNull()?.let(::undercoverGameHint)
                                    GameHintLane.Draw -> repository.getDrawGuessBoards(roomId).snapshotOrNull()
                                        ?.let { drawGameHint(it, System.currentTimeMillis()) }
                                }
                                expirations.remove(lane)?.cancel()
                                if (hint == null) current.remove(lane) else {
                                    current[lane] = hint
                                    expirations[lane] = watchScope.launch {
                                        delay(hint.expiresInMs)
                                        current.remove(lane)
                                        publish()
                                    }
                                }
                                publish()
                            }
                        }
                    }
                }
            } finally {
                result.value = emptyList()
                wakes.close()
            }
        }
    }
    return result.value
}

private suspend fun <T> Flow<Resource<T>>.snapshotOrNull(): T? =
    withTimeoutOrNull(5_000) { (first { it !is Resource.Loading } as? Resource.Success<T>)?.data }
