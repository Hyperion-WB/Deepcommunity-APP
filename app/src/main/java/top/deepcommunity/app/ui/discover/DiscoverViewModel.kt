package top.deepcommunity.app.ui.discover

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
import top.deepcommunity.app.data.model.CategoryDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.repository.PostRepository
import top.deepcommunity.app.data.repository.UserRepository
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
    val errorMessage: String? = null
)

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadCategories()
    }

    fun loadCategories() {
        viewModelScope.launch {
            postRepository.getCategories().collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true, categoriesError = null) }
                    is Resource.Success -> _uiState.update { it.copy(categories = result.data, isLoading = false) }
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
        searchJob?.cancel()
        val active = state.searchQuery.isNotBlank() || state.selectedCategory != null
        _uiState.value = state.copy(
            posts = emptyList(), page = 0, total = null, hasMore = false,
            isPostsLoading = active, errorMessage = null
        )
        if (active) fetch(debounce)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isPostsLoading || (!state.hasMore && state.errorMessage == null)) return
        fetch(false)
    }

    private fun fetch(debounce: Boolean) {
        val state = _uiState.value
        val next = state.page + 1
        _uiState.update { it.copy(isPostsLoading = true, errorMessage = null) }
        searchJob = viewModelScope.launch {
            if (debounce) delay(320)
            postRepository.discover(
                next, state.selectedCategory?.id, state.searchQuery.trim().ifBlank { null },
                state.sort, state.range
            ).collect { result ->
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> _uiState.update {
                        it.copy(
                            posts = (it.posts + result.data.items).distinctBy { row -> row.id },
                            page = next, total = result.data.total, hasMore = result.data.hasMore,
                            isPostsLoading = false
                        )
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(isPostsLoading = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun checkIn(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            userRepository.checkIn().collect { res ->
                when (res) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> onResult(true, res.data)
                    is Resource.Error -> onResult(false, res.message)
                }
            }
        }
    }
}
