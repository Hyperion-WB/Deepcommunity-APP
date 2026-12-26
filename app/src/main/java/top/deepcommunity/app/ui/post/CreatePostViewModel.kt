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
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.core.network.awaitValidatedNetwork
import top.deepcommunity.app.data.repository.EditorWriteRepository
import top.deepcommunity.app.data.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface CreatePostEvent {
    data class ShowToast(val message: String) : CreatePostEvent
    data class ManualCheck(val receiptId: String, val message: String) : CreatePostEvent
}

@HiltViewModel
class CreatePostViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val workRepository: WorkAuthoringRepository,
    private val editorWrites: EditorWriteRepository,
    private val auth: AuthRepository,
    private val saved: SavedStateHandle,
    private val tokenManager: top.deepcommunity.app.core.network.TokenManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<CreatePostEvent>()
    val eventFlow: SharedFlow<CreatePostEvent> = _eventFlow.asSharedFlow()

    private var workEntryInitialized = false
    private var linkedDraftAttempted: String? = null

    private var pending = EditorWriteTicket.restore(saved.get<ArrayList<String>>("editor.write.receipt"))
    // Never persist the payload. It exists already in the editor and is needed only to
    // distinguish an explicit retry from edits made while the original response was lost.
    private var sentPayload: Any? = null
    private var checkJob: Job? = null
    private var writeJob: Job? = null

    init {
        loadCategories()
        viewModelScope.launch {
            var seenGeneration: Long? = null
            tokenManager.chatSessionGeneration.collect { generation ->
                if (seenGeneration != null && seenGeneration != generation) {
                    checkJob?.cancel(); writeJob?.cancel()
                    clearTicket()
                    // Private text and an in-flight completion cannot follow an account switch.
                    _uiState.value = CreatePostUiState()
                    workEntryInitialized = false
                    linkedDraftAttempted = null
                    loadCategories()
                }
                seenGeneration = generation
            }
        }
        pending?.takeIf { it.owner == auth.getSavedUser()?.id }?.let { scheduleCheck(it, EditorSession(tokenManager.chatSessionGeneration.value)) }
    }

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

    fun saveAsDraft() = startEditorWrite(EditorWriteKind.SAVE_DRAFT)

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

    fun submitPost() = startEditorWrite(EditorWriteKind.PUBLISH)

    private fun current(owner: String, s: EditorSession) = tokenManager.isLoggedIn.value &&
        tokenManager.chatSessionGeneration.value == s.generation && auth.getSavedUser()?.id == owner

    private fun payload(state: CreatePostUiState, kind: EditorWriteKind): Any =
        if (kind == EditorWriteKind.PUBLISH) state.publishRequest() else state.draftRequest()

    private fun clearTicket() {
        pending = null
        sentPayload = null
        saved.remove<ArrayList<String>>("editor.write.receipt")
    }

    private fun keepTicket(t: EditorWriteTicket, value: Any) {
        pending = t
        sentPayload = value
        saved["editor.write.receipt"] = t.pack()
    }

    private fun startEditorWrite(kind: EditorWriteKind) {
        val state = _uiState.value
        if (state.busy) return
        val owner = auth.getSavedUser()?.id ?: return toast("请先登录后再提交")
        val session = EditorSession(tokenManager.chatSessionGeneration.value)
        if (!current(owner, session)) return
        if (pending?.owner != null && pending?.owner != owner) clearTicket()
        val old = pending
        if (old == null) state.validationError(publish = kind == EditorWriteKind.PUBLISH)?.let { return toast(it) }
        checkJob?.cancel()
        _uiState.update { it.copy(isSubmitting = kind == EditorWriteKind.PUBLISH, isSavingDraft = kind == EditorWriteKind.SAVE_DRAFT) }
        writeJob = viewModelScope.launch {
            try {
                val value = payload(state, kind)
                val isNewOrdinary = state.bookDraft == null && state.currentDraftId == null
                val ticket: EditorWriteTicket? = if (old != null) {
                    // A second tap first checks the old server receipt. Only a known-capable
                    // service may receive the identical payload and the original UUID again.
                    val outcome = checkTicket(old, session)
                    if (!current(owner, session) || pending != old) return@launch
                    if (outcome != EditorReconcile.CHECKED_MISSING) {
                        presentChecked(old, outcome)
                        return@launch
                    }
                    if (sentPayload == null || old.kind != kind || sentPayload != value) {
                        // No old payload is reconstructed (including after process death).
                        offerManualCheck(old)
                        return@launch
                    }
                    if (payload(_uiState.value, kind) != value) return@launch
                    old
                } else if (isNewOrdinary) {
                    val supported = editorWrites.supports(session)
                    if (!current(owner, session)) return@launch
                    EditorWriteTicket(owner, UUID.randomUUID().toString(), kind, supported)
                        .also { keepTicket(it, value) }
                } else null

                if (!current(owner, session)) return@launch
                val result: Resource<*> = if (kind == EditorWriteKind.PUBLISH)
                    editorWrites.publish(state.publishRequest().copy(requestId = ticket?.id), state.currentDraftId, session)
                else editorWrites.save(state.draftRequest().copy(requestId = ticket?.id), session)
                if (!current(owner, session)) return@launch
                when (result) {
                    is Resource.Success -> {
                        // Legacy servers may accept the write but generate their own ID.
                        // A valid HTTP success is still authoritative in that case.
                        val returnedId = when (val body = result.data) {
                            is top.deepcommunity.app.data.model.PostItemDto -> body.id
                            is top.deepcommunity.app.data.model.DraftSaved -> body.draftId
                            else -> null
                        }
                        if (returnedId.isNullOrBlank() || (ticket?.supportedAtSend == true && returnedId != ticket.id)) {
                            uncertain(ticket, session, kind, state, owner)
                        } else {
                            val same = payload(_uiState.value, kind) == value
                            clearTicket()
                            if (kind == EditorWriteKind.SAVE_DRAFT) {
                                _uiState.update { it.copy(currentDraftId = returnedId) }
                                toast(if (same) "草稿已保存到云端" else "提交时的草稿已保存，后续编辑尚未保存")
                            } else if (same) _uiState.update { it.copy(postSubmitted = true) }
                            else toast("提交时的版本已发布，发布后的编辑仍留在这里")
                        }
                    }
                    is Resource.Error -> if (isDefiniteEditorRejection(result.code)) {
                        clearTicket(); toast(result.message)
                    } else uncertain(ticket, session, kind, state, owner)
                    Resource.Loading -> uncertain(ticket, session, kind, state, owner)
                }
            } finally {
                if (current(owner, session)) _uiState.update { it.copy(isSubmitting = false, isSavingDraft = false) }
            }
        }
    }

    private fun uncertain(t: EditorWriteTicket?, session: EditorSession, kind: EditorWriteKind, state: CreatePostUiState, owner: String) {
        if (t != null) {
            toast("提交结果待核对，编辑内容已保留，不会自动重发")
            scheduleCheck(t, session)
        } else {
            toast(if (kind == EditorWriteKind.PUBLISH) "发布结果待核对，正文仍在。请先查看自己的帖子或作品，不要立即重发。"
                else "保存结果待核对，正文仍在。请先查看云端草稿。")
            val knownId = state.currentDraftId ?: state.bookDraft?.requestId
            if (kind == EditorWriteKind.PUBLISH && knownId != null) {
                checkJob?.cancel()
                checkJob = viewModelScope.launch {
                    delay(800)
                    if (awaitValidatedNetwork(context) && current(owner, session) &&
                        editorWrites.knownPublished(knownId, owner, session) && current(owner, session))
                        toast("已核对：原编号的帖子已发布。当前编辑已保留，没有再次发布。")
                }
            }
        }
    }

    private suspend fun checkTicket(t: EditorWriteTicket, session: EditorSession): EditorReconcile {
        if (!current(t.owner, session)) return EditorReconcile.UNKNOWN
        val (http, receipt) = editorWrites.receipt(t.id, session)
        // A plain 404 on an older server is never proof that the write did not happen.
        val capable = http == 404 && t.supportedAtSend && editorWrites.supports(session)
        return t.classify(http, receipt, capable)
    }

    private fun scheduleCheck(t: EditorWriteTicket, session: EditorSession) {
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            delay(800)
            if (!awaitValidatedNetwork(context) || !current(t.owner, session) || pending != t) return@launch
            val checked = checkTicket(t, session)
            if (current(t.owner, session) && pending == t) presentChecked(t, checked)
        }
    }

    private fun offerManualCheck(t: EditorWriteTicket) {
        val where = if (t.kind == EditorWriteKind.PUBLISH) "自己的帖子" else "云端草稿箱"
        viewModelScope.launch {
            _eventFlow.emit(CreatePostEvent.ManualCheck(t.id,
                "上次提交结果未知。请先查看${where}，确认后可解除待核对；不会重新发送。"))
        }
    }

    fun acknowledgeManualCheck(id: String) {
        val t = pending ?: return
        if (t.id != id || t.owner != auth.getSavedUser()?.id || !tokenManager.isLoggedIn.value || _uiState.value.busy) return
        checkJob?.cancel()
        clearTicket()
        toast("已解除待核对，正文仍在。没有重新提交。")
    }

    private fun presentChecked(t: EditorWriteTicket, result: EditorReconcile) {
        val same = sentPayload != null && sentPayload == payload(_uiState.value, t.kind)
        when (result) {
            EditorReconcile.PUBLISHED -> {
                clearTicket()
                if (same) _uiState.update { it.copy(postSubmitted = true) }
                else toast("已核对：原帖子已发布，当前编辑未改动")
            }
            EditorReconcile.SAVED -> {
                clearTicket()
                if (same) _uiState.update { it.copy(currentDraftId = t.id) }
                toast(if (same) "已核对：这份草稿已保存到云端" else "原草稿已保存，可在草稿箱查看；当前编辑未改动")
            }
            EditorReconcile.CHANGED -> {
                clearTicket()
                toast("原记录的状态已变化，请先在自己的帖子或草稿箱核对；本次未发送")
            }
            EditorReconcile.CHECKED_MISSING -> toast("暂未查到回执；保留原文时可再次点击原操作，沿用同一编号")
            EditorReconcile.UNKNOWN -> offerManualCheck(t)
        }
    }
}
