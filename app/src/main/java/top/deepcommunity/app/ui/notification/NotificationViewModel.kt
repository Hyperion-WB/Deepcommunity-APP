package top.deepcommunity.app.ui.notification

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.notification.DeepNotificationHelper
import top.deepcommunity.app.data.api.PostApi
import top.deepcommunity.app.data.model.NotificationDto
import top.deepcommunity.app.data.repository.PostRepository
import javax.inject.Inject

data class NotificationStack(
    val anchor: String,
    val items: List<NotificationDto> = emptyList(),
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val error: String? = null
) {
    fun append(page: top.deepcommunity.app.data.model.NotificationDetailsDto): NotificationStack {
        val merged = (items + page.items).distinctBy { it.id }
        return copy(items = merged, loading = false, hasMore = page.hasMore && merged.size > items.size, error = null)
    }
}

enum class InboxCategory(val title: String, val wire: String?) {
    ALL("全部", null), INTERACTION("互动", "interaction"), FOLLOW("关注", "follow"),
    SYSTEM("系统", "system"), CHAT("聊天", "chat"), FARM("菜园", "farm")
}

data class NotificationUiState(
    val category: InboxCategory = InboxCategory.ALL,
    val requested: InboxCategory? = null,
    val retryCategory: InboxCategory = InboxCategory.ALL,
    val expanded: NotificationStack? = null,
    val notifications: List<NotificationDto> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isUpdating: Boolean = false,
    val errorMessage: String? = null,
    val actionError: String? = null,
    val page: Int = 1,
    val retryPage: Int = 1,
    val hasMore: Boolean = false,
    val unreadCount: Int = 0,
    val hasNew: Boolean = false
)

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val postApi: PostApi,
    @ApplicationContext private val context: Context
) : ViewModel() {
    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()
    private val requests = Mutex()
    private var listJob: kotlinx.coroutines.Job? = null
    private var detailJob: kotlinx.coroutines.Job? = null

    fun toggleStack(anchor: String) {
        detailJob?.cancel()
        val opening = _uiState.value.expanded?.anchor != anchor
        _uiState.update { it.copy(expanded = if (opening) NotificationStack(anchor) else null) }
        if (opening) loadDetails()
    }

    fun loadDetails() {
        val stack = _uiState.value.expanded ?: return
        if (stack.loading || !stack.hasMore) return
        val pending = stack.copy(loading = true, error = null)
        _uiState.update { it.copy(expanded = pending) }
        detailJob = viewModelScope.launch {
            val next = try {
                val response = postApi.getNotificationDetails(stack.anchor, stack.items.lastOrNull()?.id)
                val page = response.body()
                when {
                    response.code() == 409 -> stack.copy(error = "通知已变化，请刷新")
                    !response.isSuccessful || page == null -> stack.copy(error = "加载失败")
                    else -> stack.append(page)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                stack.copy(error = "网络异常")
            }
            _uiState.update { if (it.expanded === pending) it.copy(expanded = next) else it }
        }
    }

    private var lastUnread: Int? = null
    private var lastNotifiedId: String? = null

    init {
        loadNotifications()
        viewModelScope.launch {
            while (isActive) {
                delay(20_000)
                if (!requests.tryLock()) continue
                try {
                    refreshUnread(announce = true)
                } finally {
                    requests.unlock()
                }
            }
        }
    }

    fun selectCategory(category: InboxCategory) {
        val state = _uiState.value
        if ((state.requested ?: state.category) != category) loadNotifications(page = 1, category = category)
    }

    fun loadNotifications(
        isRefresh: Boolean = false, page: Int = _uiState.value.page,
        category: InboxCategory = _uiState.value.category
    ) {
        val state = _uiState.value
        if (state.isUpdating || state.requested == category) return
        // Selection may overtake a previous read. Keep the displayed page (and
        // its expanded group) until the replacement actually succeeds.
        listJob?.cancel()
        _uiState.update { it.copy(requested = category, isLoading = !isRefresh, isRefreshing = isRefresh, errorMessage = null) }
        listJob = viewModelScope.launch {
            try {
                requests.withLock {
                    fetchPage(page, category)
                    refreshUnread()
                }
            } finally {
                if (isActive) _uiState.update { it.copy(requested = null, isLoading = false, isRefreshing = false) }
            }
        }
    }

    private suspend fun fetchPage(page: Int, category: InboxCategory = _uiState.value.category) {
        try {
            val response = postApi.getNotifications(page, PAGE_SIZE, category.wire)
            currentCoroutineContext().ensureActive()
            val notices = response.body()
            if (!response.isSuccessful || notices == null) {
                _uiState.update { it.copy(errorMessage = "加载通知失败，请重试", retryPage = page, retryCategory = category) }
                return
            }
            detailJob?.cancel()
            _uiState.update {
                it.copy(
                    category = category,
                    expanded = null,
                    notifications = notices.distinctBy { notice -> notice.id },
                    page = page,
                    hasMore = response.headers()["X-Has-More"]?.let { value -> value == "1" }
                        ?: (notices.size == PAGE_SIZE),
                    hasNew = (category != InboxCategory.ALL || page != 1) && it.hasNew,
                    errorMessage = null
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            _uiState.update { it.copy(errorMessage = "无法连接，请重试", retryPage = page, retryCategory = category) }
        }
    }

    private suspend fun refreshUnread(announce: Boolean = false) {
        try {
            val response = postApi.getNotificationUnreadCount()
            val count = response.body()?.effectiveCount ?: return
            if (!response.isSuccessful) return
            val previous = lastUnread
            lastUnread = count
            val arrived = previous != null && count > previous
            _uiState.update { it.copy(unreadCount = count, hasNew = it.hasNew || arrived) }
            if (announce && arrived) {
                val response = postApi.getNotifications(1, 1)
                val latest = response.body()?.firstOrNull()
                if (response.isSuccessful && latest != null && !latest.isRead && latest.id != lastNotifiedId) {
                    lastNotifiedId = latest.id
                    // The global count honors quiet hours and notification preferences.
                    // Do not expose a possibly muted message's body or IDs in the OS alert.
                    DeepNotificationHelper.showNotification(context, "深度社区新提醒", "有新的社区通知")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The current list and badge remain useful; the next refresh retries.
        }
    }

    private fun updateInbox(operation: Flow<Resource<Unit>>, refreshPage: Boolean = false, onSuccess: (NotificationUiState) -> NotificationUiState) {
        if (_uiState.value.isUpdating || _uiState.value.requested != null) return
        _uiState.update { it.copy(isUpdating = true, actionError = null) }
        viewModelScope.launch {
            requests.withLock {
                try {
                    operation.collect { result ->
                        when (result) {
                            is Resource.Success -> {
                                _uiState.update(onSuccess)
                                if (refreshPage) {
                                    val current = _uiState.value
                                    fetchPage(if (current.notifications.isEmpty()) (current.page - 1).coerceAtLeast(1) else current.page)
                                }
                                refreshUnread()
                            }
                            is Resource.Error -> _uiState.update { it.copy(actionError = result.message) }
                            is Resource.Loading -> Unit
                        }
                    }
                } finally {
                    _uiState.update { it.copy(isUpdating = false) }
                }
            }
        }
    }

    fun markStackRead(anchor: String) = updateInbox(postRepository.markNotificationGroupRead(anchor), refreshPage = true) { state ->
        state.copy(expanded = null, notifications = state.notifications.map { if (it.id == anchor) it.readCopy() else it })
    }

    fun markAllAsRead() = updateInbox(postRepository.markAllNotificationsAsRead(), refreshPage = true) { state ->
        state.copy(expanded = null, notifications = state.notifications.map { it.readCopy() }, unreadCount = 0)
    }

    fun markSingleAsRead(id: String) = updateInbox(postRepository.markSingleNotificationRead(id), refreshPage = true) { state ->
        state.copy(expanded = null, notifications = state.notifications.map { if (it.id == id && !it.isStack) it.readCopy() else it })
    }

    fun deleteNotification(id: String) = updateInbox(postRepository.deleteSingleNotification(id), refreshPage = true) { state ->
        state.copy(expanded = null, notifications = state.notifications.filterNot { it.id == id && !it.isStack })
    }

    fun clearAllNotifications() = updateInbox(postRepository.clearAllNotifications()) {
        NotificationUiState(category = it.category, isUpdating = true)
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
