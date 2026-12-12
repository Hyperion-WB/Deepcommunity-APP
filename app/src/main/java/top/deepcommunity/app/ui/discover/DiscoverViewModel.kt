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
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true) }
                    is Resource.Success -> _uiState.update { it.copy(categories = result.data, isLoading = false) }
                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty() && _uiState.value.selectedCategory == null) {
            _uiState.update { it.copy(posts = emptyList(), isPostsLoading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(320)
            fetchFilteredPosts()
        }
    }

    fun selectCategory(category: CategoryDto?) {
        _uiState.update { it.copy(selectedCategory = category) }
        if (category == null && _uiState.value.searchQuery.isBlank()) {
            _uiState.update { it.copy(posts = emptyList(), isPostsLoading = false) }
        } else {
            viewModelScope.launch {
                fetchFilteredPosts()
            }
        }
    }

    fun clearFilter() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                searchQuery = "",
                selectedCategory = null,
                posts = emptyList(),
                isPostsLoading = false
            )
        }
    }

    private suspend fun fetchFilteredPosts() {
        val state = _uiState.value
        val q = state.searchQuery.trim().ifBlank { null }
        val catId = state.selectedCategory?.id
        postRepository.getPosts(
            page = 1,
            size = 20,
            sortBy = "latest",
            categoryId = catId,
            query = q
        ).collect { result ->
            when (result) {
                is Resource.Loading -> _uiState.update { it.copy(isPostsLoading = true, errorMessage = null) }
                is Resource.Success -> _uiState.update { it.copy(posts = result.data, isPostsLoading = false) }
                is Resource.Error -> _uiState.update { it.copy(isPostsLoading = false, errorMessage = result.message) }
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
