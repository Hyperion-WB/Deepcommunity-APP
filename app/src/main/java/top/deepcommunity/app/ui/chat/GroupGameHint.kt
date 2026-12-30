package top.deepcommunity.app.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.ChatSocketOpened
import top.deepcommunity.app.data.model.DrawGuessBoardSummaryDto
import top.deepcommunity.app.data.model.FeihuaStateDto
import top.deepcommunity.app.data.model.IdiomChainStateDto
import top.deepcommunity.app.data.model.UndercoverMatchDto
import top.deepcommunity.app.data.model.UndercoverStateDto
import top.deepcommunity.app.data.repository.ChatRepository

internal enum class GameHintLane { Match, Undercover, Draw, Idioms, Feihua }

private val ChatGameHintLanes = setOf(GameHintLane.Match, GameHintLane.Undercover, GameHintLane.Draw)
internal fun activeGameHintLanes(menuVisible: Boolean): Set<GameHintLane> =
    if (menuVisible) GameHintLane.entries.toSet() else ChatGameHintLanes

private const val MenuRefreshMs = 20_000L
private const val MenuSnapshotFreshnessMs = 45_000L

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
    val activeSessions = state.activeGames.filter { it.id.isNotBlank() && it.phase in activePhases }
    val selectedSessionActive = !state.id.isNullOrBlank() && state.phase in activePhases
    if (activeSessions.any { it.joined } ||
        state.joined && state.phase in activePhases) {
        return GroupGameHint(target, "进行中", "谁是卧底 · 返回你的战局", 3, 180_000L)
    }
    if (activeSessions.any { it.phase == "lobby" } || selectedSessionActive && state.phase == "lobby") {
        return GroupGameHint(target, "可加入", "谁是卧底 · 有房间等待玩家", 1, 120_000L)
    }
    if (activeSessions.any { it.phase != "lobby" } || selectedSessionActive && state.phase != "lobby") {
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

internal fun idiomGameHint(state: IdiomChainStateDto): GroupGameHint? {
    // Some legacy servers have no game_id; their explicit active flag plus
    // current game detail is still authoritative.
    if (!state.active || state.state == null || state.state.round < 1) return null
    return GroupGameHint(GroupActivity.Idioms, "进行中", "成语接龙 · 有接龙正在进行", 1, MenuSnapshotFreshnessMs)
}

internal fun feihuaGameHint(state: FeihuaStateDto): GroupGameHint? {
    val remaining = state.remainingSeconds.coerceIn(0, 86_400) * 1_000L
    if (!state.active || state.state == null || remaining <= 0) return null
    return GroupGameHint(GroupActivity.Feihua, "进行中", "飞花令 · 有诗局正在进行", 1,
        minOf(remaining, MenuSnapshotFreshnessMs))
}

/** Room-scoped authoritative reads. Socket frames are only invalidation
 * signals; none of their contents can invent a running game marker. */
internal interface GroupGameHintSource {
    val openedConnections: StateFlow<ChatSocketOpened?>
    val realtime: Flow<String>
    suspend fun hint(roomId: String, lane: GameHintLane): GroupGameHint?
}

private class RepositoryGameHintSource(private val repository: ChatRepository) : GroupGameHintSource {
    override val openedConnections get() = repository.openedChatConnections
    override val realtime get() = repository.incomingRealtime
    override suspend fun hint(roomId: String, lane: GameHintLane): GroupGameHint? = when (lane) {
        GameHintLane.Match -> repository.getUndercoverMatch(roomId).snapshotOrNull()?.let(::queueGameHint)
        GameHintLane.Undercover -> repository.getUndercoverState(roomId).snapshotOrNull()?.let(::undercoverGameHint)
        GameHintLane.Draw -> repository.getDrawGuessBoards(roomId).snapshotOrNull()?.let { drawGameHint(it, System.currentTimeMillis()) }
        GameHintLane.Idioms -> repository.getIdiomChainState(roomId).snapshotOrNull()?.let(::idiomGameHint)
        GameHintLane.Feihua -> repository.getFeihuaState(roomId).snapshotOrNull()?.let(::feihuaGameHint)
    }
}

@Composable
internal fun rememberGroupGameHints(
    roomId: String,
    accountId: String?,
    repository: ChatRepository,
    lifecycle: Lifecycle,
    enabled: Boolean,
    readingGame: Boolean,
    menuVisible: Boolean,
): List<GroupGameHint> {
    val source = remember(repository) { RepositoryGameHintSource(repository) }
    return rememberGroupGameHints(roomId, accountId, source, lifecycle, enabled, readingGame, menuVisible)
}

@Composable
internal fun rememberGroupGameHints(
    roomId: String,
    accountId: String?,
    source: GroupGameHintSource,
    lifecycle: Lifecycle,
    enabled: Boolean,
    readingGame: Boolean,
    menuVisible: Boolean,
): List<GroupGameHint> {
    val result = remember(roomId, accountId, source, enabled) { mutableStateOf(emptyList<GroupGameHint>()) }
    // Opening the menu wakes a fresh batch without tearing down the chat's
    // existing watcher or briefly dropping already verified controls.
    val menuOpen by rememberUpdatedState(menuVisible)
    LaunchedEffect(roomId, accountId, lifecycle, source, enabled, readingGame) {
        if (!enabled || accountId.isNullOrBlank() || roomId.isBlank()) return@LaunchedEffect
        if (readingGame) return@LaunchedEffect // Its sheet already keeps shared state up to date.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val watchScope = this
            val wakes = Channel<Unit>(Channel.CONFLATED)
            val pending = ChatGameHintLanes.toMutableSet()
            var delayDrawRefresh = false
            val current = mutableMapOf<GameHintLane, GroupGameHint>()
            val expirations = mutableMapOf<GameHintLane, kotlinx.coroutines.Job>()
            fun publish() {
                result.value = current.values.sortedWith(
                    compareByDescending<GroupGameHint> { it.priority }.thenBy { it.activity.ordinal },
                ).distinctBy { it.activity }
            }
            val firstStamp = source.openedConnections.value
            launch {
                source.openedConnections.collect { stamp ->
                    if (stamp != null && stamp != firstStamp) {
                        pending += activeGameHintLanes(menuOpen)
                        wakes.trySend(Unit)
                    }
                }
            }
            launch {
                source.realtime.collect { raw ->
                    groupGameFrameLane(raw, roomId, current.containsKey(GameHintLane.Draw))?.let {
                        if (it == GameHintLane.Draw) delayDrawRefresh = true
                        pending += it
                        wakes.trySend(Unit)
                    }
                }
            }
            launch {
                snapshotFlow { menuOpen }.collectLatest { visible ->
                    if (visible) {
                        // These two games do not have a dedicated realtime lane
                        // in the chat protocol. Reconcile while the menu is
                        // actually visible, not while users are simply chatting.
                        while (true) {
                            pending += activeGameHintLanes(true)
                            wakes.trySend(Unit)
                            delay(MenuRefreshMs)
                        }
                    } else {
                        pending.retainAll(ChatGameHintLanes)
                        val menuOnly = GameHintLane.entries.filterNot { it in ChatGameHintLanes }
                        menuOnly.forEach {
                            current.remove(it)
                            expirations.remove(it)?.cancel()
                        }
                        publish()
                    }
                }
            }
            wakes.trySend(Unit)
            var initial = true
            try {
                for (ignored in wakes) {
                    delay(260) // Coalesce concurrent socket events from the same action.
                    val lanes = pending.filter { it in activeGameHintLanes(menuOpen) }
                    pending.clear()
                    val waitForDrawCache = delayDrawRefresh && !initial
                    delayDrawRefresh = false
                    initial = false
                    val snapshots = coroutineScope {
                        lanes.map { lane ->
                            async {
                                // The board list is cached for two seconds on the
                                // server. Reconcile after expiry only when a
                                // relevant socket update actually invalidated it.
                                if (lane == GameHintLane.Draw && waitForDrawCache) delay(2_050)
                                val hint = try {
                                    withTimeoutOrNull(5_000) { source.hint(roomId, lane) }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) { null }
                                lane to hint
                            }
                        }.awaitAll()
                    }
                    // Publish all completed reads together; independent HTTP
                    // timing must not continually reorder the visible rows.
                    snapshots.forEach { (lane, hint) ->
                        if (lane !in activeGameHintLanes(menuOpen)) return@forEach
                        expirations.remove(lane)?.cancel()
                        if (hint == null) current.remove(lane) else {
                            current[lane] = hint
                            expirations[lane] = watchScope.launch {
                                delay(hint.expiresInMs)
                                current.remove(lane)
                                publish()
                            }
                        }
                    }
                    publish()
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
