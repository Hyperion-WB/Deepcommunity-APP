package top.deepcommunity.app.ui.post

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.DraftItemDto
import top.deepcommunity.app.data.repository.PostRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface CreatePostEvent {
    data class ShowToast(val message: String) : CreatePostEvent
}

@HiltViewModel
class CreatePostViewModel @Inject constructor(
    private val postRepository: PostRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<CreatePostEvent>()
    val eventFlow: SharedFlow<CreatePostEvent> = _eventFlow.asSharedFlow()

    init { loadCategories() }

    fun loadCategories() {
        if (_uiState.value.loadingCategories) return
        viewModelScope.launch {
            postRepository.getCategories().collect { result ->
                _uiState.update { state ->
                    when (result) {
                        is Resource.Loading -> state.copy(loadingCategories = true, categoryError = null)
                        is Resource.Error -> state.copy(loadingCategories = false, categoryError = result.message)
                        is Resource.Success -> {
                            val categories = result.data.filterNot { it.slug == "share" || it.name == "好文分享" }
                            val general = categories.firstOrNull { it.slug == "general" || it.name == "综合交流" }
                            state.copy(categories = categories, loadingCategories = false,
                                categoryId = state.categoryId ?: general?.id?.takeIf { state.currentDraftId == null })
                        }
                    }
                }
            }
        }
    }

    fun setCategory(id: Int) { _uiState.update { it.copy(categoryId = id, categoryChanged = true) } }
    fun setTags(text: String) { _uiState.update { it.copy(tagsText = text) } }
    fun setDeclaration(value: String) { _uiState.update { it.copy(declaration = value) } }
    fun setMaxChoices(value: Int) { _uiState.update { it.copy(pollMaxChoices = value) } }
    fun setDuration(days: Int) { _uiState.update { it.copy(pollDays = days) } }

    fun onTitleChange(text: String) {
        _uiState.update { it.copy(title = text) }
    }

    fun onContentChange(text: String) {
        _uiState.update { it.copy(content = text) }
    }

    /** A local editor operation. The only publishing/saving paths remain explicit buttons. */
    internal fun importSharedText(text: String, appendConfirmed: Boolean): Boolean {
        _uiState.update { state ->
            state.importSharedText(text, appendConfirmed) ?: return false
        }
        toast(if (appendConfirmed) "分享内容已追加到正文" else "分享内容已填入正文")
        return true
    }

    // 随帖投票逻辑
    fun toggleAttachPoll(enable: Boolean) {
        _uiState.update { it.copy(attachPoll = enable) }
    }

    fun onPollTitleChange(title: String) {
        _uiState.update { it.copy(pollTitle = title) }
    }

    fun onPollOptionChange(index: Int, text: String) {
        val currentList = _uiState.value.pollOptions.toMutableList()
        if (index in currentList.indices) {
            currentList[index] = text
            _uiState.update { it.copy(pollOptions = currentList) }
        }
    }

    fun addPollOption() {
        val currentList = _uiState.value.pollOptions.toMutableList()
        if (currentList.size < 8) {
            currentList.add("")
            _uiState.update { it.copy(pollOptions = currentList) }
        }
    }

    fun removePollOption(index: Int) {
        val currentList = _uiState.value.pollOptions.toMutableList()
        if (currentList.size > 2 && index in currentList.indices) {
            currentList.removeAt(index)
            _uiState.update { it.copy(pollOptions = currentList) }
        }
    }

    fun togglePollIsMultiple(isMultiple: Boolean) {
        _uiState.update { it.copy(pollIsMultiple = isMultiple, pollMaxChoices = it.pollMaxChoices.coerceAtLeast(2)) }
    }

    fun toggleDraftsSheet(show: Boolean) {
        _uiState.update { it.copy(showDraftsSheet = show) }
        if (show) loadDrafts()
    }

    fun loadDrafts() {
        if (_uiState.value.loadingDrafts) return
        viewModelScope.launch {
            postRepository.getDrafts().collect { result ->
                _uiState.update {
                    when (result) {
                        is Resource.Loading -> it.copy(loadingDrafts = true, draftError = null)
                        is Resource.Error -> it.copy(loadingDrafts = false, draftError = result.message)
                        is Resource.Success -> it.copy(loadingDrafts = false, drafts = result.data)
                    }
                }
            }
        }
    }

    private fun toast(text: String) {
        viewModelScope.launch { _eventFlow.emit(CreatePostEvent.ShowToast(text)) }
    }

    fun saveAsDraft() {
        val state = _uiState.value
        if (state.busy) return
        state.validationError(publish = false)?.let { return toast(it) }
        _uiState.update { it.copy(isSavingDraft = true) }
        viewModelScope.launch {
            postRepository.saveDraft(state.draftRequest()).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isSavingDraft = true) }
                    is Resource.Success -> {
                        _uiState.update { it.copy(currentDraftId = result.data.draftId, isSavingDraft = false) }
                        toast("草稿已保存到云端")
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSavingDraft = false) }
                        toast(result.message)
                    }
                }
            }
        }
    }

    fun applyDraft(draft: DraftItemDto) {
        if (_uiState.value.busy) return
        if (draft.book != null || draft.bookId != null || draft.postType != "post" || draft.categoryName == "好文分享") {
            toggleDraftsSheet(false)
            return toast("请在网页专用编辑器打开这份草稿，以保留作品信息")
        }
        _uiState.update { it.restore(draft) }
    }

    fun removeImage(index: Int) {
        val list = _uiState.value.imageUrls.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _uiState.update { it.copy(imageUrls = list) }
        }
    }

    fun uploadSelectedImage(uri: Uri) {
        if (_uiState.value.busy || _uiState.value.imageUrls.size >= 10) return
        _uiState.update { it.copy(isUploadingImage = true) }
        viewModelScope.launch {
            try {
                val part = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val mime = resolver.getType(uri) ?: "image/jpeg"
                    val suffix = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
                    val body = object : RequestBody() {
                        override fun contentType() = mime.toMediaTypeOrNull()

                        override fun writeTo(sink: BufferedSink) {
                            val input = try {
                                resolver.openInputStream(uri)
                            } catch (e: SecurityException) {
                                throw java.io.IOException("无法访问所选图片，请重新选择", e)
                            } ?: throw java.io.IOException("无法读取图片")
                            input.source().use { sink.writeAll(it) }
                        }
                    }
                    MultipartBody.Part.createFormData("file", "photo.$suffix", body)
                }
                postRepository.uploadImage(part).collect { result ->
                    when (result) {
                        is Resource.Loading -> Unit
                        is Resource.Success -> _uiState.update { it.copy(imageUrls = it.imageUrls + result.data) }
                        is Resource.Error -> toast(result.message)
                    }
                }
            } catch (e: java.io.IOException) {
                toast("读取图片失败")
            } catch (e: SecurityException) {
                toast("无法访问所选图片，请重新选择")
            } catch (e: IllegalArgumentException) {
                toast("图片不可用，请重新选择")
            } finally {
                _uiState.update { it.copy(isUploadingImage = false) }
            }
        }
    }

    fun submitPost() {
        val state = _uiState.value
        if (state.busy) return
        state.validationError(publish = true)?.let { return toast(it) }
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            postRepository.createPost(state.publishRequest(), state.currentDraftId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isSubmitting = true) }
                    is Resource.Success -> _uiState.update { it.copy(isSubmitting = false, postSubmitted = true) }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        toast(result.message)
                    }
                }
            }
        }
    }
}
