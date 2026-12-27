package top.deepcommunity.app.ui.chat

import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.core.notification.ConfirmedRead
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.repository.ChatRepository
import top.deepcommunity.app.data.repository.AuthRepository
import javax.inject.Inject

data class ConversationListUiState(
    val selectedTab: Int = 0, // 0: 私聊, 1: 群聊
    val conversations: List<ConversationDto> = emptyList(),
    val groups: List<GroupRoomDto> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null
) {
    val privateUnreadCount: Int
        get() = conversations.sumOf { it.unreadCount.coerceAtLeast(0) }

    val groupUnreadCount: Int
        get() = groups.filter { it.isMember }.sumOf { it.unreadCount.coerceAtLeast(0) }

    // Both endpoints return full lists. Do not max against /unread-count:
    // that aggregate may still be cached for five seconds after a read.
    val effectiveTotalUnread: Int get() = privateUnreadCount + groupUnreadCount

    internal fun unreadTabCounts(isMuted: (ConversationKey) -> Boolean): List<Int> = listOf(
        conversations.filterNot { isMuted(ConversationKey(ConversationKind.DIRECT, it.id)) }
            .sumOf { it.unreadCount.coerceAtLeast(0) },
        groups.filter { it.isMember && !isMuted(ConversationKey(ConversationKind.GROUP, it.id)) }
            .sumOf { it.unreadCount.coerceAtLeast(0) }
    )

    internal fun unreadOutsideMute(isMuted: (ConversationKey) -> Boolean): Int = unreadTabCounts(isMuted).sum()

    internal fun afterRead(read: ConfirmedRead): ConversationListUiState = if (read.group) {
        copy(groups = groups.map {
            if ((it.unreadCount > 0 || it.unreadMentionCount > 0) && read.covers(it.id, true, it.lastMessageAt ?: it.lastMessage?.createdAt)) it.copy(unreadCount = 0, unreadMentionCount = 0) else it
        })
    } else {
        copy(conversations = conversations.map {
            if (it.unreadCount > 0 && read.covers(it.id, false, it.lastMessageAt ?: it.lastMessage?.createdAt)) it.copy(unreadCount = 0) else it
        })
    }
}

@HiltViewModel
class ConversationListViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val session: TokenManager,
    private val auth: AuthRepository,
    private val chatWork: ChatWorkStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConversationListUiState())
    val uiState: StateFlow<ConversationListUiState> = _uiState.asStateFlow()

    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)
    private var foregroundLifecycle: java.lang.ref.WeakReference<Lifecycle>? = null
    private var foregroundJob: Job? = null
    private var readGeneration = 0L
    private val recentReads = RecentConversationReads()
    private var stateSession = session.chatSessionGeneration.value
    private var loadedPrivateList = false
    private var loadedGroupList = false
    // Tablet master-list continuity is UI-only and kept entirely in this account-scoped VM.
    private var tabletAnchorGeneration = Long.MIN_VALUE
    private val tabletAnchors = mutableMapOf<Int, Pair<Int, Int>>()
    private var tabletFilter: ConversationFilter? = null

    private fun tabletAnchorsCurrent(generation: Long): Boolean {
        if (!current(generation)) return false
        if (tabletAnchorGeneration != generation) {
            tabletAnchorGeneration = generation
            tabletAnchors.clear()
            tabletFilter = null
        }
        return true
    }

    internal fun tabletListAnchor(generation: Long, key: Int): Pair<Int, Int>? =
        if (tabletAnchorsCurrent(generation)) tabletAnchors[key] else null

    internal fun rememberTabletListAnchor(generation: Long, key: Int, index: Int, offset: Int) {
        if (tabletAnchorsCurrent(generation) && key in 0..3) tabletAnchors[key] = index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }

    internal fun tabletListFilter(generation: Long): ConversationFilter? =
        if (tabletAnchorsCurrent(generation)) tabletFilter else null

    internal fun rememberTabletListFilter(generation: Long, filter: ConversationFilter) {
        if (tabletAnchorsCurrent(generation)) tabletFilter = filter
    }

    init {
        viewModelScope.launch {
            chatRepository.confirmedReads.collect { read ->
                if (current(stateSession)) {
                    readGeneration++
                    recentReads.record(read, SystemClock.elapsedRealtime())
                    _uiState.update { it.afterRead(read) }
                }
            }
        }
    }

    /** Observe the activity, not the chat tab or a navigation destination. */
    internal fun bindForeground(lifecycle: Lifecycle) {
        if (foregroundLifecycle?.get() === lifecycle && foregroundJob?.isActive == true) return
        foregroundLifecycle = java.lang.ref.WeakReference(lifecycle)
        foregroundJob?.cancel()
        foregroundJob = viewModelScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                session.isLoggedIn.combine(session.chatSessionGeneration) { signedIn, generation ->
                    signedIn to generation
                }.collectLatest { (signedIn, generation) ->
                    if (generation != stateSession || !signedIn) {
                        stateSession = generation
                        recentReads.clear()
                        tabletAnchors.clear()
                        tabletFilter = null
                        tabletAnchorGeneration = generation
                        loadedPrivateList = false
                        loadedGroupList = false
                        _uiState.value = ConversationListUiState()
                    }
                    if (!signedIn) return@collectLatest
                    // The initial fetch already covers the current connection.
                    val knownConnection = chatRepository.openedChatConnections.value
                    watchConversationList(
                        changes = merge(
                            refreshRequests.receiveAsFlow(),
                            chatRepository.incomingRealtime.filter { parseChatRealtime(it)?.let { signal -> signal.artistFeedback == null } == true }.map { Unit },
                            chatRepository.openedChatConnections.filterNotNull()
                                .dropWhile { it == knownConnection }.filter { it.session == generation }.map { Unit },
                        ),
                        refresh = { refreshSnapshot(generation) },
                    )
                }
            }
        }
    }

    internal fun draftPreview(conversationId: String, generation: Long): Flow<String?> = flow {
        if (!current(generation)) return@flow
        val owner = auth.getSavedUser()?.id?.takeIf { it.isNotBlank() } ?: return@flow
        if (!current(generation)) return@flow
        emitAll(chatWork.observeDraftPreview(ChatWorkKey(owner, conversationId))
            .map { if (current(generation)) it else null })
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun pullToRefresh() {
        if (_uiState.value.isRefreshing) return
        _uiState.update { it.copy(isRefreshing = true) }
        refreshAll()
    }

    fun refreshAll() {
        refreshRequests.trySend(Unit)
    }

    private fun current(generation: Long) =
        session.isLoggedIn.value && session.chatSessionGeneration.value == generation

    private suspend fun refreshSnapshot(generation: Long) {
        if (!current(generation)) return
        val initial = !loadedPrivateList && !loadedGroupList && _uiState.value.errorMessage == null
        if (initial) _uiState.update { it.copy(isLoading = true) }
        val readsAtStart = readGeneration
        try {
            coroutineScope {
                val directJob = async { fetchList("私聊列表刷新超时") { chatRepository.getConversations().last() } }
                val groupJob = async { fetchList("群聊列表刷新超时") { chatRepository.getGroups().last() } }
                val direct = directJob.await()
                val groups = groupJob.await()
                if (!current(generation)) return@coroutineScope
                // Never resurrect a badge with a request that predates a read acknowledgement.
                if (readsAtStart != readGeneration) {
                    refreshAll()
                    return@coroutineScope
                }
                _uiState.update { old ->
                    val reportDirect = !loadedPrivateList || old.isRefreshing
                    val reportGroup = !loadedGroupList || old.isRefreshing
                    recentReads.applyTo(old.copy(
                        conversations = if (direct is Resource.Success) direct.data else old.conversations,
                        groups = if (groups is Resource.Success) groups.data else old.groups,
                        errorMessage = (direct as? Resource.Error)?.message?.takeIf { reportDirect }
                            ?: (groups as? Resource.Error)?.message?.takeIf { reportGroup }
                    ), SystemClock.elapsedRealtime())
                }
                loadedPrivateList = loadedPrivateList || direct is Resource.Success
                loadedGroupList = loadedGroupList || groups is Resource.Success
            }
        } finally {
            if (current(generation)) _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
        }
    }

    private suspend fun <T> fetchList(timeout: String, load: suspend () -> Resource<T>): Resource<T> =
        try {
            withTimeoutOrNull(10_000) { load() } ?: Resource.Error(timeout)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Resource.Error("刷新失败")
        }
}


/** Guard against a stale server list response arriving promptly after a read.
 * Keep only short-lived, session-local watermarks. Newer or ambiguous message
 * timestamps bypass the guard instead of silently hiding real unread messages. */
internal class RecentConversationReads(private val ttlMs: Long = 30_000) {
    private data class Stamp(val read: ConfirmedRead, val expiresAt: Long)
    private val entries = linkedMapOf<ConversationKey, Stamp>()

    fun record(read: ConfirmedRead, now: Long) {
        prune(now)
        val key = ConversationKey(if (read.group) ConversationKind.GROUP else ConversationKind.DIRECT, read.id)
        val previous = entries[key]?.read
        if (previous != null && previous.covers(read.id, read.group, read.through)) return
        entries.remove(key)
        entries[key] = Stamp(read, now + ttlMs)
        if (entries.size > 128) entries.remove(entries.keys.first())
    }

    fun applyTo(state: ConversationListUiState, now: Long): ConversationListUiState {
        prune(now)
        if (entries.isEmpty()) return state
        return state.copy(
            conversations = state.conversations.map { row ->
                val latest = row.lastMessageAt ?: row.lastMessage?.createdAt
                val read = entries[ConversationKey(ConversationKind.DIRECT, row.id)]?.read
                if (!latest.isNullOrBlank() && read?.covers(row.id, false, latest) == true)
                    row.copy(unreadCount = 0) else row
            },
            groups = state.groups.map { row ->
                val latest = row.lastMessageAt ?: row.lastMessage?.createdAt
                val read = entries[ConversationKey(ConversationKind.GROUP, row.id)]?.read
                if (!latest.isNullOrBlank() && read?.covers(row.id, true, latest) == true)
                    row.copy(unreadCount = 0, unreadMentionCount = 0) else row
            }
        )
    }

    fun clear() = entries.clear()
    private fun prune(now: Long) { entries.values.removeAll { it.expiresAt <= now } }
}
