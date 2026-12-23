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
import top.deepcommunity.app.data.model.BookWritingDraft
import top.deepcommunity.app.data.model.DraftItemDto
import top.deepcommunity.app.data.repository.PostRepository
import top.deepcommunity.app.data.repository.WorkAuthoringRepository
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface CreatePostEvent {
    data class ShowToast(val message: String) : CreatePostEvent
}

@HiltViewModel
class CreatePostViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val workRepository: WorkAuthoringRepository,
    private val tokenManager: top.deepcommunity.app.core.network.TokenManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<CreatePostEvent>()
    val eventFlow: SharedFlow<CreatePostEvent> = _eventFlow.asSharedFlow()

    private var workEntryInitialized = false
    private var linkedDraftAttempted: String? = null

    init { loadCategories() }

    fun startWritingWork(bookId: String?) {
        if (workEntryInitialized) return
        workEntryInitialized = true
        val chapter = !bookId.isNullOrBlank()
        _uiState.update { state ->
            if (state.bookDraft != null) state
            else state.copy(bookDraft = BookWritingDraft(
                kind = if (chapter) "chapter" else "short",
                bookId = bookId?.takeIf(String::isNotBlank),
                requestId = UUID.randomUUID().toString(),
            ))
        }
        if (chapter) loadAuthorSerials()
    }

    fun chooseWorkKind(kind: String) {
        if (kind !in listOf("short", "long", "chapter")) return
        editWork { it.copy(kind = kind) }
        if (kind == "chapter" && !_uiState.value.serialsLoaded) loadAuthorSerials()
    }

    fun loadAuthorSerials() {
        if (_uiState.value.loadingSerials || _uiState.value.bookDraft == null) return
        _uiState.update { it.copy(loadingSerials = true, serialsError = null, serialsLoaded = false) }
        viewModelScope.launch {
            when (val response = workRepository.mySerials()) {
                is Resource.Success -> _uiState.update { it.copy(authorSerials = response.data,
                    loadingSerials = false, serialsLoaded = true) }
                is Resource.Error -> _uiState.update { it.copy(loadingSerials = false, serialsError = response.message) }
                Resource.Loading -> _uiState.update { it.copy(loadingSerials = false) }
            }
        }
    }

    fun chooseAuthorSerial(id: String) {
        val state = _uiState.value
        if (!state.serialsLoaded || state.authorSerials.none { it.id == id && !it.completed }) return
        editWork { it.copy(bookId = id) }
    }

    private fun editWork(change: (BookWritingDraft) -> BookWritingDraft) {
        _uiState.update { state ->
            val work = state.bookDraft
            if (state.busy || work == null) state else state.copy(bookDraft = change(work))
        }
    }

    fun setBookTitle(title: String) = editWork { it.copy(title = title.take(100)) }
    fun setBookDescription(value: String) = editWork { it.copy(description = value.take(500)) }
    fun setBookSource(value: String) = editWork { it.copy(sourceType = value, sourceAck = false) }
    fun setBookSourceNote(value: String) = editWork { it.copy(sourceNote = value.take(500), sourceAck = false) }
    fun setBookSourceAck(value: Boolean) = editWork { it.copy(sourceAck = value) }
    fun clearBookCover() = editWork { it.copy(coverImage = null) }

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
                            val share = result.data.firstOrNull { it.slug == "share" }
                            state.copy(categories = categories, shareCategoryId = share?.id, loadingCategories = false,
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

    fun openLinkedDraft(id: String) {
        if (linkedDraftAttempted == id || _uiState.value.hasContent || !tokenManager.isLoggedIn.value) return
        linkedDraftAttempted = id
        val generation = tokenManager.chatSessionGeneration.value
        viewModelScope.launch {
            postRepository.getDrafts().collect { result ->
                if (!tokenManager.isLoggedIn.value || tokenManager.chatSessionGeneration.value != generation) return@collect
                when (result) {
                    is Resource.Success -> {
                        val draft = result.data.firstOrNull { it.id == id }
                        when {
                            draft == null -> toast("找不到这份草稿，可打开草稿箱核对")
                            _uiState.value.hasContent || _uiState.value.busy -> {
                                toast("已保留正在编辑的内容，可从草稿箱打开目标草稿")
                            }
                            else -> applyDraft(draft)
                        }
                    }
                    is Resource.Error -> toast("草稿加载失败，可从草稿箱重试")
                    else -> Unit
                }
            }
        }
    }

    fun applyDraft(draft: DraftItemDto) {
        if (_uiState.value.busy) return
        // Already-linked withdrawn chapters and other specialized drafts use the
        // website's separate republish flow; do not convert them into new chapters.
        if (draft.bookId != null || draft.postType != "post" || (draft.book == null && draft.categoryName == "好文分享")) {
            toggleDraftsSheet(false)
            return toast("请在网页专用编辑器打开这份草稿，以保留原作品归属")
        }
        _uiState.update { it.restore(draft) }
        if (draft.book?.kind == "chapter") loadAuthorSerials()
    }

    fun removeImage(index: Int) {
        val list = _uiState.value.imageUrls.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _uiState.update { it.copy(imageUrls = list) }
        }
    }

    fun uploadSelectedImage(uri: Uri, cover: Boolean = false, ownedPreviewFile: java.io.File? = null) {
        val state = _uiState.value
        if (state.busy || (!cover && state.imageUrls.size >= 10) ||
            (cover && (state.bookDraft == null || state.bookDraft.kind == "chapter"))) {
            ownedPreviewFile?.delete()
            return
        }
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
                        is Resource.Success -> {
                            if (cover && result.data.isBlank()) toast("上传未返回封面地址，请重试")
                            else _uiState.update { current ->
                                if (cover) current.copy(bookDraft = current.bookDraft?.copy(coverImage = result.data))
                                else current.copy(imageUrls = current.imageUrls + result.data)
                            }
                        }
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
                ownedPreviewFile?.delete()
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
