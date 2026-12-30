package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.BufferedSink
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.ARTIST_MESSAGE_TYPE
import top.deepcommunity.app.core.common.newerArtistContent
import top.deepcommunity.app.data.model.ArtistProfileDto
import top.deepcommunity.app.data.api.ChatSocialApi
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.NotebookWaiting
import top.deepcommunity.app.data.model.SocialThreadMetaRequest
import top.deepcommunity.app.data.model.MuteMemberRequest
import top.deepcommunity.app.data.model.KickMemberRequest
import top.deepcommunity.app.data.model.UpdateMemberRoleRequest
import retrofit2.Response
import top.deepcommunity.app.data.model.GroupCheckinStatusDto
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.data.model.StickerItemDto
import top.deepcommunity.app.data.model.OfficialStickerSeries
import top.deepcommunity.app.data.model.GroupAnnouncement
import top.deepcommunity.app.data.repository.AuthRepository
import top.deepcommunity.app.data.repository.ChatRepository
import top.deepcommunity.app.data.repository.ChatMentionsRepository
import top.deepcommunity.app.data.repository.MentionLoad
import kotlinx.coroutines.withTimeoutOrNull
import top.deepcommunity.app.data.repository.PersonalStickerRepository
import top.deepcommunity.app.ui.stickers.StickerShelf
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.UserRepository
import java.util.UUID
import javax.inject.Inject

data class ChatUiState(
    val messages: List<ChatMessageDto> = emptyList(),
    val currentUserId: String? = null,
    val isGroupChat: Boolean = false,
    val chatTitle: String = "会话详情",
    val groupAccessNotice: String? = null,
    val inputText: String = "",
    val isLoading: Boolean = false,
    val realtimeSync: ChatRealtimeSync = ChatRealtimeSync.Idle,
    val isSending: Boolean = false,
    val queuedMessages: List<ChatQueuedMessage> = emptyList(),
    val activeSendId: String? = null,
    val arrivingMessageIds: Set<String> = emptySet(),
    val isUploadingImage: Boolean = false,
    val photoDraft: ChatPhotoDraft? = null,
    // 引用回复
    val replyingToMessage: ChatMessageDto? = null,
    // 0: 常用，1: 我的表情，2: 官方系列
    val showStickerPanel: Boolean = false,
    val stickerTab: Int = 0,
    val officialStickers: List<OfficialStickerSeries> = emptyList(),
    val loadingOfficial: Boolean = false,
    val officialLoaded: Boolean = false,
    val officialError: String? = null,
    val announcements: List<GroupAnnouncement> = emptyList(),
    val loadingAnnouncements: Boolean = false,
    val announcementError: String? = null,
    val readingAnnouncement: String? = null,
    // 群设置抽屉
    val showGroupInfoSheet: Boolean = false,
    val groupMembers: List<GroupMemberDto> = emptyList(),
    val artistProfile: ArtistProfileDto? = null,
    val galleryRevision: Long = 0L,
    val viewerRecallIds: Set<String> = emptySet(),
    val viewerRecallRevision: Long = 0L,
    val viewerAccessGeneration: Long = 0L,
    val groupMembersReady: Boolean = false,
    val groupMembersError: Boolean = false,
    val showGroupBadges: Boolean = false,
    val groupAnnouncement: String = "",
    val groupRoom: top.deepcommunity.app.data.model.GroupRoomDto? = null,
    val myRole: String? = null,
    val isLoadingGroupMembers: Boolean = false,
    val isRollingDice: Boolean = false,
    val groupCheckinStatus: GroupCheckinStatusDto? = null,
    val isRunningQuickCheckin: Boolean = false,
    val groupCheckinReceipt: Long = 0,
    // 历史消息翻页与未读定位 (对齐 Web 端)
    val unreadAtEntry: Int = 0,
    val currentPage: Int = 1,
    val hasMoreHistory: Boolean = true,
    val isLoadingOlder: Boolean = false,
    val isJumpingToUnread: Boolean = false,
    val mentionToPosition: String? = null,
    val viewingMentionHistory: Boolean = false,
    val mentionUnavailable: Boolean = false,
    // Route hints are layout/fetch routing only, never membership proof.
    val entryGroupHint: Boolean = false,
    val timelineReset: Long = 0L,
    val socialRevision: Long = 0L
)

sealed interface ChatEvent {
    data class ShowToast(val message: String) : ChatEvent
    data object ScrollToBottom : ChatEvent
    data class ScrollToIndex(val index: Int) : ChatEvent
    data object InitialScrollToBottom : ChatEvent
    data class TimelineGrew(val previousTailKey: String?, val incomingCount: Int = 0) : ChatEvent
}

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val mentionRepository: ChatMentionsRepository,
    stickerRepository: PersonalStickerRepository,
    private val tokens: TokenManager,
    private val chatWork: ChatWorkStore,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val groupAlerts: top.deepcommunity.app.core.notification.GroupChatAlerts,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val siteChatRole: String? get() = authRepository.getSavedUser()?.role
    val chatRepo: ChatRepository get() = chatRepository
    internal val stickerShelf = StickerShelf(stickerRepository, viewModelScope)
    val userRepo: UserRepository get() = userRepository
    val convId: String = checkNotNull(savedStateHandle["convId"])

    private var requestedMention = savedStateHandle.get<String>("mentionId")
    private val entryHint = chatEntryHint(savedStateHandle.get<String>("groupHint"),
        savedStateHandle.get<String>("titleHint"), requestedMention != null)

    private val badgePrefs = context.getSharedPreferences("chat_display", Context.MODE_PRIVATE)
    private val accountAtOpen = authRepository.getSavedUser()
    private val sessionGeneration = tokens.chatSessionGeneration.value
    private val workKey = accountAtOpen?.id?.takeIf { it.isNotBlank() }?.let { ChatWorkKey(it, convId) }
    private var knownGroup: Boolean? = if (entryHint.group) true else null
    private var groupMembership = false
    private var verifyGroupAfterResume = false
    private var historyEpoch = 0L
    private var historyReady = false
    // Only a bridged HTTP snapshot advances the tail; a new outbound receipt or
    // websocket event alone may jump over remote messages missed while offline.
    private var confirmedServerTail: String? = null
    private var catchupWindow: ChatCatchupWindow<ChatMessageDto>? = null
    private var needFullCatchup = false
    private var needCatchup = false
    private var permitPausedAttempt = false
    // A newly opened socket or foreground resume must bridge the trusted tail
    // before painting any live rows. Normal connected arrivals can paint first.
    private var liveBridgePending = false
    private var automaticCatchupAttempts = 0
    private var automaticCatchupJob: kotlinx.coroutines.Job? = null
    private var directPeerSnapshot: top.deepcommunity.app.data.model.ConversationDto? = null
    private val realtimeWakes = Channel<Unit>(Channel.CONFLATED)
    private val _routeActive = MutableStateFlow(false)
    internal val routeActive: StateFlow<Boolean> = _routeActive.asStateFlow()
    private var routeWasActive = false
    private var bridgeVisibilityGeneration = 0L
    private val galleryChanges = GalleryRealtimeChanges()
    private val recallTombstones = LinkedHashSet<Pair<Boolean, String>>()
    private var draftReady = false
    private var draftRevision = 0L

    private var groupMembersJob: kotlinx.coroutines.Job? = null
    private var artistProfileJob: kotlinx.coroutines.Job? = null
    private var artistProfileAt = 0L
    private val artistUpdates = LinkedHashMap<String,String>()
    private val _uiState = MutableStateFlow(ChatUiState(
        isLoading = true, entryGroupHint = entryHint.group, chatTitle = entryHint.title
    ))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    internal val socialAttempts = SocialAttemptBook()
    private var notebookClaimJob: kotlinx.coroutines.Job? = null
    private var notebookTimer: kotlinx.coroutines.Job? = null
    private var notebookWaiting: List<NotebookWaiting> = emptyList()
    private var lastNotebookClaim = 0L
    private val threadMetaIds = LinkedHashSet<String>()
    private var threadMetaJob: kotlinx.coroutines.Job? = null
    private val _eventFlow = MutableSharedFlow<ChatEvent>()
    val eventFlow: SharedFlow<ChatEvent> = _eventFlow.asSharedFlow()

    init {
        val currentUser = accountAtOpen
        _uiState.update {
            it.copy(currentUserId = currentUser?.id,
                showGroupBadges = currentUser?.id?.let { id -> badgePrefs.getBoolean(badgeKey(id), false) } ?: false)
        }

        viewModelScope.launch {
            combine(tokens.isLoggedIn, tokens.chatSessionGeneration) { loggedIn, generation ->
                loggedIn && generation == sessionGeneration
            }.collect { sameSession ->
                if (!sameSession) {
                    artistProfileJob?.cancel(); artistUpdates.clear(); artistProfileAt = 0L
                    groupMembersJob?.cancel(); notebookClaimJob?.cancel(); notebookTimer?.cancel(); threadMetaJob?.cancel()
                    notebookWaiting = emptyList(); threadMetaIds.clear(); socialAttempts.clear()
                    automaticCatchupJob?.cancel()
                    galleryChanges.clear()
                    historyEpoch++
                    historyReady = false
                    directPeerSnapshot = null
                    groupMembership = false
                    _uiState.value.photoDraft?.ownedEditFile?.delete()
                    _uiState.update {
                        it.copy(inputText = "", replyingToMessage = null, queuedMessages = emptyList(), artistProfile = null,
                            messages = emptyList(),
                            viewerRecallIds = emptySet(), viewerAccessGeneration = it.viewerAccessGeneration + 1,
                            isGroupChat = false,
                            groupAccessNotice = if (knownGroup == true) "登录状态已变化，请返回会话列表。" else it.groupAccessNotice,
                            isLoading = false, isSending = false, activeSendId = null, isUploadingImage = false, photoDraft = null,
                            mentionToPosition = null, viewingMentionHistory = false)
                    }
                }
            }
        }
        restoreChatWork()
        loadHistory()
        listenRealtime()
    }

    private fun currentBearer(): String? {
        if (workKey == null || !tokens.isLoggedIn.value || tokens.chatSessionGeneration.value != sessionGeneration) return null
        val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() } ?: return null
        if (!tokens.isLoggedIn.value || tokens.chatSessionGeneration.value != sessionGeneration ||
            authRepository.getSavedUser()?.id != workKey.account) return null
        return "Bearer " + token
    }

    private fun sameSession() = workKey != null && tokens.isLoggedIn.value &&
        tokens.chatSessionGeneration.value == sessionGeneration

    /** Every request retains the original account, conversation type and generation. */
    internal suspend fun <T> social(call: suspend ChatSocialApi.(String, String) -> Response<T>): T {
        val group = knownGroup ?: error("会话尚未加载")
        if (!sameSession() || !historyReady || (group && !groupMembership)) error("当前会话不可访问")
        val bearer = currentBearer() ?: error("登录已失效")
        val epoch = historyEpoch
        val result = chatRepository.socialRequest { call(bearer, if (group) "group" else "direct") }
        if (!sameSession() || epoch != historyEpoch || knownGroup != group || (group && !groupMembership))
            throw CancellationException()
        return when (result) {
            is Resource.Success -> result.data
            is Resource.Error -> error(result.message)
            Resource.Loading -> error("暂时未能确认")
        }
    }

    internal fun canCurateGroup(): Boolean = _uiState.value.let { state ->
        sameSession() && historyReady && groupMembership && state.isGroupChat &&
            state.myRole in listOf("owner", "admin")
    }

    internal fun canRecallSocial(message: ChatMessageDto): Boolean {
        val state = _uiState.value
        if (!sameSession() || message.isRecalled || message.id.isBlank() || !historyReady ||
            state.messages.none { it.id == message.id && !it.isRecalled }) return false
        if (message.senderId == state.currentUserId) return true
        if (!state.isGroupChat || !groupMembership) return false
        return mayManageChatTarget(state.currentUserId,state.myRole,siteChatRole,message.senderId,
            state.groupMembers.firstOrNull { it.userId == message.senderId }?.role)
    }

    private fun mayManageTarget(target: String) = _uiState.value.let { state ->
        sameSession() && groupMembership && state.isGroupChat &&
            mayManageChatTarget(state.currentUserId,state.myRole,siteChatRole,target,
                state.groupMembers.firstOrNull { it.userId == target }?.role)
    }

    /** Persist a strict discussion reply or standalone collection card in the original
     * outbox. Do not touch the main chat draft or quote, even on weak networks. */
    internal suspend fun sendSocialText(content: String, parent: String? = null): Boolean {
        val normalized = content.trim()
        if (!validOutgoingChatText(normalized)) { messageToast("请输入有效消息（最多 5000 字符）"); return false }
        val key = workKey ?: return false
        val group = knownGroup ?: return false
        if (!sameSession() || !historyReady || !draftReady || (group && !groupMembership) ||
            _uiState.value.isSending || _uiState.value.isUploadingImage || !chatWork.reserve(key)) return false
        val item = ChatQueuedMessage(UUID.randomUUID().toString(), normalized, parent, group,
            if (parent != null) "讨论回复" else "消息合集", strictReply = parent != null)
        _uiState.update { it.copy(isSending = true, activeSendId = item.clientId) }
        try {
            val snapshot = try { chatWork.queue(key,item,readDraft(),null,false) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { messageToast("无法保存待发消息，内容已保留"); return false }
            if (snapshot == null) { messageToast("待发箱已满，请先核对旧消息"); return false }
            if (!sameSession()) return false
            val tail = _uiState.value.timelineEdge().tailKey
            _uiState.update { it.copy(queuedMessages = snapshot.pending) }
            _eventFlow.emit(ChatEvent.TimelineGrew(tail))
            transmit(key,item)
            return true // durable outbox owns retry, even if the HTTP write was not confirmed
        } finally { finishSending(key) }
    }

    internal fun refreshNotebookAlerts() {
        if (!sameSession() || !_routeActive.value || notebookClaimJob?.isActive == true) return
        notebookTimer?.cancel()
        notebookClaimJob=viewModelScope.launch {
            val elapsed=android.os.SystemClock.elapsedRealtime()-lastNotebookClaim
            if (lastNotebookClaim != 0L && elapsed<5000) delay((5000-elapsed).coerceAtLeast(0))
            val bearer=currentBearer() ?: return@launch
            if (!_routeActive.value) return@launch
            lastNotebookClaim=android.os.SystemClock.elapsedRealtime()
            val result=chatRepository.socialRequest { claimReminders(bearer) }
            if (!sameSession() || !_routeActive.value) return@launch
            if (result is Resource.Success) {
                notebookWaiting=result.data.waiting.distinctBy { Triple(it.scope,it.room,it.message) }.take(1000)
                if (result.data.due>0) messageToast("有 ${result.data.due} 条会话提醒，请在通知中心或会话手册查看")
                if (result.data.followed>0) messageToast("有 ${result.data.followed} 个订阅讨论收到新回复")
                val next=notebookWaiting.mapNotNull { item -> item.remindAt?.let {
                    runCatching { java.time.Instant.parse(it).toEpochMilli()-System.currentTimeMillis()+100 }.getOrNull()
                }}.minOrNull()
                val wait=listOfNotNull(next,120000L.takeIf { notebookWaiting.any { it.following } }).minOrNull()
                if(wait!=null) notebookTimer=viewModelScope.launch { delay(wait.coerceIn(5000L,120000L));refreshNotebookAlerts() }
            }
        }
    }

    private fun refreshThreadMetadata(vararg values: String?) {
        if (!sameSession() || !groupMembership || !_routeActive.value) return
        val visible = _uiState.value.messages.mapTo(HashSet()) { it.id }
        values.filterNotNull().filter { it in visible }.forEach { if(threadMetaIds.size<100) threadMetaIds.add(it) }
        if (threadMetaIds.isEmpty() || threadMetaJob?.isActive == true) return
        threadMetaJob = viewModelScope.launch {
            delay(250)
            while (threadMetaIds.isNotEmpty() && sameSession() && groupMembership && _routeActive.value) {
                val ids=threadMetaIds.take(100)
                threadMetaIds.removeAll(ids.toSet())
                val epoch=historyEpoch
                val bearer=currentBearer() ?: return@launch
                val result=chatRepository.socialRequest { threadMeta(bearer,convId,SocialThreadMetaRequest(ids)) }
                if (!sameSession() || epoch!=historyEpoch || !groupMembership) return@launch
                if (result is Resource.Success) {
                    val byId=result.data.items.associateBy { it.id }
                    _uiState.update { state ->
                        var changed=false
                        val rows=state.messages.map { row ->
                            val meta=byId[row.id]
                            if(row.isRecalled || row.id !in ids || row.id in threadMetaIds ||
                                (row.threadParentId==meta?.parent && row.threadReplyCount==meta?.replies)) row
                            else { changed=true;row.copy(threadParentId=meta?.parent,threadReplyCount=meta?.replies ?: 0) }
                        }
                        if(changed) state.copy(messages=rows) else state
                    }
                }
                if(threadMetaIds.isNotEmpty()) delay(250)
            }
        }
    }

    private fun readDraft(): ChatDraftWork {
        val state = _uiState.value
        return ChatDraftWork(state.inputText, state.replyingToMessage?.let {
            ChatDraftQuote(it.id, it.displayName.take(120), it.content.take(400), it.msgType)
        })
    }

    private fun stageDraft(immediate: Boolean = false) {
        workKey?.takeIf { sameSession() }?.let { chatWork.stageDraft(it, readDraft(), immediate) }
    }

    internal fun restoreRecalledDraft(text: String) {
        if (!sameSession() || text.isBlank()) return
        val before = _uiState.value.inputText
        val restored = when {
            before.isBlank() -> text
            before == text -> before
            else -> before + "\n\n" + text
        }
        if (restored.length > 12_000) return messageToast("当前草稿过长，撤回的内容未追加")
        draftRevision++
        _uiState.update {
            it.copy(inputText = restored, replyingToMessage = null, showStickerPanel = false)
        }
        stageDraft(immediate = true)
    }

    internal fun onDirectHistoryCleared() {
        if (!sameSession() || knownGroup == true || _uiState.value.isGroupChat) return
        historyEpoch++
        confirmedTail = null
        confirmedServerTail = null
        historyReady = true
        catchupWindow = null
        needCatchup = false
        needFullCatchup = false
        // A delayed frame from before the server-side clear must not repaint
        // deleted history. The next wake bridges the cleared server view first.
        liveBridgePending = true
        resetAutomaticCatchup()
        recallTombstones.clear()
        _uiState.update {
            it.copy(messages = emptyList(), currentPage = 1, hasMoreHistory = false,
                viewerRecallIds = emptySet(), viewerAccessGeneration = it.viewerAccessGeneration + 1,
                realtimeSync = ChatRealtimeSync.Idle,
                isLoading = false, isLoadingOlder = false, isJumpingToUnread = false, unreadAtEntry = 0)
        }
    }


    private fun restoreChatWork() {
        val key = workKey ?: return
        viewModelScope.launch {
            try {
                val stored = chatWork.load(key)
                if (!sameSession()) return@launch
                if (knownGroup == null) knownGroup = stored.knownGroup
                _uiState.update { state ->
                    val current = state.copy(queuedMessages = stored.pending)
                    if (draftRevision != 0L) current else current.copy(
                        inputText = stored.draft.text,
                        replyingToMessage = stored.draft.quote?.let {
                            ChatMessageDto(id = it.id, senderId = "", senderNickname = it.name,
                                content = it.excerpt, msgType = it.type, createdAt = "")
                        }
                    )
                }
                draftReady = true
                reconcileOutbox(_uiState.value.messages)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                messageToast("无法读取本机待发记录，原稿未覆盖")
            }
        }
    }

    private fun messageToast(message: String) {
        viewModelScope.launch { _eventFlow.emit(ChatEvent.ShowToast(message)) }
    }

    override fun onCleared() {
        workKey?.let(chatWork::flushDraft)
        _uiState.value.photoDraft?.ownedEditFile?.delete()
        super.onCleared()
    }

    internal fun setGroupAlertFocus(focused: Boolean) =
        groupAlerts.setFocus(this, convId.takeIf {
            focused && _routeActive.value && !liveBridgePending && sameSession() && _uiState.value.realtimeSync == ChatRealtimeSync.Idle &&
                (confirmedServerTail == _uiState.value.messages.lastOrNull()?.id)
        })

    fun currentComposerText(): String = uiState.value.inputText

    fun onInputTextChange(text: String) {
        if (text == _uiState.value.inputText || !sameSession()) return
        if (text.length > 12_000) {
            messageToast("草稿太长，单条消息最多发送 5000 字符")
            return
        }
        draftRevision++
        _uiState.update { it.copy(inputText = text) }
        stageDraft()
    }

    fun appendText(text: String) {
        onInputTextChange(_uiState.value.inputText + text)
    }

    // 引用回复
    fun setReplyMessage(message: ChatMessageDto?) {
        if (!sameSession() || _uiState.value.replyingToMessage == message) return
        draftRevision++
        _uiState.update { it.copy(replyingToMessage = message) }
        stageDraft()
    }

    // 表情面板控制
    fun toggleStickerPanel(show: Boolean? = null) {
        val current = _uiState.value.showStickerPanel
        val target = show ?: !current
        _uiState.update { it.copy(showStickerPanel = target) }
        if (target) {
            if (_uiState.value.stickerTab == 2) loadOfficialStickers()
        }
    }

    fun setStickerTab(tab: Int) {
        _uiState.update { it.copy(stickerTab = tab) }
        if (tab == 2) loadOfficialStickers()
    }

    fun loadOfficialStickers(refresh: Boolean = false) {
        val current = _uiState.value
        if (current.loadingOfficial || (!refresh && current.officialLoaded)) return
        _uiState.update { it.copy(loadingOfficial = true, officialError = null) }
        viewModelScope.launch {
            chatRepository.getOfficialStickers().collect { result ->
                when (result) {
                    is Resource.Success -> _uiState.update { s ->
                        s.copy(officialStickers = result.data.series.filter { it.items.isNotEmpty() },
                            loadingOfficial = false, officialLoaded = true)
                    }
                    is Resource.Error -> _uiState.update { it.copy(loadingOfficial = false, officialError = result.message) }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    fun loadAnnouncements() {
        if (!_uiState.value.isGroupChat || _uiState.value.loadingAnnouncements) return
        _uiState.update { it.copy(loadingAnnouncements = true, announcementError = null) }
        viewModelScope.launch {
            chatRepository.getAnnouncements(convId).collect { result ->
                when (result) {
                    is Resource.Success -> _uiState.update { it.copy(announcements = result.data.distinctBy { a -> a.id }, loadingAnnouncements = false) }
                    is Resource.Error -> _uiState.update { it.copy(loadingAnnouncements = false, announcementError = result.message) }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    fun markAnnouncementRead(id: String) {
        if (_uiState.value.readingAnnouncement != null || _uiState.value.announcements.none { it.id == id && !it.isRead }) return
        _uiState.update { it.copy(readingAnnouncement = id) }
        viewModelScope.launch {
            try {
                if (chatRepository.markAnnouncementRead(convId, id)) {
                    _uiState.update { s -> s.copy(announcements = s.announcements.map { if (it.id == id) it.copy(isRead = true) else it }) }
                } else {
                    _uiState.update { it.copy(announcementError = "未能标记已读，请重试。") }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { _uiState.update { it.copy(announcementError = "未能标记已读，请重试。") } }
            finally { _uiState.update { it.copy(readingAnnouncement = null) } }
        }
    }

    // 群设置抽屉
    private fun badgeKey(account: String) = "badges/$account/$convId"

    fun setShowGroupBadges(enabled: Boolean) {
        val state = _uiState.value
        val account = state.currentUserId ?: return
        if (!state.isGroupChat) return
        badgePrefs.edit().putBoolean(badgeKey(account), enabled).apply()
        _uiState.update { it.copy(showGroupBadges = enabled) }
        if (enabled) ensureGroupMembers()
    }

    fun ensureGroupMembers() {
        val state = _uiState.value
        if (state.isGroupChat && !state.groupMembersReady && !state.groupMembersError) loadGroupMembers()
    }

    fun applyGroupDetails(room: top.deepcommunity.app.data.model.GroupRoomDto) {
        if (!sameSession() || !groupMembership || room.id != convId || !room.isMember || !_uiState.value.isGroupChat) return
        _uiState.update { it.copy(chatTitle = room.name, groupRoom = room, groupAnnouncement = room.announcement.orEmpty(),
            myRole = room.myRole ?: it.myRole) }
    }

    fun toggleGroupInfoSheet(show: Boolean) {
        _uiState.update { it.copy(showGroupInfoSheet = show) }
        if (show && _uiState.value.isGroupChat) {
            loadGroupMembers()
        }
    }

    /** Profile is scoped to the joined room; never add the virtual account to the real member list. */
    fun ensureArtistProfile() {
        if (!sameSession() || !groupMembership || !_uiState.value.isGroupChat || artistProfileJob?.isActive == true) return
        val now=android.os.SystemClock.elapsedRealtime()
        if (artistProfileAt > 0L && now-artistProfileAt < 20_000L) return
        val epoch=historyEpoch
        artistProfileJob=viewModelScope.launch {
            val profile=chatRepository.getArtistProfile(convId)
            if (sameSession() && groupMembership && epoch==historyEpoch && _uiState.value.isGroupChat) {
                artistProfileAt=android.os.SystemClock.elapsedRealtime()
                _uiState.update { it.copy(artistProfile=profile) }
            }
        }
    }

    fun loadGroupMembers() {
        if (!sameSession() || !groupMembership || !_uiState.value.isGroupChat || groupMembersJob?.isActive == true) return
        val epoch=historyEpoch
        groupMembersJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingGroupMembers=true,groupMembersError=false) }
            try {
                val bearer=currentBearer() ?: return@launch
                val members=when(val result=chatRepository.socialRequest { members(bearer,convId) }) {
                    is Resource.Success -> result.data.distinctBy { it.userId }
                    is Resource.Error -> error(result.message)
                    Resource.Loading -> error("成员列表未确认")
                }
                if (!sameSession() || epoch!=historyEpoch || !groupMembership) return@launch
                val myRole=members.firstOrNull { it.userId==_uiState.value.currentUserId }?.role
                _uiState.update { it.copy(groupMembers=members,groupMembersReady=true,groupMembersError=false,
                    myRole=myRole ?: it.myRole) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if(sameSession() && epoch==historyEpoch) _uiState.update { it.copy(groupMembersError=true) } }
            finally { if(sameSession() && epoch==historyEpoch) _uiState.update { it.copy(isLoadingGroupMembers=false) } }
        }
    }

    private var moderationJob: kotlinx.coroutines.Job? = null
    private fun moderate(target: String, call: suspend ChatSocialApi.(String) -> Response<top.deepcommunity.app.data.model.SocialActionReceipt>) {
        if (!mayManageTarget(target) || moderationJob?.isActive==true) return
        moderationJob=viewModelScope.launch {
            try {
                val result=social { bearer,_ -> call(bearer) }
                messageToast(result.message ?: "操作已完成")
                loadGroupMembers()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { messageToast(e.message ?: "操作未确认，请核对") }
        }
    }

    fun kickMember(userId: String) {
        if (_uiState.value.groupMembers.firstOrNull { it.userId==userId }?.role=="owner") return
        moderate(userId) { bearer -> kick(bearer,convId,KickMemberRequest(userId)) }
    }

    fun updateMemberRole(userId: String, newRole: String) {
        if (_uiState.value.myRole!="owner" && siteChatRole !in listOf("admin","super_admin")) return
        if (_uiState.value.groupMembers.firstOrNull { it.userId==userId }?.role=="owner" || newRole !in listOf("member","admin")) return
        moderate(userId) { bearer -> role(bearer,convId,userId,UpdateMemberRoleRequest(newRole)) }
    }

    fun leaveCurrentGroup(onSuccess: () -> Unit) {
        viewModelScope.launch {
            chatRepository.leaveGroup(convId).collect { result ->
                when (result) {
                    is Resource.Success -> onSuccess()
                    is Resource.Error -> _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    fun blockUser(username: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            userRepository.blockUser(username).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ChatEvent.ShowToast("已将 @$username 加入黑名单"))
                        onSuccess()
                    }
                    is Resource.Error -> _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    // 消息撤回
    private var recallJob: kotlinx.coroutines.Job? = null
    fun recallMessage(message: ChatMessageDto) {
        if (!canRecallSocial(message) || recallJob?.isActive==true) return
        val group=_uiState.value.isGroupChat
        val epoch=historyEpoch
        recallJob=viewModelScope.launch {
            try {
                social { bearer,_ -> if(group) recallGroup(bearer,convId,message.id) else recallDirect(bearer,message.id) }
                if (!sameSession() || epoch!=historyEpoch) return@launch
                applyRealtimeRecall(group,message.id)
                if(group) refreshThreadMetadata(message.threadParentId)
                messageToast("已撤回一条消息")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { if(sameSession() && epoch==historyEpoch) messageToast(e.message ?: "撤回未确认") }
        }
    }

    internal fun canStageSharedChatPhoto(group: Boolean): Boolean {
        val state = _uiState.value
        return sameSession() && draftReady && historyReady && knownGroup == group &&
            (!group || groupMembership) && state.groupAccessNotice == null &&
            state.photoDraft == null && !state.isSending && !state.isUploadingImage
    }

    internal fun stageSharedChatPhoto(source: Uri, group: Boolean, ownedEditFile: java.io.File? = null): Boolean {
        if (source.scheme != "content" || !canStageSharedChatPhoto(group)) return false
        setChatPhoto(source, ownedEditFile)
        return _uiState.value.photoDraft?.source == source
    }

    internal fun stageChatPhoto(source: Uri) {
        if (!sameSession()) return
        if (source.scheme != "content") return messageToast("无法从相册读取这张图片")
        if (!draftReady || knownGroup == null) return messageToast("会话尚未加载，请稍后选图")
        setChatPhoto(source, null)
    }

    private fun setChatPhoto(source: Uri, ownedEditFile: java.io.File?) {
        val state = _uiState.value
        if (!sameSession() || state.isSending || state.isUploadingImage) return
        val old = state.photoDraft
        val next = if (old?.source == source) old.copy(error = null)
            else ChatPhotoDraft(source, old?.caption ?: state.inputText, ownedEditFile = ownedEditFile)
        _uiState.value = state.copy(photoDraft = next, showStickerPanel = false)
        if (old?.ownedEditFile != next.ownedEditFile) old?.ownedEditFile?.delete()
    }

    internal fun replaceChatPhotoWithEdit(expected: Uri, edited: top.deepcommunity.app.ui.common.QuickEditedImage): Boolean {
        if (_uiState.value.photoDraft?.source != expected) return false
        setChatPhoto(edited.uri, edited.file)
        return _uiState.value.photoDraft?.source == edited.uri
    }

    internal fun blockChatPhotoAfterEditFailure(expected: Uri) {
        _uiState.update { state ->
            val draft = state.photoDraft
            if (draft?.source != expected) state
            else state.copy(photoDraft = draft.copy(editApplyFailed = true))
        }
    }

    internal fun editChatPhotoCaption(caption: String) {
        if (!sameSession()) return
        val nextLength = photoCaptionLength(caption)
        _uiState.update { state ->
            val old = state.photoDraft
            if (old == null || state.isSending || state.isUploadingImage || caption.length > 12_000 ||
                (nextLength > CHAT_PHOTO_CAPTION_MAX && nextLength >= photoCaptionLength(old.caption))
            ) state
            else state.copy(photoDraft = old.copy(caption = caption, error = null))
        }
    }

    internal fun removeChatPhoto() {
        val state = _uiState.value
        if (state.isSending || state.isUploadingImage) return
        _uiState.value = state.copy(photoDraft = null)
        state.photoDraft?.ownedEditFile?.delete()
    }

    private fun failChatPhoto(source: Uri, message: String) {
        if (!sameSession()) return
        _uiState.update { state ->
            val photo = state.photoDraft
            if (photo?.source != source) state
            else state.copy(photoDraft = photo.copy(error = message))
        }
    }

    /** This is the only upload entry. Choosing/previewing/replacing never sends. */
    internal fun sendChatPhoto() {
        val key = workKey ?: return
        val bearer = currentBearer() ?: return
        val kind = knownGroup ?: return messageToast("会话尚未加载，图片未发送")
        val state = _uiState.value
        val photo = state.photoDraft ?: return
        if (kind && !groupMembership) return failChatPhoto(photo.source, "未能验证群成员资格，图片未发送")
        if (photo.editApplyFailed) return messageToast("请重新应用图片编辑，或换一张图片")
        if (photoCaptionLength(photo.caption) > CHAT_PHOTO_CAPTION_MAX)
            return failChatPhoto(photo.source, "说明过长，请缩短后发送")
        if (!draftReady || state.isSending || state.isUploadingImage || !chatWork.reserve(key)) return
        val captured = readDraft()
        val revision = draftRevision
        _uiState.update { it.copy(isUploadingImage = true, photoDraft = photo.copy(error = null)) }
        viewModelScope.launch {
            try {
                val path = photo.readyUploadPath ?: run {
                    val resolver = context.contentResolver
                    val mediaType = withContext(Dispatchers.IO) {
                        resolver.getType(photo.source)?.takeIf { it.startsWith("image/") }
                            ?.toMediaTypeOrNull() ?: "image/*".toMediaTypeOrNull()
                    }
                    val body = object : RequestBody() {
                        override fun contentType() = mediaType
                        // Upload quota is not idempotent; leave an ambiguous
                        // failure visible instead of letting OkHttp resend it.
                        override fun isOneShot() = true
                        override fun writeTo(sink: BufferedSink) {
                            copyChatUploadSource(sink) { resolver.openInputStream(photo.source) }
                        }
                    }
                    if (!sameSession() || (kind && !groupMembership)) return@launch
                    val part = MultipartBody.Part.createFormData("file", photo.ownedEditFile?.let { "chat_photo.${it.extension}" } ?: "chat_photo.jpg", body)
                    when (val result = chatRepository.uploadChatImage(bearer, part)) {
                        is Resource.Success -> uploadChatPhotoPath(result.data.finalUrl)
                            ?: return@launch failChatPhoto(photo.source, "图片地址未确认，请重试")
                        is Resource.Error -> return@launch failChatPhoto(photo.source, result.message)
                        is Resource.Loading -> return@launch failChatPhoto(photo.source, "上传结果未确认，请重试")
                    }
                }
                if (!sameSession() || (kind && !groupMembership)) return@launch
                _uiState.update { current ->
                    current.copy(photoDraft = current.photoDraft?.copy(readyUploadPath = path))
                }
                val content = chatPhotoMessage(photo.caption, path)
                    ?: return@launch failChatPhoto(photo.source, "图片和说明超过单条消息上限，请缩短说明")
                val item = queued(content, captured.quote?.id, kind, "图片消息")
                _uiState.update { it.copy(isSending = true, activeSendId = item.clientId) }
                var stored = false
                queueAndSend(key, item, captured, revision, clearText = chatPhotoConsumesComposer(photo.caption, captured.text),
                    onQueued = {
                        stored = true
                        _uiState.update { it.copy(isUploadingImage = false, photoDraft = null) }
                        photo.ownedEditFile?.delete()
                    })
                if (!stored) failChatPhoto(photo.source, "图片未写入待发箱；原草稿与预览均已保留")
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                failChatPhoto(photo.source, "暂时无法读取或发送图片，请重试或换一张")
            } finally {
                finishSending(key)
            }
        }
    }

    // 摇骰子
    fun rollDice() {
        val state = _uiState.value
        if (state.isRollingDice) return
        if (!state.isGroupChat || !groupMembership) return messageToast("加入群聊后才能掷骰子。")
        val account = workKey?.account ?: return messageToast("请先登录。")
        val bearer = currentBearer() ?: return messageToast("登录已失效，请重新登录。")
        val epoch = historyEpoch
        _uiState.update { it.copy(isRollingDice = true) }
        viewModelScope.launch {
            fun stillHere() = epoch == historyEpoch && sameSession() && groupMembership && _uiState.value.isGroupChat
            try {
                when (val outcome = submitGroupDice(
                    roomId = convId,
                    accountId = account,
                    stillCurrent = ::stillHere,
                    postOnce = { chatRepository.rollDiceOnce(convId, bearer) },
                    existing = { _uiState.value.messages },
                    readLatest = {
                        withTimeoutOrNull(3_500) {
                            chatRepository.chatHistoryPage(convId, group = true, bearer = bearer, cursor = null, size = 50)
                                ?.ascending?.takeIf { pageMatchesConversation(true, it) }
                        }
                    }
                )) {
                    is GroupDiceOutcome.Visible -> {
                        if (!stillHere()) return@launch
                        if (_uiState.value.viewingMentionHistory) {
                            messageToast("骰子已发送，返回最新消息可查看。")
                            return@launch
                        }
                        _uiState.update { current ->
                            val (messages, _) = mergeConversationMessages(current.messages, listOf(outcome.row), group = true)
                            current.copy(messages = messages)
                        }
                        // Usual coalesced read fills any intervening messages; exact dice is already visible.
                        scheduleChatCatchup()
                        _eventFlow.emit(ChatEvent.ScrollToBottom)
                    }
                    is GroupDiceOutcome.AwaitingHistory -> {
                        if (!stillHere()) return@launch
                        if (!_uiState.value.viewingMentionHistory) scheduleChatCatchup(resume = true)
                        messageToast(if (outcome.accepted) {
                            "骰子已发送，正在同步聊天记录。"
                        } else {
                            "暂未确认骰子结果，请先查看最新消息，不会自动重掷。"
                        })
                    }
                    is GroupDiceOutcome.Rejected -> if (stillHere()) {
                        messageToast(outcome.reason.ifBlank { "当前无法掷骰子。" })
                    }
                    GroupDiceOutcome.StaleSession -> Unit
                }
            } finally {
                _uiState.update { it.copy(isRollingDice = false) }
            }
        }
    }

    // 收藏到表情
    fun collectSticker(url: String) = stickerShelf.collect(url, ::messageToast)

    // 禁言与解禁
    fun muteMember(targetUserId: String, durationMinutes: Int = 60) =
        moderate(targetUserId) { bearer -> mute(bearer,convId,targetUserId,MuteMemberRequest(durationMinutes)) }

    fun unmuteMember(targetUserId: String) =
        moderate(targetUserId) { bearer -> unmute(bearer,convId,targetUserId) }

    private var checkinRefreshJob: kotlinx.coroutines.Job? = null
    private var lastCheckinFetchMs = Long.MIN_VALUE
    private var unconfirmedCheckin: GroupCheckinAttempt? = null

    private data class GroupCheckinAttempt(
        val beijingDay: java.time.LocalDate,
        val preflight: QuickGroupCheckin.Ready,
        val item: ChatQueuedMessage,
    )

    fun refreshGroupCheckinOnResume() {
        val age = android.os.SystemClock.elapsedRealtime() - lastCheckinFetchMs
        if (lastCheckinFetchMs == Long.MIN_VALUE || age >= 1_000L) loadGroupCheckinStatus()
    }

    fun loadGroupCheckinStatus() {
        if (!_uiState.value.isGroupChat || !groupMembership || _uiState.value.isRunningQuickCheckin ||
            checkinRefreshJob?.isActive == true) return
        val bearer = currentBearer() ?: return
        val epoch = historyEpoch
        checkinRefreshJob = viewModelScope.launch {
            val result = chatRepository.groupCheckinStatus(convId, bearer)
            if (result is Resource.Success && epoch == historyEpoch && sameSession() && groupMembership) {
                lastCheckinFetchMs = android.os.SystemClock.elapsedRealtime()
                _uiState.update { it.copy(groupCheckinStatus = result.data) }
            }
        }
    }

    internal fun runGroupQuickCheckin() {
        val state = _uiState.value
        if (!state.isGroupChat || !groupMembership) return messageToast("加入群聊后才能群签到。")
        if (state.isRunningQuickCheckin) return
        val key = workKey ?: return messageToast("请先登录。")
        val bearer = currentBearer() ?: return messageToast("登录已失效，请重新登录。")
        if (state.isSending || state.isUploadingImage || !chatWork.reserve(key)) {
            return messageToast("正在发送消息，请稍后签到。")
        }
        val initial = quickGroupCheckinStatus(state.groupCheckinStatus)
        val epoch = historyEpoch
        checkinRefreshJob?.cancel()
        _uiState.update { it.copy(isRunningQuickCheckin = true) }
        viewModelScope.launch {
            fun stillHere() = epoch == historyEpoch && sameSession() && groupMembership && _uiState.value.isGroupChat
            try {
                val fresh = when (val result = chatRepository.groupCheckinStatus(convId, bearer)) {
                    is Resource.Success -> result.data
                    is Resource.Error -> {
                        if (stillHere()) messageToast(result.message)
                        return@launch
                    }
                    is Resource.Loading -> return@launch
                }
                if (!stillHere()) return@launch
                lastCheckinFetchMs = android.os.SystemClock.elapsedRealtime()
                _uiState.update { it.copy(groupCheckinStatus = fresh) }
                val ready = when (val decision = quickGroupCheckinStatus(fresh)) {
                    is QuickGroupCheckin.Blocked -> {
                        if (decision.label != "已签到") messageToast(decision.reason)
                        return@launch
                    }
                    is QuickGroupCheckin.Ready -> decision
                }
                // A tap on 「已签到」 or a stale/unread label checks the status only.
                if (initial !is QuickGroupCheckin.Ready || initial.word != ready.word) {
                    messageToast("群签到状态已更新，再点一下即可签到。")
                    return@launch
                }
                val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"))
                val pending = unconfirmedCheckin?.takeIf { it.beijingDay == today && it.preflight == ready }
                val item = pending?.item ?: queued(ready.word, replyId = null, group = true, attachmentLabel = null)
                unconfirmedCheckin = GroupCheckinAttempt(today, ready, item)
                // Same signed send and idempotency contract as regular messages, without writing a
                // time-limited check-in to the outbox or altering the existing composer/reply.
                when (val result = chatRepository.sendQueued(convId, bearer, item)) {
                    is Resource.Success -> {
                        if (!stillHere()) return@launch
                        val sent = result.data
                        if (sent.senderId != key.account || sent.clientMsgId != item.clientId || sent.roomId != convId) {
                            messageToast("群签到发送结果未确认，重试前将重新检查状态。")
                            return@launch
                        }
                        unconfirmedCheckin = null
                        val previousTail = _uiState.value.timelineEdge().tailKey
                        _uiState.update { current ->
                            val timeline = if (current.messages.any { it.id == sent.id || it.clientMsgId == item.clientId })
                                current.messages else current.messages + sent
                            val updated = if (sent.msgType == "checkin") fresh.copy(
                                used = ready.used + 1,
                                remaining = fresh.remaining?.let { (it - 1).coerceAtLeast(0) },
                                doneSlots = fresh.doneSlots.orEmpty() + ready.slot,
                            ) else fresh
                            current.copy(messages = timeline, groupCheckinStatus = updated,
                                groupCheckinReceipt = if (sent.msgType == "checkin") current.groupCheckinReceipt + 1
                                    else current.groupCheckinReceipt)
                        }
                        scheduleChatCatchup()
                        if (_uiState.value.timelineEdge().tailKey != previousTail)
                            _eventFlow.emit(ChatEvent.TimelineGrew(previousTail))
                        if (sent.msgType != "checkin") messageToast("消息已发送，但服务器未计入群签到。")
                        val latest = chatRepository.groupCheckinStatus(convId, bearer)
                        if (latest is Resource.Success && stillHere()) {
                            _uiState.update { it.copy(groupCheckinStatus = latest.data) }
                        }
                    }
                    is Resource.Error -> if (stillHere()) messageToast(result.message)
                    is Resource.Loading -> Unit
                }
            } finally {
                chatWork.release(key)
                if (sameSession()) _uiState.update { it.copy(isRunningQuickCheckin = false) }
            }
        }
    }

    private var confirmedTail: String? = null

    internal suspend fun confirmVisibleTail(id: String) {
        val state = _uiState.value
        val last = state.messages.lastOrNull() ?: return
        if (!_routeActive.value || liveBridgePending || !sameSession() || last.id != id || confirmedTail == id || state.isLoading ||
            state.viewingMentionHistory || state.mentionToPosition != null ||
            state.realtimeSync != ChatRealtimeSync.Idle || confirmedServerTail != id) return
        val epoch = historyEpoch
        if (chatRepository.acknowledgeVisible(convId, state.isGroupChat, last) && epoch == historyEpoch && sameSession()) {
            confirmedTail = id
        }
    }

    internal fun mentionPositioned(id: String) {
        _uiState.update { if (it.mentionToPosition == id) it.copy(mentionToPosition = null) else it }
    }

    /** Explicit reference upload + standalone request. The private token never enters disk outbox or draft. */
    internal suspend fun submitArtistReference(source: Uri, prompt: String): String? {
        val key = workKey ?: return "请先登录"
        val bearer = currentBearer() ?: return "请重新登录"
        val state = _uiState.value
        val profile = state.artistProfile?.takeIf { it.enabled && it.intentEnabled && it.imageToImageEnabled }
            ?: return "画师参考图功能未开启"
        val nickname=profile.nickname?.takeIf { it.isNotBlank() } ?: return "画师暂不可用"
        val artistId=profile.id ?: return "画师暂不可用"
        if (!groupMembership || !state.isGroupChat || state.isSending || state.isUploadingImage || !chatWork.reserve(key)) return "群聊或发送状态已变化"
        val epoch = historyEpoch
        val requestText = prompt.trim()
        fun valid() = epoch == historyEpoch && sameSession() && groupMembership && _uiState.value.isGroupChat
        try {
            if (requestText.isEmpty() || requestText.length > 400) return "请输入 1–400 字的绘画要求"
            _uiState.update { it.copy(isUploadingImage = true) }
            val payload = withContext(Dispatchers.IO) {
                val resolver = context.contentResolver
                val type = resolver.getType(source)?.lowercase()?.takeIf { it in setOf("image/png","image/jpeg","image/webp") }
                    ?: throw java.io.IOException("请选择 PNG、JPEG 或 WebP 图片")
                val bytes = resolver.openInputStream(source)?.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(16_384)
                    while (true) {
                        val size = input.read(buffer)
                        if (size < 0) break
                        if (out.size() + size > 8 * 1024 * 1024) throw java.io.IOException("参考图不能超过 8 MB")
                        out.write(buffer,0,size)
                    }
                    out.toByteArray()
                } ?: throw java.io.IOException("无法读取参考图")
                if(bytes.isEmpty()) throw java.io.IOException("图片为空")
                type to bytes
            }
            if (!valid()) return "账号或群聊已变化，未发送"
            val body=object : RequestBody() {
                override fun contentType()=payload.first.toMediaTypeOrNull()
                override fun contentLength()=payload.second.size.toLong()
                override fun isOneShot()=true
                override fun writeTo(sink: BufferedSink) { sink.write(payload.second) }
            }
            val ref = when(val uploaded=chatRepository.uploadArtistReference(bearer,convId,body)) {
                is Resource.Success -> uploaded.data.referenceId
                is Resource.Error -> return uploaded.message
                Resource.Loading -> return "参考图上传结果未确认"
            }
            if (!valid() || !runCatching { UUID.fromString(ref).toString().equals(ref,true) }.getOrDefault(false)) return "参考图回执无效，未发送"
            val mention=top.deepcommunity.app.core.common.botMentionHandle(top.deepcommunity.app.core.common.ARTIST_USERNAME,nickname,true,
                state.groupMembers.filter { it.userId!=artistId }.flatMap { listOf(it.username,it.displayName) })
            val item=queued("@"+mention+" "+requestText+"\n[参考图:"+ref+"]",null,true,"参考图")
            _uiState.update { it.copy(isSending = true,activeSendId=item.clientId) }
            return when(val sent=chatRepository.sendQueued(convId,bearer,item)) {
                is Resource.Success -> if (valid() && sent.data.senderId==key.account && sent.data.roomId==convId) {
                    scheduleChatCatchup()
                    artistProfileAt=0L
                    ensureArtistProfile()
                    null
                } else "发送回执未确认，请先查看群消息"
                is Resource.Error -> "消息未确认，请先检查群记录，避免重复生成"
                Resource.Loading -> "消息未确认，请先检查群记录"
            }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { return "参考图不可读取、超过 8 MB 或格式不支持" }
        finally { finishSending(key) }
    }

    internal suspend fun galleryPage(kind: String, cursor: String?, author: String? = null,
        dayFrom: String? = null, dayUntil: String? = null): Resource<top.deepcommunity.app.data.model.GroupGalleryPage> {
        val bearer = currentBearer() ?: return Resource.Error("请重新登录", 401)
        if (!groupMembership || !_uiState.value.isGroupChat) return Resource.Error("请先加入群聊", 403)
        val epoch = historyEpoch
        val result = chatRepository.getGroupGallery(bearer, convId, kind, cursor, author, dayFrom, dayUntil)
        return if (epoch == historyEpoch && sameSession() && groupMembership) result else Resource.Error("群聊已变化", 403)
    }

    internal suspend fun galleryFavorite(item: top.deepcommunity.app.data.model.GroupGalleryItem, desired: Boolean): Resource<Boolean> {
        val bearer = currentBearer() ?: return Resource.Error("请重新登录")
        if (!groupMembership || !_uiState.value.isGroupChat || item.kind != "artist" || item.status != "done" || item.images.isEmpty())
            return Resource.Error("仅能收藏当前群聊中已完成的 AI 画作")
        val epoch = historyEpoch
        val result = chatRepository.setGroupGalleryFavorite(bearer, convId, item.messageId, desired)
        if (epoch != historyEpoch || !sameSession() || !groupMembership) return Resource.Error("群聊已变化")
        return when(result) {
            is Resource.Success -> Resource.Success(result.data.favorited)
            is Resource.Error -> Resource.Error(result.message)
            Resource.Loading -> Resource.Error("收藏状态未确认")
        }
    }

    internal fun locateGalleryMessage(id: String) {
        if (!sameSession() || !groupMembership || !_uiState.value.isGroupChat) return
        viewModelScope.launch {
            val epoch = historyEpoch
            val bearer = currentBearer() ?: return@launch
            if (exactMentionInPage(_uiState.value.messages, convId, id, recallTombstones)) {
                _uiState.update { it.copy(mentionToPosition = id) }
                return@launch
            }
            val page = withTimeoutOrNull(8_000) { findOlderMention(id, bearer, epoch) }
            if (epoch != historyEpoch || !sameSession() || !groupMembership) return@launch
            if (page == null || !exactMentionInPage(page.ascending, convId, id, recallTombstones)) {
                _eventFlow.emit(ChatEvent.ShowToast("原消息已不可见或暂时无法加载"))
                return@launch
            }
            recordViewerRecalls(true, page.ascending)
            _uiState.update { it.copy(messages = page.ascending.distinctBy { it.id }.map { row -> rememberRecall(true, row) },
                mentionToPosition = id, viewingMentionHistory = true, hasMoreHistory = page.hasMore, currentPage = 1) }
        }
    }

    private fun loadHistory() {
        if (knownGroup == true) {
            loadGroupHistory()
            return
        }
        val epoch = historyEpoch
        viewModelScope.launch {
            checkUnreadForConversation()
            chatRepository.getMessages(convId, page = 1, size = 50).collect { result ->
                if (epoch != historyEpoch || !sameSession()) return@collect
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true) }
                    is Resource.Success -> {
                        if (!pageMatchesConversation(false, result.data)) {
                            _uiState.update { it.copy(isLoading = false, realtimeSync = ChatRealtimeSync.Reload) }
                            return@collect
                        }
                        rememberConversationKind(false)
                        recordViewerRecalls(false, result.data)
                        _uiState.update {
                            it.copy(
                                messages = result.data.distinctBy { it.id }.map { rememberRecall(false, it) },
                                realtimeSync = ChatRealtimeSync.Idle,
                                isGroupChat = false,
                                chatTitle = directPeerSnapshot?.displayName ?: entryHint.title.takeUnless { entryHint.group || it == "会话详情" } ?: "私信会话",
                                isLoading = false,
                                currentPage = 1,
                                hasMoreHistory = result.data.size >= 50
                            )
                        }
                        initialServerPage(result.data)
                    }
                    is Resource.Error -> {
                        loadGroupHistory()
                    }
                }
            }
        }
    }

    private fun loadGroupHistory() {
        val epoch = historyEpoch
        _uiState.update { it.copy(isLoading = true, entryGroupHint = true,
            chatTitle = if (it.chatTitle == "会话详情") "群聊" else it.chatTitle) }
        viewModelScope.launch {
            val bearer = currentBearer() ?: run {
                clearUnreadableGroup("登录状态已变化，请返回会话列表。")
                return@launch
            }
            val room = verifyGroupAccess(epoch, bearer) ?: return@launch
            val page = chatRepository.chatHistoryPage(convId, group = true, bearer = bearer, cursor = null, size = 50)
            if (epoch != historyEpoch || !sameSession()) return@launch
            if (page == null || !pageMatchesConversation(true, page.ascending)) {
                _uiState.update { it.copy(isLoading = false, realtimeSync = ChatRealtimeSync.Reload) }
                return@launch
            }
            val mention = requestedMention
            requestedMention = null
            val recent = mention?.takeIf { exactMentionInPage(page.ascending, convId, it, recallTombstones) }
            val historical = if (mention != null && recent == null &&
                page.ascending.none { it.id == mention }) withTimeoutOrNull(8_000) {
                findOlderMention(mention, bearer, epoch)
            } else null
            if (epoch != historyEpoch || !sameSession()) return@launch

            val shown = historical ?: page
            // Re-check after the fetch: a websocket recall can invalidate the anchor.
            val position = mention?.takeIf { exactMentionInPage(shown.ascending, convId, it, recallTombstones) }
            val anchorIsHistorical = historical != null && position != null
            val display = if (anchorIsHistorical) shown else page
            rememberConversationKind(true)
            recordViewerRecalls(true, display.ascending)
            _uiState.update {
                it.copy(messages = display.ascending.distinctBy { it.id }.map { item -> rememberRecall(true, item) },
                    realtimeSync = ChatRealtimeSync.Idle, isGroupChat = true, chatTitle = room.name,
                    groupAccessNotice = null, isLoading = false, currentPage = 1, hasMoreHistory = display.hasMore,
                    mentionToPosition = position, viewingMentionHistory = anchorIsHistorical,
                    mentionUnavailable = mention != null && position == null)
            }
            // Secondary group metadata is requested by the resumed UI after the first
            // authoritative timeline has been measured, not in the entrance burst.
            if (!anchorIsHistorical) initialServerPage(page.ascending)
        }
    }

    private suspend fun findOlderMention(
        id: String, bearer: String, epoch: Long,
    ): ChatHistoryPage<ChatMessageDto>? {
        val context = (mentionRepository.getContext(convId, id) as? MentionLoad.Success)?.value ?: return null
        if (epoch != historyEpoch || !sameSession() || !groupMembership) return null
        val anchor = context.rows[context.anchorIndex]
        // Start after a few real newer messages to leave room to center the target.
        // Fall back to the inclusive anchor if a dense set of recalls filled that page.
        val candidates = listOf(context.rows.last(), anchor).distinctBy { it.id }
        for (row in candidates) {
            val cursor = inclusiveMentionCursor(row.id, row.createdAt) ?: continue
            val page = chatRepository.chatHistoryPage(convId, true, bearer, cursor, size = 50) ?: continue
            if (epoch != historyEpoch || !sameSession() || !groupMembership) return null
            if (pageMatchesConversation(true, page.ascending) &&
                exactMentionInPage(page.ascending, convId, id, recallTombstones)) return page
        }
        return null
    }

    private suspend fun verifyGroupAccess(epoch: Long, bearer: String): top.deepcommunity.app.data.model.GroupRoomDto? {
        // A cold launch can race the network coming online or a session
        // rotation. Keep content locked while the proof is pending; do not
        // flash a manual verification screen for a single transient failure.
        var proof = withTimeoutOrNull(7_000) {
            chatRepository.verifyMemberRoom(convId, bearer)
        } ?: Resource.Error("群成员验证超时")
        if (epoch != historyEpoch || !sameSession()) return null
        if (proof is Resource.Error && retryTransientGroupProof(proof.code)) {
            delay(350)
            if (epoch != historyEpoch || !sameSession()) return null
            val refreshed = currentBearer() ?: run {
                clearUnreadableGroup("登录状态已变化，请返回会话列表。")
                return null
            }
            proof = withTimeoutOrNull(4_000) {
                chatRepository.verifyMemberRoom(convId, refreshed)
            } ?: Resource.Error("群成员验证超时")
        }
        if (epoch != historyEpoch || !sameSession()) return null
        val room = (proof as? Resource.Success)?.data
        if (room == null) {
            val message = if (proof is Resource.Success) "该群不可用，或当前账号尚未加入。"
                else "未能验证群成员资格。请检查网络后重试。"
            clearUnreadableGroup(message)
            return null
        }
        groupMembership = true
        _uiState.update { current -> current.copy(chatTitle = room.name, groupAnnouncement = room.announcement.orEmpty(), groupRoom = room,
            groupAccessNotice = null, myRole = room.myRole,
            unreadAtEntry = if (historyReady) current.unreadAtEntry else current.unreadAtEntry.takeIf { it != 0 } ?: room.unreadCount) }
        return room
    }

    private fun clearUnreadableGroup(message: String) {
        knownGroup = true
        groupMembership = false
        galleryChanges.clear()
        artistProfileJob?.cancel(); artistUpdates.clear(); artistProfileAt=0L
        historyReady = false
        _uiState.update { it.copy(chatTitle = "群聊", groupAccessNotice = message, isGroupChat = false,
            messages = emptyList(), isLoading = false, hasMoreHistory = false, unreadAtEntry = 0,
            viewerRecallIds = emptySet(), viewerAccessGeneration = it.viewerAccessGeneration + 1,
            groupAnnouncement = "", groupRoom = null, announcements = emptyList(), groupMembers = emptyList(), groupMembersReady = false, artistProfile = null,
            groupCheckinStatus = null, myRole = null, realtimeSync = ChatRealtimeSync.Reload,
            mentionToPosition = null, viewingMentionHistory = false) }
    }

    private fun checkUnreadForConversation() {
        val epoch = historyEpoch
        viewModelScope.launch {
            chatRepository.getConversations().collect { res ->
                if (epoch != historyEpoch || !sameSession()) return@collect
                if (res is Resource.Success) {
                    val c = res.data.find { it.id == convId }
                    if (c != null) directPeerSnapshot = c
                    if (c != null && c.unreadCount > 0 && _uiState.value.unreadAtEntry == 0) {
                        _uiState.update { it.copy(unreadAtEntry = c.unreadCount) }
                    }
                }
            }
        }
    }

    // 往上滑动翻页加载更早的历史聊天记录 (对齐 Web 端，并校准滚动偏移量)
    fun loadOlderHistory() {
        loadMoreHistory()
    }

    fun loadMoreHistory() {
        val state = _uiState.value
        if (state.isLoadingOlder || state.isJumpingToUnread || !state.hasMoreHistory) return
        val epoch = historyEpoch
        _uiState.update { it.copy(isLoadingOlder = true) }
        viewModelScope.launch {
            try {
                if (!readOlderPage(epoch)) messageToast("更早的消息未加载，请重试")
            } finally {
                if (epoch == historyEpoch) _uiState.update { it.copy(isLoadingOlder = false) }
            }
        }
    }

    private suspend fun readOlderPage(epoch: Long): Boolean {
        if (epoch != historyEpoch || !sameSession()) return false
        val oldest = _uiState.value.messages.firstOrNull() ?: return false
        val group = knownGroup ?: return false
        if (group && !groupMembership) return false
        val bearer = currentBearer() ?: return false
        val cursor = olderChatCursor(group, oldest.id, oldest.createdAt, oldest.seqId)
        val page = chatRepository.chatHistoryPage(convId, group, bearer, cursor, size = 50) ?: return false
        if (epoch != historyEpoch || !sameSession()) return false
        if (!pageMatchesConversation(group, page.ascending)) return false
        val existing = _uiState.value.messages.mapTo(HashSet()) { it.id }
        // An older server might ignore the cursor; don't pretend the history ended.
        if (page.ascending.any { it.id == oldest.id } ||
            (page.ascending.isNotEmpty() && page.ascending.none { it.id !in existing })) return false
        recordViewerRecalls(group, page.ascending)
        _uiState.update { state ->
            val (merged, _) = mergeConversationMessages(state.messages, page.ascending, group)
            state.copy(messages = merged, currentPage = state.currentPage + 1, hasMoreHistory = page.hasMore)
        }
        reconcileOutbox(page.ascending)
        return true
    }

    fun jumpToUnread() {
        val state = _uiState.value
        val unread = state.unreadAtEntry
        if (unread <= 0 || state.isJumpingToUnread || state.isLoadingOlder) return
        val epoch = historyEpoch
        _uiState.update { it.copy(isJumpingToUnread = true) }
        viewModelScope.launch {
            try {
                val pagesNeeded = ((unread.toLong() + 49) / 50).coerceIn(1, 6).toInt()
                while (epoch == historyEpoch && _uiState.value.currentPage < pagesNeeded && _uiState.value.hasMoreHistory) {
                    if (!readOlderPage(epoch)) {
                        if (epoch == historyEpoch) messageToast("未读位置暂时无法加载，请重试")
                        return@launch
                    }
                }
                if (epoch != historyEpoch) return@launch
                val messages = _uiState.value.messages
                _uiState.update { it.copy(unreadAtEntry = 0) }
                if (messages.isNotEmpty()) _eventFlow.emit(ChatEvent.ScrollToIndex((messages.size - unread).coerceAtLeast(0)))
            } finally {
                if (epoch == historyEpoch) _uiState.update { it.copy(isJumpingToUnread = false) }
            }
        }
    }

    fun dismissUnreadBanner() {
        _uiState.update { it.copy(unreadAtEntry = 0) }
    }
    private fun listenRealtime() {
        val openedAtEntry = chatRepository.openedChatConnections.value
        viewModelScope.launch {
            chatRepository.openedChatConnections.collect { stamp ->
                if (stamp != null && stamp != openedAtEntry && stamp.session == sessionGeneration && sameSession()) {
                    scheduleChatCatchup(full = true, resume = true)
                }
            }
        }
        viewModelScope.launch {
            chatRepository.incomingRealtime.mapNotNull { parseChatRealtime(it) }
                .flowOn(Dispatchers.Default).collect { signal ->
                    if (!sameSession() || signal.conversation != convId ||
                        (knownGroup != null && knownGroup != signal.group)) return@collect
                    if (signal.groupRevoked) {
                        // Site frames are directed to the member's own devices
                        // (or all former members after room closure).
                        historyEpoch++
                        catchupWindow = null
                        needCatchup = false
                        needFullCatchup = false
                        liveBridgePending = true
                        resetAutomaticCatchup()
                        clearUnreadableGroup("该群不可用，或当前账号尚未加入。")
                        return@collect
                    }
                    signal.artistFeedback?.let { feedback ->
                        if(groupMembership && _uiState.value.isGroupChat) _eventFlow.emit(ChatEvent.ShowToast(feedback))
                        return@collect
                    }
                    signal.artistUpdate?.let { update ->
                        if (!groupMembership || !_uiState.value.isGroupChat) return@collect
                        val resolved = newerArtistContent(artistUpdates[update.id],update.content) ?: return@collect
                        artistUpdates[update.id]=resolved
                        if(artistUpdates.size>128) artistUpdates.remove(artistUpdates.keys.first())
                        val galleryChanged = galleryChanges.observeArtist(update.id, resolved)
                        _uiState.update { state -> state.copy(
                            galleryRevision=state.galleryRevision + if (galleryChanged) 1 else 0,
                            messages=state.messages.map { row -> if(row.id==update.id) rememberRecall(true,row) else row },
                            replyingToMessage=state.replyingToMessage?.let { if(it.id==update.id) rememberRecall(true,it) else it }
                        ) }
                        return@collect
                    }
                    val recalled = signal.recallId
                    if (recalled != null) {
                        val parent=_uiState.value.messages.firstOrNull { it.id==recalled }?.threadParentId
                        applyRealtimeRecall(signal.group, recalled)
                        if(signal.group)refreshThreadMetadata(parent)
                    } else {
                        signal.message?.let { row ->
                            if (signal.group && groupMembership) recordGalleryRows(listOf(row))
                            if (_routeActive.value) paintLiveMessage(signal.group, row)
                            if(row.effectiveReplyId!=null) _uiState.update { it.copy(socialRevision=it.socialRevision+1) }
                            if(signal.group && row.threadParentId!=null){
                                refreshThreadMetadata(row.threadParentId,row.id)
                                if(notebookWaiting.any { it.scope=="group" && it.room==convId && it.message==row.threadParentId && it.following })refreshNotebookAlerts()
                            }
                        }
                        // Even when the row is already visible, HTTP is the
                        // only authority to bridge gaps and confirm read tail.
                        scheduleChatCatchup()
                    }
                }
        }
        viewModelScope.launch {
            for (ignored in realtimeWakes) {
                // Direct socket paint needs no HTTP round trip for motion.
                // Coalesce a short burst before one authoritative read.
                delay(280)
                val status = _uiState.value.realtimeSync
                if (!sameSession() || !historyReady || !needCatchup || !chatBridgeCanRun(
                        _routeActive.value, _uiState.value.viewingMentionHistory, status, permitPausedAttempt)) continue
                permitPausedAttempt = false
                needCatchup = false
                syncChatWindow()
            }
        }
    }

    private fun recordGalleryRows(rows: List<ChatMessageDto>, previous: List<ChatMessageDto> = emptyList()) {
        val old = previous.associateBy { it.id }
        var changed = false
        for (row in rows) {
            if ((true to row.id) in recallTombstones) continue
            val prior = old[row.id]
            if (row.isRecalled) {
                if (prior != null && !prior.isRecalled && galleryChanges.observeRecall(row.id)) changed = true
            } else if (prior == null || prior.msgType != row.msgType || prior.content != row.content) {
                if (galleryChanges.observe(row)) changed = true
            }
        }
        if (changed) _uiState.update { it.copy(galleryRevision = it.galleryRevision + 1) }
    }

    private fun recordViewerRecalls(group: Boolean, rows: List<ChatMessageDto>) {
        val ids = rows.asSequence().filter { it.isRecalled }.map { it.id }.toList()
        if (ids.isEmpty()) return
        _uiState.update { state -> state.withViewerRecalls(ids, group && groupMembership) }
    }

    private fun applyRealtimeRecall(group: Boolean, id: String) {
        recallTombstones.add(group to id)
        if (recallTombstones.size > 1024) recallTombstones.remove(recallTombstones.first())
        // A recalled ordinary request can also invalidate its linked AI artwork.
        // Do not guess relevance from message type alone.
        val changed = group && groupMembership && galleryChanges.observeRecall(id)
        _uiState.update { state ->
            state.withViewerRecalls(listOf(id), refreshGallery = false).copy(
                galleryRevision = state.galleryRevision + if (changed) 1 else 0,
                socialRevision = state.socialRevision + 1,
                messages = if (knownGroup == group) state.messages.map { row ->
                    when { row.id==id -> row.recalled()
                        row.effectiveReplyId==id || row.threadParentId==id -> row.copy(replySnippet="消息已撤回",threadParentId=row.threadParentId.takeUnless { it==id })
                        else -> row }
                } else state.messages,
                replyingToMessage = state.replyingToMessage?.let { if (knownGroup == group && it.id == id) it.recalled() else it }
            )
        }
    }

    private fun initialServerPage(rows: List<ChatMessageDto>) {
        confirmedServerTail = rows.lastOrNull()?.id
        historyReady = true
        if (!needFullCatchup) liveBridgePending = false
        reconcileOutbox(rows)
        if (needCatchup && _routeActive.value) realtimeWakes.trySend(Unit)
    }

    private fun scheduleOutgoingReconcile() {
        // A write timeout does not by itself revoke the previously verified
        // room membership. Try to bridge without forcing a second membership
        // read on the same broken network; socket reconnect still verifies it.
        permitPausedAttempt = true
        scheduleChatCatchup()
    }

    private fun scheduleChatCatchup(full: Boolean = false, resume: Boolean = false) {
        if (!sameSession()) return
        if (full || resume) {
            liveBridgePending = true
            resetAutomaticCatchup()
        }
        needCatchup = true
        needFullCatchup = needFullCatchup || full
        verifyGroupAfterResume = verifyGroupAfterResume || full || resume
        permitPausedAttempt = permitPausedAttempt || resume
        if (_routeActive.value) realtimeWakes.trySend(Unit)
    }

    private fun resetAutomaticCatchup() {
        automaticCatchupJob?.cancel()
        automaticCatchupJob = null
        automaticCatchupAttempts = 0
    }

    private fun queueAutomaticCatchup(epoch: Long, delayMs: Long) {
        automaticCatchupJob?.cancel()
        if (!_routeActive.value) {
            needCatchup = true
            return
        }
        automaticCatchupJob = viewModelScope.launch {
            delay(delayMs)
            if (!sameSession() || epoch != historyEpoch || !historyReady ||
                _uiState.value.viewingMentionHistory ||
                _uiState.value.realtimeSync == ChatRealtimeSync.Reload) return@launch
            permitPausedAttempt = true
            needCatchup = true
            if (_routeActive.value) realtimeWakes.trySend(Unit)
        }
    }

    private fun retryBridgeSoon(epoch: Long) {
        val wait = chatBridgeRetryDelay(automaticCatchupAttempts) ?: return
        automaticCatchupAttempts++
        queueAutomaticCatchup(epoch, wait)
    }

    /** Authoritative socket rows paint immediately in an established timeline.
     * No read acknowledgement, durable outbox removal or trusted-boundary
     * advancement happens here; the bridged HTTP page does that. */
    private fun paintLiveMessage(group: Boolean, frame: ChatMessageDto) {
        if (!sameSession() || knownGroup != group || (group && !groupMembership) ||
            !pageMatchesConversation(group, listOf(frame))) return
        val previous = _uiState.value
        if (!canPaintLiveMessage(historyReady, liveBridgePending || catchupWindow != null,
                previous.viewingMentionHistory || previous.mentionToPosition != null,
                previous.realtimeSync)) return
        if (previous.messages.any {
            it.id == frame.id || (frame.senderId == previous.currentUserId &&
                frame.clientMsgId != null && it.senderId == frame.senderId &&
                it.clientMsgId == frame.clientMsgId)
        }) return
        // Private broadcasts omit sender profile metadata. Reuse only a
        // server-confirmed peer/profile belonging to this same sender.
        val row = if (!group) {
            val prior = previous.messages.lastOrNull { it.senderId == frame.senderId }
            val peer = directPeerSnapshot?.takeIf {
                it.peerUserId == frame.senderId || it.targetUser?.id == frame.senderId
            }
            frame.copy(sender = frame.sender ?: prior?.sender ?: peer?.targetUser,
                senderUsername = frame.senderUsername ?: prior?.senderUsername ?: peer?.peerUsername,
                senderNickname = frame.senderNickname ?: prior?.senderNickname ?: peer?.peerNickname,
                senderAvatar = frame.senderAvatar ?: prior?.senderAvatar ?: peer?.peerAvatar)
        } else frame
        val (messages, added) = mergeConversationMessages(previous.messages, listOf(row), group)
        if (added.isEmpty()) return
        val incoming = added.filter { it.senderId != previous.currentUserId }
        _uiState.update { it.copy(messages = messages, realtimeSync = ChatRealtimeSync.Syncing,
            arrivingMessageIds = (it.arrivingMessageIds + incoming.map { message -> message.id }).takeLastChatArrivals()) }
        val previousTail = previous.timelineEdge().tailKey
        if (incoming.isNotEmpty() || previousTail != _uiState.value.timelineEdge().tailKey) {
            viewModelScope.launch { _eventFlow.emit(ChatEvent.TimelineGrew(previousTail, incoming.size)) }
        }
    }

    fun resumeChatCatchup() = scheduleChatCatchup(resume = true)

    /** Route visibility, not application-wide socket lifetime. Keep security
     * events and actual send receipts live, but don't drive hidden history reads. */
    internal fun setChatRouteActive(active: Boolean) {
        if (_routeActive.value == active) return
        _routeActive.value = active
        if (!active) {
            notebookTimer?.cancel();threadMetaJob?.cancel();threadMetaIds.clear()
            bridgeVisibilityGeneration++
            resetAutomaticCatchup()
            liveBridgePending = true
            needCatchup = true
            return
        }
        if (!sameSession()) return
        refreshNotebookAlerts()
        val returning = routeWasActive
        routeWasActive = true
        if (_uiState.value.viewingMentionHistory) {
            if (knownGroup == true && returning) {
                val bearer = currentBearer() ?: return
                val epoch = historyEpoch
                viewModelScope.launch {
                    if (verifyGroupAccess(epoch, bearer) != null && epoch == historyEpoch && sameSession()) {
                        _uiState.update { it.copy(galleryRevision = it.galleryRevision + 1) }
                    }
                }
            }
            return // Keep the historical anchor; user can explicitly return to latest.
        }
        if (returning && historyReady && _uiState.value.realtimeSync != ChatRealtimeSync.Reload) {
            // Resume from the trusted tail. A reconnect already requests a
            // full bridge; preserve that intent when discarding an old cursor.
            needFullCatchup = needFullCatchup || catchupWindow?.let { it.boundary != confirmedServerTail } == true
            catchupWindow = null
            _uiState.update { it.copy(realtimeSync = ChatRealtimeSync.Syncing) }
            scheduleChatCatchup(resume = true)
        } else if (returning && _uiState.value.realtimeSync != ChatRealtimeSync.Reload) {
            scheduleChatCatchup(resume = true)
        } else if (needCatchup) realtimeWakes.trySend(Unit)
    }

    fun showLatestFromMention() {
        if (_uiState.value.viewingMentionHistory) reloadChatHistory()
    }

    fun reloadChatHistory() {
        if (!sameSession()) return
        historyEpoch++
        historyReady = false
        confirmedServerTail = null
        confirmedTail = null
        catchupWindow = null
        needCatchup = false
        needFullCatchup = false
        liveBridgePending = true
        resetAutomaticCatchup()
        _uiState.update {
            it.copy(messages = emptyList(), isLoading = true, isLoadingOlder = false,
                timelineReset = it.timelineReset + 1,
                isJumpingToUnread = false, hasMoreHistory = true, currentPage = 1,
                mentionToPosition = null, viewingMentionHistory = false, mentionUnavailable = false,
                realtimeSync = ChatRealtimeSync.Syncing)
        }
        if (knownGroup == true) groupMembership = false
        loadHistory()
    }

    private suspend fun syncChatWindow() {
        if (!_routeActive.value) { needCatchup = true; return }
        val epoch = historyEpoch
        val group = knownGroup ?: return
        val visibility = bridgeVisibilityGeneration
        if (group && (!groupMembership || verifyGroupAfterResume)) {
            val bearer = currentBearer() ?: return
            verifyGroupAfterResume = false
            if (verifyGroupAccess(epoch, bearer) == null) return
            if (epoch != historyEpoch || !sameSession()) return
            _uiState.update { it.copy(galleryRevision = it.galleryRevision + 1) }
        }
        if (!_routeActive.value || visibility != bridgeVisibilityGeneration) {
            needCatchup = true
            if (_routeActive.value) realtimeWakes.trySend(Unit)
            return
        }
        var work = catchupWindow ?: ChatCatchupWindow(
            boundary = if (needFullCatchup) _uiState.value.messages.firstOrNull()?.id else confirmedServerTail
        )
        if (catchupWindow == null) needFullCatchup = false
        _uiState.update { it.copy(realtimeSync = ChatRealtimeSync.Syncing) }
        repeat(4) {
            if (!_routeActive.value || visibility != bridgeVisibilityGeneration) {
                needFullCatchup = needFullCatchup || work.boundary != confirmedServerTail
                needCatchup = true
                if (_routeActive.value) realtimeWakes.trySend(Unit)
                return
            }
            val bearer = currentBearer() ?: return
            val page = chatRepository.chatHistoryPage(convId, group, bearer, work.cursor)
            if (!sameSession() || epoch != historyEpoch) return
            if (visibility != bridgeVisibilityGeneration) {
                // Do not advance a boundary across a hidden interval, or
                // acknowledge a pending send before its receipt is visible.
                needFullCatchup = needFullCatchup || work.boundary != confirmedServerTail
                needCatchup = true
                if (_routeActive.value) realtimeWakes.trySend(Unit)
                return
            }
            if (page == null || !pageMatchesConversation(group, page.ascending)) {
                catchupWindow = work
                _uiState.update { it.copy(realtimeSync = ChatRealtimeSync.Retry) }
                retryBridgeSoon(epoch)
                return
            }
            when (val step = work.advance(page, ChatMessageDto::id)) {
                is ChatCatchupStep.More -> { work = step.resume; catchupWindow = work }
                ChatCatchupStep.CannotBridge -> {
                    catchupWindow = null
                    automaticCatchupJob?.cancel()
                    _uiState.update { it.copy(realtimeSync = ChatRealtimeSync.Reload) }
                    return
                }
                is ChatCatchupStep.Complete -> {
                    catchupWindow = null
                    confirmedServerTail = step.ascending.lastOrNull()?.id ?: confirmedServerTail
                    recordViewerRecalls(group, step.ascending)
                    val previous = _uiState.value
                    val (messages, added) = mergeConversationMessages(previous.messages, step.ascending, group)
                    val incoming = added.filter { it.senderId != previous.currentUserId }
                    if (group) {
                        val bridgedIds = step.ascending.mapTo(HashSet()) { it.id }
                        recordGalleryRows(messages.filter { it.id in bridgedIds }, previous.messages)
                    }
                    _uiState.update { state ->
                        state.copy(messages = messages, realtimeSync = ChatRealtimeSync.Idle,
                            arrivingMessageIds = (state.arrivingMessageIds + incoming.map { it.id }).takeLastChatArrivals())
                    }
                    // Never clear the pending row before the matching receipt is visible.
                    reconcileOutbox(step.ascending)
                    val previousTail = previous.timelineEdge().tailKey
                    if (_routeActive.value && (incoming.isNotEmpty() || previousTail != _uiState.value.timelineEdge().tailKey)) {
                        viewModelScope.launch { _eventFlow.emit(ChatEvent.TimelineGrew(previousTail, incoming.size)) }
                    }
                    if (_routeActive.value && !needFullCatchup && (!group || !verifyGroupAfterResume)) liveBridgePending = false
                    val visibleTail = messages.lastOrNull()?.id
                    if (needFullCatchup || needCatchup) {
                        scheduleChatCatchup()
                    } else if (visibleTail != confirmedServerTail) {
                        // A snapshot taken just before the latest receipt
                        // may not include it yet. Bounded retry, never rewind
                        // the visible row or mark it read prematurely.
                        _uiState.update { it.copy(realtimeSync = ChatRealtimeSync.Retry) }
                        retryBridgeSoon(epoch)
                    } else resetAutomaticCatchup()
                    return
                }
            }
        }
        _uiState.update { it.copy(realtimeSync = ChatRealtimeSync.Continue) }
        // The window already enforces a 15-page hard bound. Continue the
        // same bridge in a later turn without a manual tap per four pages.
        queueAutomaticCatchup(epoch, 220L)
    }

    private fun pageMatchesConversation(group: Boolean, rows: List<ChatMessageDto>) =
        rows.none { message ->
            if (group) message.conversationId != null || (message.roomId != null && message.roomId != convId)
            else message.roomId != null || (message.conversationId != null && message.conversationId != convId)
        }

    private fun mergeConversationMessages(current: List<ChatMessageDto>, rows: List<ChatMessageDto>, group: Boolean) =
        mergeLiveChat(current, rows, { ChatOrder(it.createdAt, it.seqId, it.id) }) { before, incoming ->
            val rawIdentified = if (incoming.clientMsgId == null && before?.clientMsgId != null &&
                incoming.senderId == before.senderId) incoming.copy(clientMsgId = before.clientMsgId) else incoming
            val identified=if(group && rawIdentified.threadReplyCount==null && before!=null)
                rawIdentified.copy(threadReplyCount=before.threadReplyCount,threadParentId=rawIdentified.threadParentId ?: before.threadParentId) else rawIdentified
            if (before?.isRecalled == true || identified.isRecalled) identified.recalled()
            else if (group && identified.msgType==ARTIST_MESSAGE_TYPE && before?.msgType==ARTIST_MESSAGE_TYPE) {
                rememberRecall(group, identified.copy(content=newerArtistContent(identified.content,before.content)?:identified.content))
            } else rememberRecall(group, identified)
        }

    private fun rememberRecall(group: Boolean, message: ChatMessageDto): ChatMessageDto {
        if (message.isRecalled || (group to message.id) in recallTombstones) return message.recalled()
        if(group && message.msgType==ARTIST_MESSAGE_TYPE) {
            val update=artistUpdates[message.id]?.let { newerArtistContent(message.content,it) }
            if(update!=null) return message.copy(content=update)
        }
        return message
    }

    private fun ChatMessageDto.recalled() = if (isRecalled && content == "[该消息已撤回]" && threadParentId==null && threadReplyCount==0) this
        else copy(isRecalled = true, content = "[该消息已撤回]",threadParentId=null,threadReplyCount=0)

    private fun rememberConversationKind(group: Boolean) {
        knownGroup = group
        val key = workKey?.takeIf { sameSession() } ?: return
        viewModelScope.launch {
            try { chatWork.update(key) { it.copy(knownGroup = group) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Sending still checks the next durable write. */ }
        }
    }

    private fun reconcileOutbox(messages: List<ChatMessageDto>) {
        val key = workKey?.takeIf { sameSession() } ?: return
        val pending = _uiState.value.queuedMessages.mapTo(HashSet()) { it.clientId }
        if (pending.isEmpty()) return
        val acknowledged = messages.asSequence().filter { it.senderId == key.account }
            .mapNotNull { it.clientMsgId }.filter { it in pending }.toSet()
        if (acknowledged.isEmpty()) return
        viewModelScope.launch { clearQueued(key, acknowledged) }
    }

    fun sendSticker(sticker: StickerItemDto) {
        if (!_uiState.value.showStickerPanel || !sameSession()) return
        _uiState.update { it.copy(showStickerPanel = false) }
        sendNew(sticker.finalUrl, clearText = false, attachmentLabel = "表情消息")
    }

    fun sendMessage() = sendNew(_uiState.value.inputText.trim(), clearText = true)
    fun sendPlainText(text: String) = sendNew(text.trim(), clearText = false)

    private fun queued(content: String, replyId: String?, group: Boolean, attachmentLabel: String?) =
        ChatQueuedMessage(UUID.randomUUID().toString(), content, replyId, group, attachmentLabel)

    private fun sendNew(content: String, clearText: Boolean, attachmentLabel: String? = null) {
        if (content.isBlank()) return
        if (!validOutgoingChatText(content)) return messageToast("单条消息最多发送 5000 字符，草稿未清除")
        val key = workKey ?: return messageToast("请先登录")
        val group = knownGroup ?: return messageToast("会话尚未加载，草稿未清除")
        if (group && !groupMembership) return messageToast("未能验证群成员资格，草稿未清除")
        if (!sameSession() || !draftReady || _uiState.value.isSending ||
            _uiState.value.isUploadingImage || !chatWork.reserve(key)) return
        val captured = readDraft()
        val revision = draftRevision
        val item = queued(content, captured.quote?.id, group, attachmentLabel)
        _uiState.update { it.copy(isSending = true, activeSendId = item.clientId) }
        viewModelScope.launch {
            try { queueAndSend(key, item, captured, revision, clearText) }
            finally { finishSending(key) }
        }
    }

    private suspend fun queueAndSend(key: ChatWorkKey, item: ChatQueuedMessage, captured: ChatDraftWork,
                                     revision: Long, clearText: Boolean, onQueued: (() -> Unit)? = null) {
        if (!sameSession()) return
        val recent = readDraft()
        val snapshot = try {
            chatWork.queue(key, item, recent, captured.takeIf { draftRevision == revision }, clearText)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            messageToast("无法保存待发消息，草稿未清除")
            return
        }
        if (snapshot == null) {
            messageToast("待发箱最多保存 30 条，请先重试或移除旧消息")
            return
        }
        if (!sameSession()) return
        val previousTail = _uiState.value.timelineEdge().tailKey
        _uiState.update { state ->
            val withQueue = state.copy(queuedMessages = snapshot.pending)
            if (draftRevision != revision) withQueue else withQueue.copy(
                inputText = if (clearText) "" else state.inputText,
                replyingToMessage = null
            )
        }
        onQueued?.invoke()
        _eventFlow.emit(ChatEvent.TimelineGrew(previousTail))
        transmit(key, item)
    }

    fun retryQueued(clientId: String) {
        val key = workKey?.takeIf { sameSession() } ?: return
        val item = _uiState.value.queuedMessages.firstOrNull { it.clientId == clientId } ?: return
        if (knownGroup != item.group) return messageToast("会话类型尚未确认，未重发")
        if (_uiState.value.isSending || _uiState.value.isUploadingImage || !chatWork.reserve(key)) return
        _uiState.update { it.copy(isSending = true, activeSendId = clientId) }
        viewModelScope.launch {
            try { transmit(key, item) } finally { finishSending(key) }
        }
    }

    fun discardQueued(clientId: String) {
        val key = workKey?.takeIf { sameSession() } ?: return
        if (_uiState.value.isSending || _uiState.value.isUploadingImage || !chatWork.reserve(key)) return
        viewModelScope.launch {
            try { clearQueued(key, setOf(clientId)) } finally { chatWork.release(key) }
        }
    }

    private suspend fun clearQueued(key: ChatWorkKey, ids: Set<String>) {
        try {
            val saved = chatWork.update(key) { it.acknowledge(ids) }
            if (sameSession()) _uiState.update { it.copy(queuedMessages = saved.pending) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            messageToast("待发记录暂时无法更新，重试会沿用原发送编号")
        }
    }

    private suspend fun transmit(key: ChatWorkKey, item: ChatQueuedMessage) {
        if (item.group && !groupMembership) return messageToast("未能验证群成员资格，消息未重发")
        val bearer = currentBearer() ?: return messageToast("当前账号已退出，未重发")
        if (_uiState.value.messages.any { it.senderId == key.account && it.clientMsgId == item.clientId }) {
            clearQueued(key, setOf(item.clientId))
            return
        }
        val epoch = historyEpoch
        when (val result = chatRepository.sendQueued(convId, bearer, item)) {
            is Resource.Success -> {
                if (!sameSession()) return
                val sent = result.data
                if (sent.senderId != key.account ||
                    (sent.clientMsgId != null && sent.clientMsgId != item.clientId) ||
                    (sent.roomId != null && (!item.group || sent.roomId != convId)) ||
                    (sent.conversationId != null && (item.group || sent.conversationId != convId))) {
                    messageToast("发送回执未确认，待发记录已保留")
                    if (epoch == historyEpoch) scheduleOutgoingReconcile()
                    return
                }
                if (epoch == historyEpoch) {
                    if (item.group && groupMembership) recordGalleryRows(listOf(sent))
                    // Publish before the disk await. The timeline suppresses this pending twin
                    // and retains its key, whether the HTTP receipt or catch-up arrived first.
                    _uiState.update { state ->
                        val existing = state.messages.indexOfFirst {
                            it.id == sent.id || (it.senderId == key.account && it.clientMsgId == item.clientId)
                        }
                        if (existing < 0) {
                            val (merged, _) = mergeConversationMessages(state.messages,
                                listOf(sent.copy(clientMsgId = item.clientId)), item.group)
                            state.copy(messages = merged)
                        } else if (state.messages[existing].clientMsgId == null) state.copy(messages = state.messages.mapIndexed { i, row ->
                            if (i == existing) rememberRecall(item.group, row.copy(clientMsgId = item.clientId)) else row
                        }) else state
                    }
                }
                clearQueued(key, setOf(item.clientId))
                if (sameSession() && epoch == historyEpoch) {
                    if(item.strictReply){_uiState.update { it.copy(socialRevision=it.socialRevision+1) };if(item.group)refreshThreadMetadata(item.replyId,sent.id)}
                    scheduleChatCatchup()
                }
            }
            is Resource.Error -> if (sameSession() && _uiState.value.queuedMessages.any { it.clientId == item.clientId }) {
                messageToast(result.message)
                // An ambiguous disconnect may have committed the message.
                // Reconcile by its original ID; never auto-resend content.
                if (epoch == historyEpoch) scheduleOutgoingReconcile()
            }
            is Resource.Loading -> if (sameSession() && epoch == historyEpoch) scheduleOutgoingReconcile()
        }
    }

    private fun finishSending(key: ChatWorkKey) {
        chatWork.release(key)
        if (sameSession()) _uiState.update { it.copy(isSending = false, isUploadingImage = false, activeSendId = null) }
    }
}
