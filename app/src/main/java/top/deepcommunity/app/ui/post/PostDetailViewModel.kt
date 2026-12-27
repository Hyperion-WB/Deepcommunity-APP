package top.deepcommunity.app.ui.post

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.model.ArticleCollectionPickerState
import top.deepcommunity.app.data.model.ArticleCollectionTarget
import top.deepcommunity.app.data.model.ArticleCollectionWrite
import top.deepcommunity.app.data.model.permits
import top.deepcommunity.app.data.model.CommentDto
import top.deepcommunity.app.data.model.CreateCommentRequest
import top.deepcommunity.app.data.model.OfficialStickerCatalog
import top.deepcommunity.app.data.model.commentImagePath
import top.deepcommunity.app.data.model.uploadedPhotoPath
import top.deepcommunity.app.data.model.validationError
import top.deepcommunity.app.data.model.PollDetailDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.model.QaQuestionStateDto
import top.deepcommunity.app.data.model.ReactionSummaryDto
import top.deepcommunity.app.data.model.StickerItemDto
import top.deepcommunity.app.data.repository.AuthRepository
import top.deepcommunity.app.data.repository.ChatRepository
import top.deepcommunity.app.data.repository.PersonalStickerRepository
import top.deepcommunity.app.ui.stickers.StickerShelf
import top.deepcommunity.app.data.repository.PostRepository
import top.deepcommunity.app.data.repository.PostCollectionRepository
import top.deepcommunity.app.data.repository.UserRepository
import java.util.UUID
import javax.inject.Inject

data class PostDetailUiState(
    val post: PostItemDto? = null,
    val comments: List<CommentDto> = emptyList(),
    val commentPage: Int = 0,
    val hasMoreComments: Boolean = false,
    val loadingComments: Boolean = false,
    val loadingReplies: Set<String> = emptySet(),
    val commentsError: String? = null,
    val commentAnchor: CommentAnchorState? = null,
    val poll: PollDetailDto? = null,
    val selectedOptionIds: Set<Int> = emptySet(),
    val isVoting: Boolean = false,
    val collectPending: Boolean = false,
    val collectReceipt: Long = 0,
    val collectionPicker: ArticleCollectionPickerState? = null,
    val isLoading: Boolean = false,
    val isSendingComment: Boolean = false,
    val isUploadingCommentImage: Boolean = false,
    val commentInput: String = "",
    val replyingToCommentId: String? = null,
    val replyingToAuthorName: String? = null,
    val showStickerPanel: Boolean = false,
    val stickerTab: Int = 0,
    val officialStickers: Resource<OfficialStickerCatalog>? = null,
    val attachedImageUrl: String? = null,
    val attachedImageKind: String? = null, // "photo" 或 "sticker"
    val qaState: QaQuestionStateDto? = null,
    val postReactions: ReactionSummaryDto = ReactionSummaryDto(),
    val commentReactions: Map<String, ReactionSummaryDto> = emptyMap(),
    val isRemovingPost: Boolean = false,
    val postRemoved: Boolean = false,
    val postLikes: PostLikesState? = null,
    val errorMessage: String? = null
) {
    val discussionCount: Int get() = articleDiscussionTotal(post?.commentCount ?: 0)
}

sealed interface PostDetailEvent {
    data class ShowToast(val message: String) : PostDetailEvent
    data object CommentSent : PostDetailEvent
}

@HiltViewModel
class PostDetailViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val postCollections: PostCollectionRepository,
    private val chatRepository: ChatRepository,
    stickerRepository: PersonalStickerRepository,
    private val postShareTokens: TokenManager,
    private val authRepository: AuthRepository,
    private val commentDraftStore: CommentDraftStore,
    private val userRepository: UserRepository,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    internal val postChatShare = PostChatShare(chatRepository, postShareTokens)

    val postRepo: PostRepository get() = postRepository
    val userRepo: UserRepository get() = userRepository
    val chatRepo: ChatRepository get() = chatRepository
    internal val stickerShelf = StickerShelf(stickerRepository, viewModelScope)

    private val postId: String = checkNotNull(savedStateHandle["postId"])
    private val accountAtOpen = authRepository.getSavedUser()?.id?.takeIf(String::isNotBlank)
    private val generationAtOpen = postShareTokens.chatSessionGeneration.value
    private val signedInAtOpen = postShareTokens.isLoggedIn.value
    private val commentDraftKey = accountAtOpen?.let { CommentDraftKey(it, postId) }
    private var commentDraftRevision: String? = null
    private var commentUserEdit = false
    private var discussionWriteRevision = 0L
    private var discussionDeleteRevision = 0L
    private var commentAnchorJob: kotlinx.coroutines.Job? = null
    private var commentSendJob: kotlinx.coroutines.Job? = null
    private var postLikesJob: kotlinx.coroutines.Job? = null
    private var postLikesTicket = 0L
    private var collectionJob: kotlinx.coroutines.Job? = null
    private var collectionRevision = 0L
    private var detailJob: kotlinx.coroutines.Job? = null
    private var commentJob: kotlinx.coroutines.Job? = null
    private var qaJob: kotlinx.coroutines.Job? = null
    private var pollJob: kotlinx.coroutines.Job? = null
    private var postReactionJob: kotlinx.coroutines.Job? = null
    private var requestedCommentId: String? = null
    private var readingExtrasStarted = false

    // No secondary read can start before the detail endpoint has authorized
    // this exact item. Never settle a response against another auth generation.
    private fun sameReadSession(): Boolean =
        postShareTokens.chatSessionGeneration.value == generationAtOpen &&
            postShareTokens.isLoggedIn.value == signedInAtOpen

    private fun readablePost(): Boolean =
        sameReadSession() && _uiState.value.post?.id == postId && !_uiState.value.postRemoved

    /** A reading coordinate is usable only after this destination's own detail GET succeeded. */
    internal fun readingPositionGeneration(): Long? =
        generationAtOpen.takeIf { signedInAtOpen && readablePost() && requestedCommentId == null }

    /** The settled page starts auxiliary reads once. Rapidly replaced pages
     * never reach this entry point. Polls already embedded in detail need no GET. */
    internal fun ensureReadingExtras() {
        if (!readablePost() || readingExtrasStarted) return
        readingExtrasStarted = true
        loadQaState()
        loadPostReactions()
        if (!_uiState.value.post?.pollId.isNullOrBlank() && _uiState.value.poll == null) loadPoll()
    }

    /** Drawer comments are only fetched when opening them; inline and
     * anchored discussions call this on their first visible frame. */
    internal fun ensureDiscussion() {
        val current = _uiState.value
        if (readablePost() && current.commentPage == 0 && !current.loadingComments &&
            current.commentsError == null && commentJob?.isActive != true) loadComments()
    }

    private val _uiState = MutableStateFlow(PostDetailUiState(isLoading = true))
    val uiState: StateFlow<PostDetailUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<PostDetailEvent>()
    val eventFlow: SharedFlow<PostDetailEvent> = _eventFlow.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(postShareTokens.isLoggedIn, postShareTokens.chatSessionGeneration) { loggedIn, generation ->
                loggedIn && generation == generationAtOpen
            }.collect { active ->
                if (!sameReadSession()) {
                    detailJob?.cancel()
                    commentJob?.cancel()
                    commentAnchorJob?.cancel()
                    pollJob?.cancel()
                    qaJob?.cancel()
                    postReactionJob?.cancel()
                    _uiState.value = PostDetailUiState(isLoading = false, errorMessage = "登录状态已变化，请返回重新打开")
                }
                if (!active) {
                    commentSendJob?.cancel()
                    closePostLikes()
                    collectionJob?.cancel()
                    collectionRevision++
                    _uiState.update { it.copy(collectionPicker = null, collectPending = false,
                        post = it.post?.copy(isCollected = false, collectionGroupName = null), commentInput = "", replyingToCommentId = null,
                        replyingToAuthorName = null, attachedImageUrl = null, attachedImageKind = null,
                        isSendingComment = false, isUploadingCommentImage = false, showStickerPanel = false) }
                }
            }
        }
        viewModelScope.launch {
            val key = commentDraftKey ?: return@launch
            if (!sameCommentSession(verifyIdentity = true)) return@launch
            val restored = commentDraftStore.load(key) ?: return@launch
            if (commentUserEdit || !sameCommentSession(verifyIdentity = true)) return@launch
            commentDraftRevision = restored.revision
            _uiState.update { it.copy(commentInput = restored.text, replyingToCommentId = restored.replyId,
                replyingToAuthorName = restored.replyName) }
        }
        loadPostDetail()
        viewModelScope.launch {
            savedStateHandle.getStateFlow<String?>("commentId", null).collect { id ->
                val target = id?.trim()?.takeIf { it.isNotEmpty() && it.length <= 128 }
                requestedCommentId = target
                if (target != null && sameReadSession()) {
                    if (readablePost()) locateComment(target)
                    else _uiState.update { it.copy(commentAnchor = CommentAnchorState(target)) }
                } else {
                    commentAnchorJob?.cancel()
                    _uiState.update { it.copy(commentAnchor = null) }
                }
            }
        }
    }

    fun retryCommentAnchor() {
        _uiState.value.commentAnchor?.takeIf { it.retryable }?.let { locateComment(it.targetId) }
    }

    private fun locateComment(targetId: String) {
        if (!readablePost()) return
        commentAnchorJob?.cancel()
        _uiState.update { it.copy(commentAnchor = CommentAnchorState(targetId)) }
        commentAnchorJob = viewModelScope.launch {
            postRepository.locateComment(postId, targetId).collect { result ->
                if (!readablePost() || _uiState.value.commentAnchor?.targetId != targetId) return@collect
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Error -> _uiState.update { state ->
                        state.copy(commentAnchor = CommentAnchorState(targetId, locating = false,
                            unavailable = commentAnchorUnavailable(result.code)))
                    }
                    is Resource.Success -> {
                        val location = result.data
                        val target = exactPostComment(postId, targetId, location)
                        if (target == null) {
                            _uiState.update { it.copy(commentAnchor = CommentAnchorState(targetId, locating = false, unavailable = true)) }
                        } else {
                            _uiState.update { state ->
                                val root = location.root
                                val knownRoot = state.comments.firstOrNull { it.id == root.id }
                                state.copy(
                                    comments = injectAnchoredComment(state.comments, root, target),
                                    commentAnchor = CommentAnchorState(targetId, root.id, locating = false,
                                        hasUnloadedReplies = location.hasReplies && knownRoot == null)
                                )
                            }
                            loadCommentsReactions(listOf(location.root.id))
                        }
                    }
                }
            }
        }
    }

    fun loadPostReactions() {
        if (!readablePost()) return
        postReactionJob?.cancel()
        postReactionJob = viewModelScope.launch {
            postRepository.getReactionSummary(targetType = "post", targetId = postId).collect { res ->
                if (readablePost() && res is Resource.Success) {
                    _uiState.update { it.copy(postReactions = res.data) }
                }
            }
        }
    }

    fun loadCommentsReactions(commentIds: List<String>) {
        if (!readablePost() || commentIds.isEmpty()) return
        viewModelScope.launch {
            postRepository.getReactionBatch(targetType = "comment", targetIds = commentIds).collect { res ->
                if (readablePost() && res is Resource.Success) {
                    _uiState.update { it.copy(commentReactions = it.commentReactions + res.data.items) }
                }
            }
        }
    }

    fun loadQaState() {
        if (!readablePost()) return
        qaJob?.cancel()
        qaJob = viewModelScope.launch {
            postRepository.getQaQuestionState(postId).collect { res ->
                if (readablePost() && res is Resource.Success) {
                    _uiState.update { it.copy(qaState = res.data) }
                }
            }
        }
    }

    fun loadPostDetail() {
        if (!sameReadSession()) return
        detailJob?.cancel()
        val startingRevision = discussionWriteRevision
        val startingCollectionRevision = collectionRevision
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        detailJob = viewModelScope.launch {
            postRepository.getPostDetail(postId).collect { result ->
                if (!sameReadSession()) return@collect
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> {
                        if (result.data.id != postId) {
                            _uiState.update { it.copy(isLoading = false, errorMessage = "文章数据不匹配，请重试") }
                            return@collect
                        }
                        _uiState.update { state ->
                        val changedAfterFetch = startingRevision != discussionWriteRevision
                        val locallyUpdated = state.post
                        val detail = if (changedAfterFetch && locallyUpdated != null)
                            result.data.copy(commentCount = locallyUpdated.commentCount) else result.data
                        // A detail read started before a collection receipt cannot
                        // restore a stale bookmark; the detail endpoint omits folder.
                        val scoped = if (!sameCommentSession(verifyIdentity = true))
                            detail.copy(isCollected = false, collectionGroupName = null)
                        else if (locallyUpdated != null && startingCollectionRevision != collectionRevision)
                            detail.copy(isCollected = locallyUpdated.isCollected, collectionGroupName = locallyUpdated.collectionGroupName)
                        else if (detail.isCollected && locallyUpdated?.isCollected == true && detail.collectionGroupName == null)
                            detail.copy(collectionGroupName = locallyUpdated.collectionGroupName)
                        else detail
                        val embedded = scoped.embeddedPoll?.takeIf { it.id == scoped.pollId }
                        val sameBallot = state.poll?.id == scoped.pollId
                        state.copy(post = scoped.copy(embeddedPoll = null),
                            // A re-read must not overwrite a vote already settled locally.
                            poll = if (sameBallot) state.poll ?: embedded else embedded,
                            selectedOptionIds = if (sameBallot) state.selectedOptionIds else emptySet(),
                            isLoading = false, errorMessage = null)
                        }
                        requestedCommentId?.takeIf {
                            _uiState.value.commentAnchor?.locating == true && commentAnchorJob?.isActive != true
                        }?.let(::locateComment)
                    }
                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun loadPoll() {
        val expected = _uiState.value.post?.pollId?.takeIf { it.isNotBlank() } ?: return
        if (!readablePost()) return
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            postRepository.getPostPoll(postId).collect { result ->
                if (readablePost() && _uiState.value.post?.pollId == expected &&
                    result is Resource.Success && result.data.id == expected) {
                    _uiState.update { it.copy(poll = result.data) }
                }
            }
        }
    }

    fun toggleOptionSelect(optionId: Int) {
        val currentPoll = _uiState.value.poll ?: return
        if (currentPoll.hasVoted || currentPoll.isExpired || currentPoll.pending || _uiState.value.isVoting) return

        val currentSet = _uiState.value.selectedOptionIds
        val newSet = if (currentPoll.isMultiple) {
            when {
                optionId in currentSet -> currentSet - optionId
                currentSet.size >= currentPoll.maxChoices -> return
                else -> currentSet + optionId
            }
        } else {
            setOf(optionId)
        }
        _uiState.update { it.copy(selectedOptionIds = newSet) }
    }

    fun submitVote() {
        val poll = _uiState.value.poll ?: return
        val selected = _uiState.value.selectedOptionIds.toList()
        if (selected.isEmpty() || poll.hasVoted || poll.isExpired || poll.pending || _uiState.value.isVoting) return

        viewModelScope.launch {
            postRepository.votePoll(poll.id, selected).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isVoting = true) }
                    is Resource.Success -> {
                        _uiState.update { it.copy(poll = result.data.poll, isVoting = false, selectedOptionIds = emptySet()) }
                        _eventFlow.emit(PostDetailEvent.ShowToast(result.data.message))
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isVoting = false) }
                        _eventFlow.emit(PostDetailEvent.ShowToast(result.message))
                    }
                }
            }
        }
    }

    fun loadComments(append: Boolean = false) {
        if (!readablePost() || (append && _uiState.value.loadingComments)) return
        commentJob?.cancel()
        val page = if (append) _uiState.value.commentPage + 1 else 1
        val atRequest = _uiState.value.comments
        commentJob = viewModelScope.launch {
            postRepository.getComments(postId, page).collect { result ->
                if (!readablePost()) return@collect
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(loadingComments = true, commentsError = null) }
                    is Resource.Error -> _uiState.update { it.copy(loadingComments = false, commentsError = result.message) }
                    is Resource.Success -> {
                        val rows = result.data.items
                        _uiState.update { state ->
                            val pageComments = if (append) (state.comments + rows).distinctBy { it.id } else
                                mergeArticleRoots(atRequest, state.comments, rows)
                            val focus = state.commentAnchor
                            val priorRoot = state.comments.firstOrNull { it.id == focus?.rootId }
                            val priorTarget = priorRoot?.let { root ->
                                if (root.id == focus?.targetId) root.takeUnless { it.isDeleted }
                                else root.replies.firstOrNull { it.id == focus?.targetId && !it.isDeleted }
                            }
                            val pageRoot = rows.firstOrNull { it.id == focus?.rootId }
                            state.copy(
                                // GET's total is root comments only. A locate hit is not a pagination advance.
                                comments = when {
                                    pageRoot?.isDeleted == true && priorRoot?.id == focus?.targetId ->
                                        pageComments.map { if (it.id == pageRoot.id) pageRoot else it }
                                    priorRoot != null && priorTarget != null ->
                                        injectAnchoredComment(pageComments, priorRoot, priorTarget, pageRoot)
                                    else -> pageComments
                                },
                                commentAnchor = when {
                                    pageRoot?.isDeleted == true && priorRoot?.id == focus?.targetId ->
                                        focus?.copy(rootId = null, unavailable = true)
                                    pageRoot != null -> focus?.copy(hasUnloadedReplies = false)
                                    else -> focus
                                },
                                commentPage = page,
                                hasMoreComments = result.data.hasMore, loadingComments = false
                            )
                        }
                        loadCommentsReactions(rows.map { it.id })
                    }
                }
            }
        }
    }

    fun expandReplies(id: String) {
        if (id in _uiState.value.loadingReplies) return
        val atRequest = _uiState.value.comments.firstOrNull { it.id == id }?.replies.orEmpty()
        val startingDeleteRevision = discussionDeleteRevision
        viewModelScope.launch {
            postRepository.getReplies(id).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(loadingReplies = it.loadingReplies + id) }
                    is Resource.Error -> {
                        _uiState.update { it.copy(loadingReplies = it.loadingReplies - id) }
                        _eventFlow.emit(PostDetailEvent.ShowToast(result.message))
                    }
                    is Resource.Success -> _uiState.update { state ->
                        val settled = state.copy(loadingReplies = state.loadingReplies - id)
                        // A reply response started before a delete must not bring
                        // the deleted row back after the canonical root refresh.
                        if (startingDeleteRevision != discussionDeleteRevision) settled
                        else settled.copy(
                            comments = state.comments.map { root ->
                                if (root.id != id) root else {
                                    val loaded = mergeAcknowledgedReplies(atRequest, root.replies, result.data)
                                    val locatedTarget = root.replies.firstOrNull { item ->
                                        item.id == state.commentAnchor?.targetId && !item.isDeleted
                                    }
                                    val replies = (loaded + listOfNotNull(locatedTarget)).distinctBy { it.id }
                                    root.copy(replies = replies, replyTotal = replies.size)
                                }
                            },
                            commentAnchor = state.commentAnchor?.let {
                                if (it.rootId == id) it.copy(hasUnloadedReplies = false) else it
                            }
                        )
                    }
                }
            }
        }
    }

    private fun sameCommentSession(verifyIdentity: Boolean = false): Boolean =
        postShareTokens.isLoggedIn.value && postShareTokens.chatSessionGeneration.value == generationAtOpen &&
            (!verifyIdentity || accountAtOpen == null || authRepository.getSavedUser()?.id == accountAtOpen)

    private fun updateCommentDraft(change: (PostDetailUiState) -> PostDetailUiState) {
        if (!sameCommentSession()) return
        val before = _uiState.value
        val after = change(before)
        if (before == after) return
        commentUserEdit = true
        val revision = UUID.randomUUID().toString()
        commentDraftRevision = revision
        _uiState.update(change)
        commentDraftKey?.let { key ->
            commentDraftStore.stage(key, CommentDraft(revision, after.commentInput,
                after.replyingToCommentId, after.replyingToAuthorName))
        }
    }

    fun onCommentInputChange(text: String) {
        updateCommentDraft { it.copy(commentInput = text) }
    }

    fun appendText(text: String) {
        updateCommentDraft { it.copy(commentInput = it.commentInput + text) }
    }

    internal fun mayViewPostLikes(): Boolean =
        sameCommentSession(verifyIdentity = true) && !_uiState.value.postRemoved &&
            canViewPostLikes(authRepository.getSavedUser()?.id, _uiState.value.post)

    internal fun openPostLikes() {
        if (!mayViewPostLikes()) return
        closePostLikes()
        _uiState.update { it.copy(postLikes = PostLikesState()) }
        loadPostLikes()
    }

    internal fun closePostLikes() {
        postLikesTicket++
        postLikesJob?.cancel()
        postLikesJob = null
        _uiState.update { it.copy(postLikes = null) }
    }

    internal fun loadPostLikes() {
        val current = _uiState.value.postLikes ?: return
        if (!mayViewPostLikes()) {
            closePostLikes()
            return
        }
        if (current.loading || (current.loaded && current.nextCursor == null)) return
        val requested = current.nextCursor
        val ticket = ++postLikesTicket
        _uiState.update { it.copy(postLikes = current.copy(loading = true, error = null)) }
        postLikesJob = viewModelScope.launch {
            postRepository.getPostLikes(postId, requested).collect { result ->
                if (ticket != postLikesTicket || !mayViewPostLikes()) return@collect
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> _uiState.update { state ->
                        state.copy(postLikes = state.postLikes?.let { appendPostLikes(it, requested, result.data) })
                    }
                    is Resource.Error -> {
                        if (result.code in listOf(401, 403, 404)) {
                            // A removed article, a changed author or sign-out must not leave cached identities visible.
                            _uiState.update { it.copy(postLikes = PostLikesState(loaded = true,
                                error = "当前无法查看此文章的点赞列表")) }
                        } else _uiState.update { state ->
                            state.copy(postLikes = state.postLikes?.copy(loading = false, error = result.message ?: "加载失败"))
                        }
                    }
                }
            }
        }
    }

    private val likes = PostLikeQueue()

    fun toggleLike() {
        val currentPost = _uiState.value.post ?: return
        if (!likes.start(postId)) return
        val newIsLiked = !currentPost.isLiked
        val newLikeCount = if (newIsLiked) currentPost.likeCount + 1 else (currentPost.likeCount - 1).coerceAtLeast(0)

        _uiState.update { it.copy(post = currentPost.copy(isLiked = newIsLiked, likeCount = newLikeCount)) }

        viewModelScope.launch {
            var confirmed = false
            postRepository.toggleLike(postId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        val likeResp = result.data
                        if (likeResp != null) {
                            confirmed = true
                            _uiState.update {
                                it.copy(
                                    post = _uiState.value.post?.copy(
                                        isLiked = likeResp.isLiked,
                                        likeCount = likeResp.likeCount
                                    )
                                )
                            }
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update { state ->
                            state.copy(post = state.post?.copy(isLiked = currentPost.isLiked, likeCount = currentPost.likeCount))
                        }
                        _eventFlow.emit(PostDetailEvent.ShowToast("点赞失败: ${result.message}"))
                    }
                    else -> {}
                }
            }
            if (likes.finish(postId, confirmed && sameCommentSession(verifyIdentity = true))) toggleLike()
        }
    }

    private fun collectionSession() = accountAtOpen != null && sameCommentSession(verifyIdentity = true)

    /** Both an empty and a filled bookmark open the same folder picker. The
     * write itself is only performed from an explicit choice, never a toggle. */
    fun toggleCollect() {
        if (!collectionSession()) {
            viewModelScope.launch { _eventFlow.emit(PostDetailEvent.ShowToast("请先登录后收藏。")) }
            return
        }
        if (_uiState.value.post == null || _uiState.value.postRemoved ||
            _uiState.value.collectionPicker != null || _uiState.value.collectPending) return
        _uiState.update { it.copy(collectionPicker = ArticleCollectionPickerState()) }
        refreshCollectionPicker()
    }

    internal fun closeCollectionPicker() {
        if (_uiState.value.collectionPicker?.saving == true) return
        collectionJob?.cancel()
        _uiState.update { it.copy(collectionPicker = null, collectPending = false) }
    }

    private fun applyCollectionMembership(folder: String?, receipt: Boolean) {
        collectionRevision++
        _uiState.update { state ->
            val previous = state.post
            val changed = previous != null &&
                (previous.isCollected != (folder != null) || previous.collectionGroupName != folder)
            state.copy(post = previous?.copy(isCollected = folder != null, collectionGroupName = folder),
                collectReceipt = state.collectReceipt + (if (receipt && changed) 1 else 0))
        }
    }

    internal fun refreshCollectionPicker() {
        val owner = accountAtOpen ?: return
        val picker = _uiState.value.collectionPicker ?: return
        if (!collectionSession() || picker.saving || picker.loading) return
        _uiState.update { it.copy(collectionPicker = picker.copy(loading = true, error = null)) }
        collectionJob = viewModelScope.launch {
            val result = postCollections.read(owner, generationAtOpen, postId)
            if (!collectionSession() || _uiState.value.collectionPicker == null) return@launch
            if (result == null) {
                _uiState.update { state -> state.copy(collectionPicker = state.collectionPicker?.copy(
                    loading = false, error = "收藏状态读取失败，请重试。")) }
                return@launch
            }
            val pendingTarget = _uiState.value.collectionPicker?.uncertain
            val confirmed = pendingTarget != null && pendingTarget.folder == result.currentFolder
            applyCollectionMembership(result.currentFolder, receipt = confirmed)
            if (pendingTarget != null) postCollections.notifyObserved(owner, generationAtOpen, postId)
            if (confirmed) {
                _uiState.update { it.copy(collectionPicker = null) }
                _eventFlow.emit(PostDetailEvent.ShowToast(collectionSuccess(result.currentFolder)))
            } else {
                _uiState.update { state -> state.copy(collectionPicker = ArticleCollectionPickerState(
                    folders = result.folders, currentFolder = result.currentFolder, loaded = true)) }
                if (pendingTarget != null) _eventFlow.emit(PostDetailEvent.ShowToast("已核对当前收藏状态，请重新选择。"))
            }
        }
    }

    internal fun chooseCollectionFolder(folder: String?) {
        val owner = accountAtOpen ?: return
        val picker = _uiState.value.collectionPicker ?: return
        val target = ArticleCollectionTarget(folder)
        if (!collectionSession() || _uiState.value.postRemoved || !picker.permits(target)) return
        _uiState.update { it.copy(collectPending = true, collectionPicker = picker.copy(saving = true, error = null)) }
        collectionJob = viewModelScope.launch {
            try {
                val result = postCollections.write(owner, generationAtOpen, postId, target)
                if (!collectionSession() || _uiState.value.collectionPicker == null) return@launch
                when (result) {
                    is ArticleCollectionWrite.Confirmed -> {
                        applyCollectionMembership(result.folder, receipt = true)
                        _uiState.update { it.copy(collectionPicker = null) }
                        _eventFlow.emit(PostDetailEvent.ShowToast(collectionSuccess(result.folder)))
                    }
                    is ArticleCollectionWrite.Rejected -> _uiState.update { state ->
                        state.copy(collectionPicker = state.collectionPicker?.copy(
                            saving = false, loaded = false, error = result.message))
                    }
                    is ArticleCollectionWrite.Unconfirmed -> {
                        result.observed?.let { applyCollectionMembership(it.folder, receipt = false) }
                        _uiState.update { state -> state.copy(collectionPicker = state.collectionPicker?.copy(
                            saving = false,
                            currentFolder = result.observed?.folder ?: if (result.observed == null) picker.currentFolder else null,
                            uncertain = target, error = result.message)) }
                    }
                    ArticleCollectionWrite.SessionEnded -> _uiState.update { it.copy(collectionPicker = null) }
                }
            } finally {
                if (collectionSession()) _uiState.update { state -> state.copy(collectPending = false,
                    collectionPicker = state.collectionPicker?.copy(saving = false)) }
            }
        }
    }

    private fun collectionSuccess(folder: String?) = if (folder == null) "已取消收藏" else "已收藏到「$folder」"

    fun setReplyTo(commentId: String, authorName: String) {
        updateCommentDraft {
            it.copy(
                replyingToCommentId = commentId,
                replyingToAuthorName = authorName
            )
        }
    }

    fun cancelReply() {
        updateCommentDraft {
            it.copy(
                replyingToCommentId = null,
                replyingToAuthorName = null
            )
        }
    }

    fun toggleStickerPanel(show: Boolean? = null) {
        val next = show ?: !_uiState.value.showStickerPanel
        _uiState.update { it.copy(showStickerPanel = next) }
        if (next) loadSelectedStickers()
    }

    fun setStickerTab(tab: Int) {
        _uiState.update { it.copy(stickerTab = tab) }
        loadSelectedStickers()
    }

    // Null = never requested. Keep empty successes as well as populated ones,
    // and set Loading synchronously so fast tab changes can't queue a second fetch.
    private fun loadSelectedStickers() {
        val state = _uiState.value
        if (!state.showStickerPanel) return
        when (state.stickerTab) {
            2 -> {
                if (state.officialStickers != null && state.officialStickers !is Resource.Error) return
                _uiState.update { it.copy(officialStickers = Resource.Loading) }
                viewModelScope.launch {
                    chatRepository.getOfficialStickers().collect { result ->
                        _uiState.update { it.copy(officialStickers = result) }
                    }
                }
            }
        }
    }

    fun canAddAttachment(): Boolean {
        val state = _uiState.value
        if (!sameCommentSession() || state.isUploadingCommentImage || state.isSendingComment) return false
        if (state.attachedImageUrl == null) return true
        viewModelScope.launch {
            _eventFlow.emit(PostDetailEvent.ShowToast("每条评论限一张图片或表情，请先移除当前附件"))
        }
        return false
    }

    fun attachSticker(sticker: StickerItemDto) {
        val path = sticker.url.commentImagePath() ?: return
        if (!_uiState.value.showStickerPanel || !canAddAttachment()) return
        _uiState.update {
            it.copy(
                attachedImageUrl = path,
                attachedImageKind = "sticker",
                showStickerPanel = false
            )
        }
    }

    fun uploadCommentImage(uri: Uri) {
        if (!canAddAttachment()) return
        _uiState.update { it.copy(isUploadingCommentImage = true) }
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: error("无法读取图片，请重新选择")

                val requestBody = bytes.toRequestBody("image/*".toMediaTypeOrNull())
                val filePart = MultipartBody.Part.createFormData(
                    "file",
                    "comment_img_${System.currentTimeMillis()}.jpg",
                    requestBody
                )

                if (!sameCommentSession()) return@launch
                postRepository.uploadImage(filePart).collect { result ->
                    if (!sameCommentSession()) return@collect
                    when (result) {
                        is Resource.Loading -> _uiState.update { it.copy(isUploadingCommentImage = true) }
                        is Resource.Success -> {
                            val path = result.data.uploadedPhotoPath() ?: error("图片地址无效，请重新上传")
                            _uiState.update {
                                it.copy(
                                    attachedImageUrl = path,
                                    attachedImageKind = "photo",
                                    isUploadingCommentImage = false,
                                    showStickerPanel = false
                                )
                            }
                        }
                        is Resource.Error -> {
                            _uiState.update { it.copy(isUploadingCommentImage = false) }
                            _eventFlow.emit(PostDetailEvent.ShowToast(result.message))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isUploadingCommentImage = false) }
                _eventFlow.emit(PostDetailEvent.ShowToast(e.localizedMessage ?: "图片处理失败"))
            }
        }
    }

    fun removeAttachedImage() {
        _uiState.update {
            it.copy(
                attachedImageUrl = null,
                attachedImageKind = null
            )
        }
    }

    private val pendingCommentLikes = mutableSetOf<String>()

    fun toggleCommentLike(commentId: String) {
        if (!pendingCommentLikes.add(commentId)) return
        // 本地乐观更新点赞状态与点赞数
        val currentComments = _uiState.value.comments
        val updated = currentComments.map { comment ->
            if (comment.id == commentId) {
                val newLiked = !comment.isLiked
                val newCount = if (newLiked) comment.likeCount + 1 else maxOf(0, comment.likeCount - 1)
                comment.copy(isLiked = newLiked, likeCount = newCount)
            } else {
                val updatedReplies = comment.replies.map { reply ->
                    if (reply.id == commentId) {
                        val newLiked = !reply.isLiked
                        val newCount = if (newLiked) reply.likeCount + 1 else maxOf(0, reply.likeCount - 1)
                        reply.copy(isLiked = newLiked, likeCount = newCount)
                    } else reply
                }
                comment.copy(replies = updatedReplies)
            }
        }
        _uiState.update { it.copy(comments = updated) }

        viewModelScope.launch {
            postRepository.toggleCommentLike(commentId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        // 使用服务端返回的权威结果同步校准
                        val likeResp = result.data
                        if (likeResp != null) {
                            val refreshed = _uiState.value.comments.map { comment ->
                                if (comment.id == commentId) {
                                    comment.copy(isLiked = likeResp.isLiked, likeCount = likeResp.likeCount)
                                } else {
                                    val updatedReplies = comment.replies.map { reply ->
                                        if (reply.id == commentId) {
                                            reply.copy(isLiked = likeResp.isLiked, likeCount = likeResp.likeCount)
                                        } else reply
                                    }
                                    comment.copy(replies = updatedReplies)
                                }
                            }
                            _uiState.update { it.copy(comments = refreshed) }
                        }
                    }
                    is Resource.Error -> {
                        // 失败时回滚
                        loadComments()
                    }
                    else -> {}
                }
            }
        }.invokeOnCompletion { pendingCommentLikes.remove(commentId) }
    }

    internal fun mayManagePost(): Boolean {
        val viewer = authRepository.getSavedUser() ?: return false
        val post = _uiState.value.post ?: return false
        return sameCommentSession(verifyIdentity = true) &&
            mayManageArticle(viewer.id, viewer.role, post.effectiveAuthorId)
    }

    internal fun removePost(permanently: Boolean) {
        if (!mayManagePost() || _uiState.value.isRemovingPost || _uiState.value.postRemoved) return
        _uiState.update { it.copy(isRemovingPost = true) }
        viewModelScope.launch {
            try {
                postRepository.removePost(postId, permanently).collect { result ->
                    if (!sameCommentSession(verifyIdentity = true)) return@collect
                    when (result) {
                        is Resource.Success -> {
                            closePostLikes()
                            _uiState.update { it.copy(postRemoved = true) }
                        }
                        is Resource.Error -> _eventFlow.emit(PostDetailEvent.ShowToast(result.message ?: "操作失败"))
                        else -> Unit
                    }
                }
            } finally {
                _uiState.update { it.copy(isRemovingPost = false) }
            }
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            postRepository.deleteComment(commentId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        discussionWriteRevision++
                        discussionDeleteRevision++
                        if (_uiState.value.commentAnchor?.targetId == commentId) commentAnchorJob?.cancel()
                        _uiState.update { state ->
                            val focus = state.commentAnchor
                            state.copy(
                                post = state.post?.let { post ->
                                    post.copy(commentCount = articleDiscussionTotal(post.commentCount, delta = -1))
                                },
                                commentAnchor = if (focus?.targetId == commentId)
                                    focus.copy(rootId = null, locating = false, unavailable = true) else focus
                            )
                        }
                        loadComments()
                        _eventFlow.emit(PostDetailEvent.ShowToast("评论已删除"))
                    }
                    is Resource.Error -> _eventFlow.emit(PostDetailEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    fun sendComment() {
        val draft = _uiState.value
        if (!sameCommentSession(verifyIdentity = true) || draft.isSendingComment || draft.isUploadingCommentImage) return
        val sentDraftRevision = commentDraftRevision
        // An attachment-only send while restoration is in flight must not overwrite
        // a matching saved text draft that has not entered the editor yet.
        // An attachment-only comment has an empty body. Do not also show a
        // synthetic [表情] line next to the actual image on the web or in-app.
        val request = CreateCommentRequest(
            postId = postId,
            content = draft.commentInput.trim(),
            parentId = draft.replyingToCommentId,
            imageUrl = draft.attachedImageUrl,
            imageKind = draft.attachedImageKind
        )
        request.validationError()?.let { message ->
            viewModelScope.launch { _eventFlow.emit(PostDetailEvent.ShowToast(message)) }
            return
        }
        _uiState.update { it.copy(isSendingComment = true) }
        commentSendJob = viewModelScope.launch {
            if (!sameCommentSession(verifyIdentity = true)) {
                _uiState.update { it.copy(isSendingComment = false) }
                return@launch
            }
            postRepository.createComment(request).collect { result ->
                if (!sameCommentSession()) return@collect
                when (result) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> {
                        val receipt = result.data
                        if (receipt.postId != postId || receipt.id.isBlank()) {
                            _uiState.update { it.copy(isSendingComment = false) }
                            _eventFlow.emit(PostDetailEvent.ShowToast("未能确认发送结果，草稿已保留，请先检查评论区"))
                            return@collect
                        }
                        discussionWriteRevision++
                        val matching = matchesCommentDraftReceipt(sentDraftRevision, commentDraftRevision)
                        if (matching && sentDraftRevision != null) {
                            commentUserEdit = true
                            commentDraftRevision = null
                        }
                        if (sentDraftRevision != null) commentDraftKey?.let { key ->
                            commentDraftStore.clearIfMatching(key, sentDraftRevision)
                        }
                        _uiState.update {
                            val sameAttachment = it.attachedImageUrl == draft.attachedImageUrl &&
                                it.attachedImageKind == draft.attachedImageKind
                            it.copy(
                                post = it.post?.let { post ->
                                    post.copy(commentCount = articleDiscussionTotal(post.commentCount, delta = 1))
                                },
                                comments = insertAcknowledgedComment(it.comments, receipt),
                                isSendingComment = false,
                                commentInput = if (matching) "" else it.commentInput,
                                replyingToCommentId = if (matching) null else it.replyingToCommentId,
                                replyingToAuthorName = if (matching) null else it.replyingToAuthorName,
                                attachedImageUrl = if (sameAttachment) null else it.attachedImageUrl,
                                attachedImageKind = if (sameAttachment) null else it.attachedImageKind,
                                showStickerPanel = if (matching) false else it.showStickerPanel
                            )
                        }
                        // The server receipt is enough for visible roots. Reload only when
                        // a simultaneous refresh removed the target thread from this page.
                        if (receipt.parentId != null && _uiState.value.comments.none { root ->
                                root.replies.any { it.id == receipt.id }
                            }) loadComments()
                        _eventFlow.emit(PostDetailEvent.CommentSent)
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSendingComment = false) }
                        _eventFlow.emit(PostDetailEvent.ShowToast(result.message))
                    }
                }
            }
        }
    }

    fun toggleReaction(emoji: String) {
        viewModelScope.launch {
            postRepository.toggleReaction(targetType = "post", targetId = postId, emoji = emoji).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(PostDetailEvent.ShowToast("已回应 $emoji"))
                        loadPostReactions()
                    }
                    is Resource.Error -> {
                        _eventFlow.emit(PostDetailEvent.ShowToast(result.message))
                    }
                    else -> {}
                }
            }
        }
    }

    fun toggleCommentReaction(commentId: String, emoji: String) {
        viewModelScope.launch {
            postRepository.toggleReaction(targetType = "comment", targetId = commentId, emoji = emoji).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(PostDetailEvent.ShowToast("已回应 $emoji"))
                        loadCommentsReactions(listOf(commentId))
                    }
                    is Resource.Error -> {
                        _eventFlow.emit(PostDetailEvent.ShowToast(result.message))
                    }
                    else -> {}
                }
            }
        }
    }

    fun acceptComment(commentId: String) {
        viewModelScope.launch {
            postRepository.acceptComment(commentId).collect { res ->
                when (res) {
                    is Resource.Success -> {
                        _eventFlow.emit(PostDetailEvent.ShowToast("已采纳该回答为最佳答案"))
                        loadComments()
                        loadQaState()
                    }
                    is Resource.Error -> {
                        _eventFlow.emit(PostDetailEvent.ShowToast(res.message))
                    }
                    else -> {}
                }
            }
        }
    }

    fun featureComment(commentId: String) {
        viewModelScope.launch {
            postRepository.featureComment(commentId).collect { res ->
                when (res) {
                    is Resource.Success -> {
                        _eventFlow.emit(PostDetailEvent.ShowToast("已精选置顶该评论"))
                        loadComments()
                    }
                    is Resource.Error -> {
                        _eventFlow.emit(PostDetailEvent.ShowToast(res.message))
                    }
                    else -> {}
                }
            }
        }
    }
}


internal fun mayManageArticle(viewerId: String?, role: String?, authorId: String?): Boolean =
    !viewerId.isNullOrBlank() && (viewerId == authorId || role == "super_admin")
