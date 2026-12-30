package top.deepcommunity.app.ui.home

import top.deepcommunity.app.core.common.mergeUnique
import top.deepcommunity.app.core.common.retainedPageAfterRemoval
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.TokenManager
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import top.deepcommunity.app.data.local.SearchHistoryManager
import top.deepcommunity.app.data.model.CategoryDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.model.UnifiedSearchHit
import top.deepcommunity.app.data.model.SystemAnnouncementDto
import top.deepcommunity.app.data.repository.AuthRepository
import top.deepcommunity.app.data.repository.PostRepository
import top.deepcommunity.app.data.repository.UserRepository
import javax.inject.Inject

data class HomeUiState(
    val posts: List<PostItemDto> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val selectedCategoryId: Int? = null,
    val feedType: String = "recommend", // "recommend" | "following"
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isRefreshing: Boolean = false,
    val isEndReached: Boolean = false,
    val selectedFilter: String = "latest", // latest, hot, comments, recent_replies
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val unifiedSearch: UnifiedSearchState? = null,
    val announcement: SystemAnnouncementDto? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val userRepository: UserRepository,
    private val searchHistoryManager: SearchHistoryManager,
    private val authRepository: AuthRepository,
    private val session: TokenManager
) : ViewModel() {

    val postRepo: PostRepository get() = postRepository
    val userRepo: UserRepository get() = userRepository
    internal val announcementAccount: String? get() = authRepository.getSavedUser()?.id

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val searchHistory: StateFlow<List<String>> = searchHistoryManager.historyFlow

    private var currentPage = 0
    private var nextCursor: String? = null
    private val feedCache = HomeFeedCache<PostItemDto>()
    private val handledRemovals = LinkedHashSet<String>()
    private val viewports = FeedViewportHistory<HomeFeedKey>()
    private val feedOrder = HomeFeedRequestOrder()
    private var activeFeedKey: HomeFeedKey? = null
    private var observedGeneration = session.chatSessionGeneration.value
    private var categoriesJob: Job? = null
    private var categoriesRefreshedAt = -1L

    private fun feedKey(state: HomeUiState = _uiState.value) = HomeFeedKey(
        session.chatSessionGeneration.value,
        HomeFeedCriteria.of(state.feedType, state.selectedCategoryId, state.selectedFilter, state.searchQuery)
    )
    private var postsJob: Job? = null
    private var failedRefresh = false
    private val pageSize = 20
    private var searchJob: Job? = null
    private var unifiedJob: Job? = null
    private var unifiedTicket = 0L
    private var unifiedOwner: String? = null
    private var unifiedGeneration: Long = -1L
    private var announcementJob: Job? = null
    private var announcementRefreshedAt = -1L

    init {
        loadCategories()
        loadAnnouncement()
        loadPosts(isRefresh = true)
        viewModelScope.launch {
            session.chatSessionGeneration.collect { generation ->
                if (generation != observedGeneration) {
                    observedGeneration = generation
                    feedOrder.next()
                    postsJob?.cancel()
                    searchJob?.cancel()
                    closeUnifiedSearch()
                    announcementJob?.cancel()
                    categoriesJob?.cancel()
                    feedCache.clear()
                    viewports.clear()
                    handledRemovals.clear()
                    activeFeedKey = null
                    currentPage = 0
                    nextCursor = null
                    failedRefresh = false
                    announcementRefreshedAt = -1L
                    categoriesRefreshedAt = -1L
                    _uiState.value = HomeUiState()
                }
            }
        }
    }

    fun loadAnnouncement(force: Boolean = false) {
        if (announcementJob?.isActive == true) return
        val now = SystemClock.elapsedRealtime()
        if (!force && announcementRefreshedAt >= 0 && now - announcementRefreshedAt < 15_000L) return
        val generation = session.chatSessionGeneration.value
        announcementJob = viewModelScope.launch {
            postRepository.getCurrentAnnouncement().collect { result ->
                if (result is Resource.Success && generation == session.chatSessionGeneration.value) {
                    announcementRefreshedAt = SystemClock.elapsedRealtime()
                    _uiState.update { it.copy(announcement = result.data) }
                }
            }
        }
    }

    fun loadCategories() {
        if (categoriesJob?.isActive == true) return
        val now = SystemClock.elapsedRealtime()
        if (categoriesRefreshedAt >= 0 && now - categoriesRefreshedAt < 60_000L) return
        val generation = session.chatSessionGeneration.value
        categoriesJob = viewModelScope.launch {
            postRepository.getCategories().collect { result ->
                if (result is Resource.Success && generation == session.chatSessionGeneration.value) {
                    categoriesRefreshedAt = SystemClock.elapsedRealtime()
                    _uiState.update { it.copy(categories = result.data) }
                }
            }
        }
    }

    internal fun rememberViewport(state: HomeUiState, visiblePostId: String, offset: Int) {
        val key = feedKey(state)
        if (observedGeneration == session.chatSessionGeneration.value && key == activeFeedKey && key == feedKey() &&
            state.posts.any { it.id == visiblePostId }) viewports.record(key, visiblePostId, offset)
    }

    internal fun restoreViewport(state: HomeUiState): Pair<Int, Int> {
        val key = feedKey(state)
        if (observedGeneration != session.chatSessionGeneration.value || key != feedKey()) return 0 to 0
        return viewports.resolve(key) { id -> state.posts.indexOfFirst { it.id == id } }
    }

    fun selectFeedType(feedType: String) {
        if (_uiState.value.feedType != feedType) {
            searchJob?.cancel()
            _uiState.update { it.copy(feedType = feedType,
                searchQuery = if (feedType == "following") "" else it.searchQuery,
                isSearchActive = if (feedType == "following") false else it.isSearchActive) }
            loadPosts(isRefresh = true)
        }
    }

    fun selectCategory(categoryId: Int?) {
        if (_uiState.value.selectedCategoryId != categoryId) {
            searchJob?.cancel()
            _uiState.update { it.copy(selectedCategoryId = categoryId) }
            loadPosts(isRefresh = true)
        }
    }

    fun selectFilter(filter: String) {
        if (_uiState.value.selectedFilter != filter) {
            searchJob?.cancel()
            _uiState.update { it.copy(selectedFilter = filter) }
            loadPosts(isRefresh = true)
        }
    }

    private fun unifiedSessionActive(): Boolean =
        unifiedOwner != null && session.isLoggedIn.value &&
            session.chatSessionGeneration.value == unifiedGeneration &&
            authRepository.getSavedUser()?.id == unifiedOwner

    internal fun openUnifiedSearch(seed: String) {
        closeUnifiedSearch()
        val owner = authRepository.getSavedUser()?.id?.takeIf(String::isNotBlank) ?: return
        if (!session.isLoggedIn.value) return
        unifiedOwner = owner
        unifiedGeneration = session.chatSessionGeneration.value
        _uiState.update { it.copy(unifiedSearch = UnifiedSearchState(query = seed.take(60))) }
    }

    internal fun closeUnifiedSearch() {
        unifiedTicket++
        unifiedJob?.cancel()
        unifiedJob = null
        unifiedOwner = null
        unifiedGeneration = -1
        _uiState.update { it.copy(unifiedSearch = null) }
    }

    internal fun setUnifiedQuery(value: String) {
        val state = _uiState.value.unifiedSearch ?: return
        val next = value.take(60)
        if (state.query == next) return
        unifiedTicket++
        unifiedJob?.cancel()
        _uiState.update { it.copy(unifiedSearch = UnifiedSearchState(query = next, kind = state.kind)) }
    }

    internal fun selectUnifiedKind(kind: String) {
        val state = _uiState.value.unifiedSearch ?: return
        if (kind !in unifiedKinds || kind == state.kind) return
        unifiedTicket++
        unifiedJob?.cancel()
        _uiState.update { it.copy(unifiedSearch = UnifiedSearchState(query = state.query, kind = kind)) }
        if (validUnifiedQuery(state.query)) runUnifiedSearch()
    }

    internal fun runUnifiedSearch(next: Boolean = false) {
        val state = _uiState.value.unifiedSearch ?: return
        if (!unifiedSessionActive()) { closeUnifiedSearch(); return }
        if (state.loading || state.context != null || !validUnifiedQuery(state.query)) return
        if (next && (state.kind == "all" || state.page !in 1..9 ||
                state.groups[state.kind]?.hasMore != true)) return
        val page = if (next) state.page + 1 else 1
        val query = state.query.trim()
        val ticket = ++unifiedTicket
        unifiedJob?.cancel()
        _uiState.update { it.copy(unifiedSearch = state.copy(
            groups = if (next) state.groups else emptyMap(), page = if (next) state.page else 0,
            loading = true, error = null)) }
        unifiedJob = viewModelScope.launch {
            postRepository.unifiedSearch(query, state.kind, page).collect { result ->
                currentCoroutineContext().ensureActive()
                if (ticket != unifiedTicket || !unifiedSessionActive()) return@collect
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> _uiState.update { value ->
                        value.copy(unifiedSearch = value.unifiedSearch?.let { mergeUnifiedResult(it, page, result.data) })
                    }
                    is Resource.Error -> _uiState.update { value ->
                        value.copy(unifiedSearch = value.unifiedSearch?.copy(loading = false, error = result.message))
                    }
                }
            }
        }
    }

    internal fun openUnifiedContext(hit: UnifiedSearchHit) {
        val state = _uiState.value.unifiedSearch ?: return
        if (!unifiedSessionActive()) { closeUnifiedSearch(); return }
        if (state.loading || hit.target !in listOf("group", "private") ||
            state.groups.values.none { group -> group.items.contains(hit) } ||
            !validUnifiedHit(hit.target, hit)) return
        val ticket = ++unifiedTicket
        unifiedJob?.cancel()
        _uiState.update { it.copy(unifiedSearch = state.copy(context = UnifiedSearchContext(hit))) }
        unifiedJob = viewModelScope.launch {
            postRepository.unifiedMessageContext(hit.target, hit.targetId, hit.id).collect { result ->
                currentCoroutineContext().ensureActive()
                if (ticket != unifiedTicket || !unifiedSessionActive()) return@collect
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> {
                        val rows = exactUnifiedContext(hit, result.data)
                        _uiState.update { value -> value.copy(unifiedSearch = value.unifiedSearch?.copy(
                            context = UnifiedSearchContext(hit, rows.orEmpty(), false,
                                if (rows == null) "原消息不可见或已删除" else null)
                        )) }
                    }
                    is Resource.Error -> _uiState.update { value ->
                        value.copy(unifiedSearch = value.unifiedSearch?.copy(
                            context = UnifiedSearchContext(hit, loading = false, error = result.message)))
                    }
                }
            }
        }
    }

    internal fun closeUnifiedContext() {
        unifiedTicket++
        unifiedJob?.cancel()
        _uiState.update { it.copy(unifiedSearch = it.unifiedSearch?.copy(context = null)) }
    }

    internal fun mayOpenUnifiedResult(hit: UnifiedSearchHit): Boolean =
        unifiedSessionActive() && _uiState.value.unifiedSearch?.groups?.values?.any { group ->
            group.items.contains(hit)
        } == true

    fun toggleSearch() {
        searchJob?.cancel()
        val newActive = !_uiState.value.isSearchActive
        _uiState.update { it.copy(isSearchActive = newActive) }
        if (!newActive && _uiState.value.searchQuery.isNotEmpty()) {
            _uiState.update { it.copy(searchQuery = "") }
            loadPosts(isRefresh = true)
        }
    }

    fun onSearchQueryChange(query: String) {
        val previous = feedKey()
        _uiState.update { it.copy(searchQuery = query,
            feedType = if (query.isNotBlank()) "recommend" else it.feedType) }
        if (previous == feedKey()) return
        searchJob?.cancel()
        // Do not let a response from the previous keyword paint the new one.
        feedOrder.next()
        postsJob?.cancel()
        val key = feedKey()
        val cached = feedCache.get(key, SystemClock.elapsedRealtime())
        activeFeedKey = null
        currentPage = 0
        _uiState.update {
            it.copy(posts = cached?.rows.orEmpty(), isLoading = cached == null,
                isRefreshing = false, isLoadingMore = false, isEndReached = cached?.endReached ?: false,
                errorMessage = null)
        }
        searchJob = viewModelScope.launch {
            delay(350)
            if (key == feedKey()) loadPosts(isRefresh = true)
        }
    }

    fun commitSearch(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isNotBlank()) {
            searchHistoryManager.addSearchQuery(trimmed)
        }
        _uiState.update { it.copy(searchQuery = trimmed,
            feedType = if (trimmed.isNotEmpty()) "recommend" else it.feedType) }
        // Enter may follow a completed debounce, not just one still in flight.
        // In either case keep this page and its scroll; refresh/retry remain explicit.
        if (needsSearchSubmission(activeFeedKey == feedKey(), postsJob?.isActive == true,
                currentPage, _uiState.value.errorMessage != null)) loadPosts(isRefresh = true)
    }

    fun removeSearchHistory(query: String) {
        searchHistoryManager.removeSearchQuery(query)
    }

    fun clearSearchHistory() {
        searchHistoryManager.clearHistory()
    }

    fun invalidateRemovedPost(id: String) {
        if (id.isBlank() || !session.isLoggedIn.value || observedGeneration != session.chatSessionGeneration.value) return
        if (!handledRemovals.add(id)) return
        if (handledRemovals.size > 64) handledRemovals.remove(handledRemovals.first())
        val state = _uiState.value
        val contained = state.posts.any { it.id == id }
        feedCache.clear()
        if (!contained && postsJob?.isActive != true) return
        feedOrder.next()
        postsJob?.cancel()
        currentPage = retainedPageAfterRemoval(currentPage, contained)
        _uiState.update { it.copy(posts = it.posts.filterNot { post -> post.id == id },
            isLoading = false, isLoadingMore = false, isRefreshing = false, errorMessage = null) }
        // A delete must not scroll a returned viewport to the top. Revisit one
        // overlapping offset page on future pagination instead of skipping a row.
        if (_uiState.value.posts.isEmpty() && !state.isEndReached) loadPosts(isRefresh = true)
    }

    fun refresh() {
        loadAnnouncement(force = true)
        loadPosts(isRefresh = true)
        loadCategories()
    }

    fun loadPosts(isRefresh: Boolean = true) {
        val key = feedKey()
        val switching = activeFeedKey != key
        if (!isRefresh && (switching || postsJob?.isActive == true)) return
        if (isRefresh) postsJob?.cancel()
        val ticket = feedOrder.next()
        if (switching) {
            activeFeedKey = key
            currentPage = 0
            nextCursor = null
            failedRefresh = false
            val now = SystemClock.elapsedRealtime()
            // Recent replies reflect live activity and must not restore a stale first page.
            val cached = if (key.criteria.sort == "recent_replies") null else feedCache.get(key, now)
            if (cached != null) {
                currentPage = 1
                nextCursor = cached.nextCursor
                _uiState.update {
                    it.copy(posts = cached.rows, isLoading = false, isRefreshing = !cached.fresh(now),
                        isLoadingMore = false, isEndReached = cached.endReached, errorMessage = null)
                }
                if (cached.fresh(now)) return
            } else {
                _uiState.update {
                    it.copy(posts = emptyList(), isLoading = true, isRefreshing = false,
                        isLoadingMore = false, isEndReached = false, errorMessage = null)
                }
            }
        }
        val requested = if (isRefresh) 1 else currentPage + 1
        val criteria = key.criteria
        _uiState.update {
            it.copy(
                isLoading = isRefresh && it.posts.isEmpty(),
                isRefreshing = isRefresh && it.posts.isNotEmpty(),
                isLoadingMore = !isRefresh,
                errorMessage = null
            )
        }
        postsJob = viewModelScope.launch {
            val flow = postRepository.homeFeedPage(requested, pageSize,
                criteria.feedType == "following", criteria.sort, criteria.categoryId,
                criteria.query.ifEmpty { null }, if (isRefresh || criteria.sort != "recent_replies") null else nextCursor)
            flow.collect { result ->
                currentCoroutineContext().ensureActive()
                if (!feedOrder.isCurrent(ticket) || activeFeedKey != key || feedKey() != key) return@collect
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> {
                        currentPage = requested
                        val previous = if (isRefresh) emptyList() else _uiState.value.posts
                        val merged = mergeUnique(previous, result.data.rows) { row -> row.id }
                        nextCursor = result.data.nextCursor
                        val endReached = !result.data.hasMore || merged.size == previous.size
                        if (requested == 1 && criteria.sort != "recent_replies") {
                            feedCache.put(key, HomeFeedSnapshot(merged, endReached, SystemClock.elapsedRealtime(), nextCursor))
                        }
                        _uiState.update {
                            it.copy(
                                posts = merged, isLoading = false, isRefreshing = false, isLoadingMore = false,
                                isEndReached = endReached
                            )
                        }
                    }
                    is Resource.Error -> {
                        failedRefresh = isRefresh
                        _uiState.update {
                            it.copy(isLoading = false, isRefreshing = false, isLoadingMore = false, errorMessage = result.message)
                        }
                    }
                }
            }
        }
    }

    fun retryPosts() = loadPosts(isRefresh = failedRefresh)

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoading || state.isRefreshing || state.isLoadingMore || state.isEndReached ||
            state.errorMessage != null || state.posts.isEmpty() || searchJob?.isActive == true) return
        loadPosts(isRefresh = false)
    }

    private val likeErrors = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 1)
    val likeFailures: kotlinx.coroutines.flow.Flow<String> = likeErrors
    private val likes = top.deepcommunity.app.ui.post.PostLikeQueue()

    fun toggleLike(postId: String) {
        if (!likes.start(postId)) return
        feedCache.clear()
        val generation = session.chatSessionGeneration.value
        val currentPosts = _uiState.value.posts
        val updated = currentPosts.map { post ->
            if (post.id == postId) {
                val newLiked = !post.isLiked
                val newCount = if (newLiked) post.likeCount + 1 else (post.likeCount - 1).coerceAtLeast(0)
                post.copy(isLiked = newLiked, likeCount = newCount)
            } else post
        }
        _uiState.update { it.copy(posts = updated) }

        viewModelScope.launch {
            var confirmed = false
            postRepository.toggleLike(postId).collect { result ->
                if (generation != session.chatSessionGeneration.value) return@collect
                feedCache.clear()
                when (result) {
                    is Resource.Success -> {
                        val likeResp = result.data
                        if (likeResp != null) {
                            confirmed = true
                            val calibrated = _uiState.value.posts.map {
                                if (it.id == postId) {
                                    it.copy(isLiked = likeResp.isLiked, likeCount = likeResp.likeCount)
                                } else it
                            }
                            _uiState.update { it.copy(posts = calibrated) }
                        }
                    }
                    is Resource.Error -> {
                        likeErrors.tryEmit("点赞未确认，请刷新核对：" + result.message)
                        val original = currentPosts.firstOrNull { it.id == postId }
                        if (original != null) _uiState.update { state ->
                            state.copy(posts = state.posts.map {
                                if (it.id == postId) it.copy(isLiked = original.isLiked, likeCount = original.likeCount) else it
                            })
                        }
                    }
                    else -> {}
                }
            }
            if (likes.finish(postId, confirmed && generation == session.chatSessionGeneration.value)) toggleLike(postId)
        }
    }
}
