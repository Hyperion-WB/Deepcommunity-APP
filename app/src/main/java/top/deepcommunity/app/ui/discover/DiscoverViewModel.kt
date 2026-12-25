package top.deepcommunity.app.ui.discover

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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.RetainedPageCache
import top.deepcommunity.app.core.common.retainedPageAfterRemoval
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.model.CategoryDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.repository.PostRepository
import javax.inject.Inject

data class DiscoverUiState(
    val categories: List<CategoryDto> = emptyList(),
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val selectedCategory: CategoryDto? = null,
    val posts: List<PostItemDto> = emptyList(),
    val isPostsLoading: Boolean = false,
    val page: Int = 0,
    val total: Int? = null,
    val hasMore: Boolean = false,
    val sort: String = "latest",
    val range: String? = null,
    val categoriesError: String? = null,
    val errorMessage: String? = null,
    val restoredIndex: Int = 0,
    val restoredOffset: Int = 0,
)

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val tokens: TokenManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var categoryJob: Job? = null
    private var requestRevision = 0L
    private val sessionAtOpen = tokens.chatSessionGeneration.value
    private data class Criteria(val generation: Long, val category: Int?, val query: String, val sort: String, val range: String?)
    private data class Results(val posts: List<PostItemDto>, val page: Int, val total: Int?, val more: Boolean)
    private val cache = RetainedPageCache<Criteria, Results>()
    private val anchors = LinkedHashMap<Criteria, Pair<Int, Int>>(4, .75f, true)

    fun recordScrollAnchor(expected: DiscoverUiState, index: Int, offset: Int) {
        val state = _uiState.value
        if (!live() || criteria(expected) != criteria(state) || (active(state) && state.posts.isEmpty())) return
        anchors[criteria(state)] = index.coerceAtLeast(0) to offset.coerceAtLeast(0)
        while (anchors.size > 5) anchors.remove(anchors.keys.first())
    }

    private fun live() = tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == sessionAtOpen
    private fun criteria(state: DiscoverUiState) = Criteria(sessionAtOpen, state.selectedCategory?.id,
        state.searchQuery.trim(), state.sort, state.range)
    private fun active(state: DiscoverUiState) = state.searchQuery.isNotBlank() || state.selectedCategory != null

    init {
        loadCategories()
        viewModelScope.launch {
            tokens.chatSessionGeneration.collect {
                if (!live()) {
                    ++requestRevision
                    searchJob?.cancel()
                    categoryJob?.cancel()
                    cache.clear()
                    anchors.clear()
                    _uiState.value = DiscoverUiState()
                }
            }
        }
    }

    fun loadCategories() {
        if (!live() || categoryJob?.isActive == true) return
        categoryJob = viewModelScope.launch {
            postRepository.getCategories().collect { result ->
                currentCoroutineContext().ensureActive()
                if (!live()) return@collect
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true, categoriesError = null) }
                    is Resource.Success -> _uiState.update { it.copy(categories = result.data, isLoading = false, categoriesError = null) }
                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, categoriesError = result.message) }
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        val state = _uiState.value
        val sort = if (query.isBlank() && state.sort == "relevance") "latest" else state.sort
        start(state.copy(searchQuery = query, sort = sort), debounce = true)
    }

    fun selectCategory(category: CategoryDto?) = start(_uiState.value.copy(selectedCategory = category))

    fun sortBy(value: String) = start(_uiState.value.copy(sort = value))

    fun timeRange(value: String?) = start(_uiState.value.copy(range = value))

    fun clearFilter() = start(_uiState.value.copy(
        selectedCategory = null, searchQuery = "", sort = "latest", range = null
    ))

    private fun start(state: DiscoverUiState, debounce: Boolean = false) {
        if (!live()) return
        val key = criteria(state)
        if (key == criteria(_uiState.value)) {
            // Typing whitespace or tapping an already-selected chip must not
            // cancel the request or drop the list and its restored position.
            _uiState.update { it.copy(searchQuery = state.searchQuery, selectedCategory = state.selectedCategory) }
            return
        }
        ++requestRevision
        searchJob?.cancel()
        val active = active(state)
        val saved = if (active) cache.get(key, SystemClock.elapsedRealtime()) else null
        val anchor = if (saved != null || !active) anchors[key] else null
        _uiState.value = state.copy(
            restoredIndex = anchor?.first?.let { if (saved != null) it.coerceAtMost(saved.posts.size + 1) else it } ?: 0,
            restoredOffset = anchor?.second ?: 0,
            posts = saved?.posts.orEmpty(), page = saved?.page ?: 0, total = saved?.total, hasMore = saved?.more ?: false,
            isPostsLoading = active && saved == null, errorMessage = null
        )
        if (active && saved == null) fetch(debounce)
    }

    fun invalidateRemovedPost(id: String) {
        if (!live() || id.isBlank()) return
        cache.clear()
        anchors.clear()
        val state = _uiState.value
        val contained = state.posts.any { it.id == id }
        ++requestRevision
        searchJob?.cancel()
        _uiState.update { it.copy(posts = it.posts.filterNot { row -> row.id == id },
            page = retainedPageAfterRemoval(it.page, contained),
            total = it.total?.let { total -> if (contained) (total - 1).coerceAtLeast(0) else total },
            isPostsLoading = false, errorMessage = null) }
        // The current data remains on screen. Only restart an interrupted initial
        // request (or an empty overlapping page); otherwise pagination resumes naturally.
        if (active(_uiState.value) && _uiState.value.posts.isEmpty() && (state.hasMore || state.isPostsLoading)) fetch(false)
    }

    fun loadMore() {
        val state = _uiState.value
        if (!live() || !active(state) || state.isPostsLoading || (!state.hasMore && state.errorMessage == null)) return
        fetch(false)
    }

    private fun fetch(debounce: Boolean) {
        if (!live()) return
        val state = _uiState.value
        val key = criteria(state)
        val revision = ++requestRevision
        val next = state.page + 1
        _uiState.update { it.copy(isPostsLoading = true, errorMessage = null) }
        searchJob = viewModelScope.launch {
            if (debounce) delay(320)
            postRepository.discover(next, key.category, key.query.ifBlank { null }, key.sort, key.range).collect { result ->
                currentCoroutineContext().ensureActive()
                if (!live() || revision != requestRevision || criteria(_uiState.value) != key) return@collect
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> {
                        val rows = (_uiState.value.posts + result.data.items).distinctBy { it.id }
                        val saved = Results(rows, next, result.data.total, result.data.hasMore)
                        cache.put(key, saved, rows.size, SystemClock.elapsedRealtime())
                        _uiState.update {
                            it.copy(posts = rows, page = next, total = saved.total, hasMore = saved.more,
                                isPostsLoading = false)
                        }
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(isPostsLoading = false, errorMessage = result.message)
                    }
                }
            }
        }
    }
}
