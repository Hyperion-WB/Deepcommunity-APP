package top.deepcommunity.app.ui.notification

import android.content.Context
import android.os.SystemClock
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
import top.deepcommunity.app.core.notification.InboxSignals
import top.deepcommunity.app.core.notification.InboxAction
import top.deepcommunity.app.core.notification.NoticePreviewPreference
import top.deepcommunity.app.core.notification.inboxNotice
import top.deepcommunity.app.core.notification.noticeOwner
import top.deepcommunity.app.core.notification.permitsInboxPreview
import top.deepcommunity.app.core.notification.quietAt
import top.deepcommunity.app.data.api.AuthApi
import top.deepcommunity.app.data.model.UserNoticePreferences
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalTime
import java.time.ZoneId
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.ChatRepository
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

data class NotificationUiState(
    val category: InboxCategory = InboxCategory.ALL,
    val requested: InboxCategory? = null,
    val displayedReady: Boolean = false,
    val hasAnyNotifications: Boolean = false,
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
    private val authApi: AuthApi,
    private val chatRepository: ChatRepository,
    private val session: TokenManager,
    retrofit: retrofit2.Retrofit,
    http: okhttp3.OkHttpClient,
    @ApplicationContext private val context: Context
) : ViewModel() {
    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()
    private val requests = Mutex()
    private var listJob: kotlinx.coroutines.Job? = null
    private var unreadJob: kotlinx.coroutines.Job? = null
    private var mutationJob: kotlinx.coroutines.Job? = null
    private val pageReadApi by lazy(LazyThreadSafetyMode.NONE) { pinnedInboxPageReadApi(retrofit, http) }
    private val pages = InboxPageCache<NotificationDto>()
    private val listOrder = InboxRequestOrder()
    private var activeKey: InboxPageKey? = null
    // Page remembered for each filter; changing the filter never invents a page.
    private val lastPage = mutableMapOf<InboxCategory, Int>()
    private val currentSession = session.chatSessionGeneration.value
    private var detailJob: kotlinx.coroutines.Job? = null
    private var detailRequest = 0L

    fun toggleStack(anchor: String) {
        if (_uiState.value.requested != null || _uiState.value.isUpdating) return
        detailJob?.cancel()
        val opening = _uiState.value.expanded?.anchor != anchor
        _uiState.update { it.copy(expanded = if (opening) NotificationStack(anchor) else null) }
        if (opening) loadDetails()
    }

    fun loadDetails() {
        val stack = _uiState.value.expanded ?: return
        if (stack.loading || !stack.hasMore) return
        val pending = stack.copy(loading = true, error = null)
        val request = ++detailRequest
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
            _uiState.update { state ->
                val shown = state.expanded
                if (request != detailRequest || shown == null || shown.anchor != pending.anchor || !shown.loading) state
                else state.copy(expanded = next.copy(items = mergeInboxDetails(shown.items, next.items, NotificationDto::id)))
            }
        }
    }

    private val signals = InboxSignals()

    init {
        loadNotifications()
        checkUnread()
        viewModelScope.launch {
            session.chatSessionGeneration.collect { generation ->
                if (generation != currentSession) {
                    listOrder.next()
                    activeKey = null
                    pages.clear()
                    lastPage.clear()
                    listJob?.cancel()
                    unreadJob?.cancel()
                    detailJob?.cancel()
                    mutationJob?.cancel()
                    _uiState.value = NotificationUiState()
                }
            }
        }
        viewModelScope.launch {
            chatRepository.confirmedReads.collect { read ->
                // Group acknowledgements don't mark the inbox, private chat does.
                if (!read.group && sameInboxSession()) {
                    pages.clear()
                    val state = _uiState.value
                    val hasRow = state.notifications.any {
                        it.actionType == "chat_message" && it.targetId == read.id && !it.isRead
                    }
                    if (hasRow && state.expanded == null && state.requested == null && !state.isUpdating) {
                        loadNotifications(isRefresh = true)
                    }
                    if (hasRow || state.unreadCount > 0) checkUnread(force = true)
                }
            }
        }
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

    private fun sameInboxSession(): Boolean =
        session.isLoggedIn.value && session.chatSessionGeneration.value == currentSession

    private var artistTargetJob: kotlinx.coroutines.Job? = null
    internal fun openArtistTarget(notice: NotificationDto, onTarget: (String, String) -> Unit) {
        if (notice.actionType !in setOf("artist_done","artist_failed") || !sameInboxSession()) return
        val token = session.getAccessToken()?.takeIf { it.isNotBlank() } ?: return
        artistTargetJob?.cancel()
        artistTargetJob = viewModelScope.launch {
            _uiState.update { it.copy(actionError = null) }
            val target = try {
                pageReadApi.artistTarget("Bearer " + token, notice.id).let { response -> response.body().takeIf { response.isSuccessful } }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
            if (!sameInboxSession()) return@launch
            val uuid = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
            if (target != null && uuid.matches(target.roomId) && uuid.matches(target.messageId)) {
                onTarget(target.roomId, target.messageId)
            } else _uiState.update { it.copy(actionError = "该画作暂不可查看或已失效") }
        }
    }

    fun selectCategory(category: InboxCategory) {
        val state = _uiState.value
        if (state.isUpdating || (state.requested ?: state.category) == category) return
        // Going back to the still-visible page simply cancels a cold switch.
        val page = if (category == state.category) state.page else lastPage[category] ?: 1
        loadNotifications(page = page, category = category)
    }

    fun loadNotifications(
        isRefresh: Boolean = false, page: Int = _uiState.value.page,
        category: InboxCategory = _uiState.value.category
    ) {
        val state = _uiState.value
        if (!sameInboxSession() || state.isUpdating) return
        val key = InboxPageKey(category, page.coerceAtLeast(1))
        if (activeKey == key) return
        val ticket = listOrder.next()
        listJob?.cancel()
        activeKey = key
        val now = SystemClock.elapsedRealtime()
        val cached = if (!isRefresh) pages.find(key, now) else null
        if (cached != null) {
            displayPage(key, cached)
            if (pages.fresh(cached, now)) {
                activeKey = null
                return
            }
        } else if (!isRefresh && state.requested != null &&
            state.displayedReady && key == InboxPageKey(state.category, state.page)) {
            _uiState.update { it.copy(requested = null, isLoading = false, isRefreshing = false, errorMessage = null) }
            activeKey = null
            return
        }
        _uiState.update {
            it.copy(requested = key.category, isLoading = !it.displayedReady,
                isRefreshing = it.displayedReady, errorMessage = null)
        }
        listJob = viewModelScope.launch {
            try {
                fetchPage(key, ticket)
            } finally {
                if (listOrder.isCurrent(ticket) && sameInboxSession()) {
                    activeKey = null
                    _uiState.update { it.copy(requested = null, isLoading = false, isRefreshing = false) }
                }
            }
        }
        if (isRefresh) checkUnread()
    }

    private fun checkUnread(force: Boolean = false) {
        if (unreadJob?.isActive == true && !force) return
        if (force) unreadJob?.cancel()
        unreadJob = viewModelScope.launch {
            requests.withLock { refreshUnread(force = force) }
        }
    }

    private suspend fun fetchPage(key: InboxPageKey, ticket: Long? = null) {
        try {
            val response = postApi.getNotifications(key.page, PAGE_SIZE, key.category.wire)
            currentCoroutineContext().ensureActive()
            if (!sameInboxSession() || (ticket != null && !listOrder.isCurrent(ticket))) return
            val notices = response.body()
            if (!response.isSuccessful || notices == null) {
                _uiState.update { it.copy(errorMessage = "加载通知失败，请重试", retryPage = key.page, retryCategory = key.category) }
                return
            }
            val value = InboxCachedPage(
                notices.distinctBy { notice -> notice.id },
                response.headers()["X-Has-More"]?.let { it == "1" } ?: (notices.size == PAGE_SIZE),
                SystemClock.elapsedRealtime()
            )
            pages.put(key, value)
            displayPage(key, value)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            if (!sameInboxSession() || (ticket != null && !listOrder.isCurrent(ticket))) return
            _uiState.update { it.copy(errorMessage = "无法连接，请重试", retryPage = key.page, retryCategory = key.category) }
        }
    }

    private fun displayPage(key: InboxPageKey, value: InboxCachedPage<NotificationDto>) {
        val previous = _uiState.value
        val retained = previous.expanded?.takeIf {
            previous.category == key.category && previous.page == key.page &&
                it.error != "通知已变化，请刷新" && value.rows.any { row -> row.id == it.anchor && row.isStack }
        }
        if (retained == null) detailJob?.cancel()
        val allHead = key.category == InboxCategory.ALL && key.page == 1
        if (allHead) signals.observedHead(value.rows.firstOrNull()?.id)
        lastPage[key.category] = key.page
        _uiState.update {
            it.copy(category = key.category, requested = null, displayedReady = true, expanded = retained,
                notifications = value.rows, page = key.page, hasMore = value.hasMore,
                hasAnyNotifications = if (allHead) value.rows.isNotEmpty() else it.hasAnyNotifications || value.rows.isNotEmpty(),
                isLoading = false, isRefreshing = false, hasNew = !allHead && it.hasNew, errorMessage = null)
        }
    }

    private suspend fun refreshUnread(announce: Boolean = false, force: Boolean = false) {
        try {
            val response = postApi.getNotificationUnreadCount(if (force) 1 else null)
            val count = response.body()?.effectiveCount?.coerceAtLeast(0) ?: return
            if (!response.isSuccessful || !sameInboxSession()) return
            val arrived = announce && signals.increased(count)
            if (arrived) pages.clear()
            _uiState.update { it.copy(unreadCount = count, hasNew = count > 0 && (it.hasNew || arrived)) }
            val head = if (arrived) {
                val latest = postApi.getNotifications(1, 1)
                latest.body()?.firstOrNull()?.takeIf { latest.isSuccessful && !it.isRead }
            } else null
            if (!sameInboxSession()) return
            val action = signals.accept(count, head?.id)
            // The count endpoint excludes muted categories, but the head API can
            // return a muted row. Authorize a detailed preview against current
            // server-side preferences, not a cached profile from an earlier session.
            val account = if (action == InboxAction.ANNOUNCE && head != null &&
                NoticePreviewPreference.enabled(context)) {
                try {
                    withTimeoutOrNull(2_500) {
                        val response = authApi.getCurrentUser()
                        response.body()?.takeIf { response.isSuccessful }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { null }
            } else null
            if (sameInboxSession()) {
                val prefs = account?.notificationPrefs ?: UserNoticePreferences()
                val preview = head?.takeIf { account != null && account.dndEnabled != true &&
                    !prefs.quietAt(LocalTime.now(ZoneId.of("Asia/Shanghai"))) &&
                    permitsInboxPreview(it.actionType, prefs) }?.let(::inboxNotice)
                val detailed = preview?.takeIf { NoticePreviewPreference.enabled(context) }
                DeepNotificationHelper.syncInbox(context, count, action, detailed, noticeOwner(account?.id))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep the previous count on transport errors. No extra polling.
        }
    }

    private fun updateInbox(operation: Flow<Resource<Unit>>, refreshPage: Boolean = false,
        clearsAll: Boolean = false, onSuccess: (NotificationUiState) -> NotificationUiState) {
        if (!sameInboxSession() || _uiState.value.isUpdating || _uiState.value.requested != null) return
        _uiState.update { it.copy(isUpdating = true, actionError = null) }
        mutationJob = viewModelScope.launch {
            requests.withLock {
                try {
                    operation.collect { result ->
                        when (result) {
                            is Resource.Success -> {
                                if (!sameInboxSession()) return@collect
                                pages.clear()
                                _uiState.update(onSuccess)
                                if (clearsAll) {
                                    signals.accept(0)
                                    DeepNotificationHelper.clearInbox(context)
                                }
                                if (refreshPage) {
                                    val current = _uiState.value
                                    fetchPage(InboxPageKey(current.category,
                                        if (current.notifications.isEmpty()) (current.page - 1).coerceAtLeast(1) else current.page))
                                }
                                checkUnread(force = true)
                            }
                            is Resource.Error -> if (sameInboxSession()) {
                                _uiState.update { it.copy(actionError = result.message) }
                            }
                            is Resource.Loading -> Unit
                        }
                    }
                } finally {
                    if (sameInboxSession()) _uiState.update { it.copy(isUpdating = false) }
                }
            }
        }
    }

    /** Existing endpoint for global read has no category parameter. Use the
     * exact page the user confirmed instead, with the server's anchor cutoff
     * for grouped rows (later arrivals are intentionally left unread). */
    internal fun markPageAsRead(key: InboxPageKey, confirmed: List<InboxReadTarget>) {
        val state = _uiState.value
        val currentTargets = inboxPageReadTargets(state.notifications, NotificationDto::isRead) {
            InboxReadTarget(it.id, it.isStack)
        }
        if (key != InboxPageKey(state.category, state.page) || confirmed != currentTargets || confirmed.isEmpty()) return
        if (!sameInboxSession()) return
        val token = session.getAccessToken()?.takeIf { it.isNotBlank() } ?: return
        if (!sameInboxSession()) return
        val authorization = "Bearer $token"
        val applied = mutableSetOf<String>()
        var failures = 0
        val op = kotlinx.coroutines.flow.flow<Resource<Unit>> {
            for (target in confirmed) {
                currentCoroutineContext().ensureActive()
                if (!sameInboxSession()) return@flow
                val ok = try {
                    val response = if (target.isGroup) {
                        pageReadApi.readGroup(authorization,
                            top.deepcommunity.app.data.model.ReadNotificationGroup(target.id)
                        )
                    } else {
                        pageReadApi.readSingle(authorization, target.id)
                    }
                    response.body()?.close()
                    response.errorBody()?.close()
                    response.isSuccessful
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    false
                }
                currentCoroutineContext().ensureActive()
                if (!sameInboxSession()) return@flow
                if (ok) applied += target.id
                // Stop immediately on failure, retaining successful receipts
                // instead of flooding a dead connection with the rest.
                if (!ok) {
                    failures = confirmed.size - applied.size
                    break
                }
            }
            if (applied.isNotEmpty()) emit(Resource.Success(Unit))
            else emit(Resource.Error("本页未能标为已读，请重试"))
        }
        updateInbox(op, refreshPage = true) { current ->
            current.copy(
                notifications = current.notifications.map { if (it.id in applied) it.readCopy() else it },
                expanded = current.expanded?.let { stack ->
                    if (stack.anchor in applied) stack.copy(items = stack.items.map { it.readCopy() }) else stack
                },
                actionError = if (failures > 0) "已更新 ${applied.size} 项，${failures} 项未更新" else null
            )
        }
    }

    fun markStackRead(anchor: String) = updateInbox(postRepository.markNotificationGroupRead(anchor), refreshPage = true) { state ->
        state.copy(expanded = null, notifications = state.notifications.map { if (it.id == anchor) it.readCopy() else it })
    }

    fun markAllAsRead() = updateInbox(postRepository.markAllNotificationsAsRead(), refreshPage = true, clearsAll = true) { state ->
        state.copy(expanded = null, notifications = state.notifications.map { it.readCopy() }, unreadCount = 0, hasNew = false)
    }

    fun markSingleAsRead(id: String) {
        val opened = _uiState.value.expanded
            ?.takeIf { stack -> stack.items.any { it.id == id && !it.isRead } }?.anchor
        // A confirmed single read changes read state, not page ordering. Keep the current
        // rows and anchor; the common mutation path still clears page cache and reconciles unread.
        updateInbox(postRepository.markSingleNotificationRead(id)) { state ->
            if (opened == null) {
                state.copy(expanded = null,
                    notifications = state.notifications.map { if (it.id == id && !it.isStack) it.readCopy() else it })
            } else {
                // Preserve the group and lazy-list anchor when a child is opened/read.
                // The server mutation succeeded; only the unread badge needs refreshing.
                val expanded = state.expanded
                state.copy(
                    expanded = if (expanded != null && expanded.anchor == opened) {
                        expanded.copy(items = expanded.items.map { if (it.id == id) it.readCopy() else it })
                    } else expanded,
                    notifications = state.notifications.map { head ->
                        if (head.id != opened) head else {
                            val count = (head.groupUnreadCount - 1).coerceAtLeast(0)
                            head.copy(groupUnreadCount = count, isRead = count == 0)
                        }
                    }
                )
            }
        }
    }

    fun deleteNotification(id: String) = updateInbox(postRepository.deleteSingleNotification(id), refreshPage = true) { state ->
        state.copy(expanded = null, notifications = state.notifications.filterNot { it.id == id && !it.isStack })
    }

    fun clearAllNotifications() = updateInbox(postRepository.clearAllNotifications(), clearsAll = true) {
        lastPage.clear()
        NotificationUiState(category = it.category, displayedReady = true, isUpdating = true)
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
