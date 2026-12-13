package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.last
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.repository.ChatRepository
import javax.inject.Inject
import kotlin.math.max

data class ConversationListUiState(
    val selectedTab: Int = 0, // 0: 私聊, 1: 群聊
    val conversations: List<ConversationDto> = emptyList(),
    val groups: List<GroupRoomDto> = emptyList(),
    val totalUnreadCount: Int = 0,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null
) {
    val privateUnreadCount: Int
        get() = conversations.sumOf { it.unreadCount }

    val groupUnreadCount: Int
        get() = groups.sumOf { it.unreadCount }

    val effectiveTotalUnread: Int
        get() {
            val sum = privateUnreadCount + groupUnreadCount
            return if (totalUnreadCount > 0) max(totalUnreadCount, sum) else sum
        }
}

@HiltViewModel
class ConversationListViewModel @Inject constructor(
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConversationListUiState())
    val uiState: StateFlow<ConversationListUiState> = _uiState.asStateFlow()

    private var refreshJob: kotlinx.coroutines.Job? = null
    private var refreshPending = false

    init {
        refreshAll()
        listenRealtime()
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
        // Both lists are refreshed together; changing pages only selects a list.
    }

    fun pullToRefresh() {
        if (_uiState.value.isRefreshing) return
        _uiState.update { it.copy(isRefreshing = true) }
        // A running fetch also satisfies this gesture. Never wait for the realtime queue to drain.
        if (refreshJob?.isActive != true) refreshAll()
    }

    fun refreshAll() {
        if (refreshJob?.isActive == true) {
            refreshPending = true
            return
        }
        refreshJob = viewModelScope.launch {
            do {
                refreshPending = false
                try {
                    kotlinx.coroutines.withTimeout(15_000) {
                        val first = _uiState.value.let { it.conversations.isEmpty() && it.groups.isEmpty() }
                        if (first) _uiState.update { it.copy(isLoading = true) }
                        val privateList = async { chatRepository.getConversations().last() }
                        val groupList = async { chatRepository.getGroups().last() }
                        val count = async { chatRepository.getChatUnreadCount().last() }
                        val conversations = privateList.await()
                        val groups = groupList.await()
                        val unread = count.await()
                        _uiState.update { old ->
                            old.copy(
                                conversations = if (conversations is Resource.Success) conversations.data else old.conversations,
                                groups = if (groups is Resource.Success) groups.data else old.groups,
                                totalUnreadCount = if (unread is Resource.Success) unread.data else old.totalUnreadCount,
                                isLoading = false,
                                errorMessage = (conversations as? Resource.Error)?.message ?: (groups as? Resource.Error)?.message
                            )
                        }
                    }
                } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                    _uiState.update { it.copy(errorMessage = "刷新超时") }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    _uiState.update { it.copy(errorMessage = "刷新失败") }
                } finally {
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                }
            } while (refreshPending)
        }
    }

    private fun listenRealtime() {
        viewModelScope.launch {
            chatRepository.incomingRealtime.conflate().collect {
                // Bound refresh frequency on active group streams; process the last event too.
                kotlinx.coroutines.delay(350)
                refreshAll()
            }
        }
    }
}
