package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.flow.conflate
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
import okhttp3.RequestBody.Companion.toRequestBody
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupCheckinStatusDto
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.data.model.StickerItemDto
import top.deepcommunity.app.data.model.OfficialStickerSeries
import top.deepcommunity.app.data.model.GroupAnnouncement
import top.deepcommunity.app.data.repository.AuthRepository
import top.deepcommunity.app.data.repository.ChatRepository
import top.deepcommunity.app.data.repository.PostRepository
import top.deepcommunity.app.data.repository.UserRepository
import java.io.InputStream
import javax.inject.Inject

data class ChatUiState(
    val messages: List<ChatMessageDto> = emptyList(),
    val currentUserId: String? = null,
    val isGroupChat: Boolean = false,
    val chatTitle: String = "会话详情",
    val inputText: String = "",
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val isUploadingImage: Boolean = false,
    // 引用回复
    val replyingToMessage: ChatMessageDto? = null,
    // 表情面板（0: Emoji, 1: 自选表情包）
    val showStickerPanel: Boolean = false,
    val stickerTab: Int = 0,
    val stickers: List<StickerItemDto> = emptyList(),
    val isLoadingStickers: Boolean = false,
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
    val groupAnnouncement: String = "",
    val myRole: String? = null,
    val isLoadingGroupMembers: Boolean = false,
    val isRollingDice: Boolean = false,
    val groupCheckinStatus: GroupCheckinStatusDto? = null,
    // 历史消息翻页与未读定位 (对齐 Web 端)
    val unreadAtEntry: Int = 0,
    val currentPage: Int = 1,
    val hasMoreHistory: Boolean = true,
    val isLoadingOlder: Boolean = false,
    val isJumpingToUnread: Boolean = false
)

sealed interface ChatEvent {
    data class ShowToast(val message: String) : ChatEvent
    data object ScrollToBottom : ChatEvent
    data class ScrollToIndex(val index: Int) : ChatEvent
    data object InitialScrollToBottom : ChatEvent
    data object SelfSentScrollToBottom : ChatEvent
    data object IncomingNewMessage : ChatEvent
}

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val postRepository: PostRepository,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val groupAlerts: top.deepcommunity.app.core.notification.GroupChatAlerts,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val chatRepo: ChatRepository get() = chatRepository
    val userRepo: UserRepository get() = userRepository
    val convId: String = checkNotNull(savedStateHandle["convId"])

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<ChatEvent>()
    val eventFlow: SharedFlow<ChatEvent> = _eventFlow.asSharedFlow()

    init {
        val currentUser = authRepository.getSavedUser()
        _uiState.update { it.copy(currentUserId = currentUser?.id) }

        loadHistory()
        listenRealtime()
    }

    internal fun setGroupAlertFocus(focused: Boolean) =
        groupAlerts.setFocus(this, convId.takeIf { focused })

    fun onInputTextChange(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun appendText(text: String) {
        _uiState.update { it.copy(inputText = it.inputText + text) }
    }

    // 引用回复
    fun setReplyMessage(message: ChatMessageDto?) {
        _uiState.update { it.copy(replyingToMessage = message) }
    }

    // 表情面板控制
    fun toggleStickerPanel(show: Boolean? = null) {
        val current = _uiState.value.showStickerPanel
        val target = show ?: !current
        _uiState.update { it.copy(showStickerPanel = target) }
        if (target) {
            if (_uiState.value.stickerTab == 1 && _uiState.value.stickers.isEmpty()) loadStickers()
            if (_uiState.value.stickerTab == 2) loadOfficialStickers()
        }
    }

    fun setStickerTab(tab: Int) {
        _uiState.update { it.copy(stickerTab = tab) }
        if (tab == 1 && _uiState.value.stickers.isEmpty()) loadStickers()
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

    fun loadStickers() {
        viewModelScope.launch {
            chatRepository.getMyStickers().collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingStickers = true) }
                    is Resource.Success -> _uiState.update { it.copy(stickers = result.data.items, isLoadingStickers = false) }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoadingStickers = false) }
                    }
                }
            }
        }
    }

    // 群设置抽屉
    fun toggleGroupInfoSheet(show: Boolean) {
        _uiState.update { it.copy(showGroupInfoSheet = show) }
        if (show && _uiState.value.isGroupChat) {
            loadGroupMembers()
        }
    }

    fun loadGroupMembers() {
        viewModelScope.launch {
            chatRepository.getGroupMembers(convId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingGroupMembers = true) }
                    is Resource.Success -> {
                        val members = result.data
                        val myRole = members.find { it.userId == _uiState.value.currentUserId }?.role
                        _uiState.update {
                            it.copy(
                                groupMembers = members,
                                myRole = myRole,
                                isLoadingGroupMembers = false
                            )
                        }
                    }
                    is Resource.Error -> _uiState.update { it.copy(isLoadingGroupMembers = false) }
                }
            }
        }
    }

    fun kickMember(userId: String) {
        viewModelScope.launch {
            chatRepository.kickGroupMember(convId, userId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ChatEvent.ShowToast(result.data))
                        loadGroupMembers()
                    }
                    is Resource.Error -> _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    fun updateMemberRole(userId: String, newRole: String) {
        viewModelScope.launch {
            chatRepository.updateMemberRole(convId, userId, newRole).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ChatEvent.ShowToast(result.data))
                        loadGroupMembers()
                    }
                    is Resource.Error -> _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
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
    fun recallMessage(message: ChatMessageDto) {
        viewModelScope.launch {
            val flow = if (_uiState.value.isGroupChat) {
                chatRepository.recallGroupMessage(convId, message.id)
            } else {
                chatRepository.recallMessage(message.id)
            }
            flow.collect { result ->
                when (result) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        // 本地乐观更新为已撤回
                        val updatedList = _uiState.value.messages.map {
                            if (it.id == message.id) it.copy(isRecalled = true) else it
                        }
                        _uiState.update { it.copy(messages = updatedList) }
                        _eventFlow.emit(ChatEvent.ShowToast("已撤回一条消息"))
                    }
                    is Resource.Error -> {
                        _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    }
                }
            }
        }
    }

    // 发送图片消息（支持文字+图片图文混排）
    fun uploadAndSendImage(uri: Uri) {
        viewModelScope.launch {
            try {
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                val bytes = inputStream?.readBytes() ?: return@launch
                val requestBody = bytes.toRequestBody("image/*".toMediaTypeOrNull())
                val part = MultipartBody.Part.createFormData("file", "chat_${System.currentTimeMillis()}.jpg", requestBody)

                postRepository.uploadImage(part).collect { result ->
                    when (result) {
                        is Resource.Loading -> _uiState.update { it.copy(isUploadingImage = true) }
                        is Resource.Success -> {
                            _uiState.update { it.copy(isUploadingImage = false) }
                            val currentInput = _uiState.value.inputText.trim()
                            val imageUrl = result.data
                            _uiState.update { it.copy(inputText = "") }
                            // 如果用户输入了文字，则将文字与图片路径组装为图文消息
                            val finalContent = if (currentInput.isNotBlank()) "$currentInput\n$imageUrl" else imageUrl
                            doSend(finalContent)
                        }
                        is Resource.Error -> {
                            _uiState.update { it.copy(isUploadingImage = false) }
                            _eventFlow.emit(ChatEvent.ShowToast("图片上传失败: ${result.message}"))
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isUploadingImage = false) }
                _eventFlow.emit(ChatEvent.ShowToast("读取图片失败"))
            }
        }
    }

    // 摇骰子
    fun rollDice() {
        if (!_uiState.value.isGroupChat || _uiState.value.isRollingDice) return
        _uiState.update { it.copy(isRollingDice = true) }
        viewModelScope.launch {
            chatRepository.rollDice(convId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isRollingDice = true) }
                    is Resource.Success -> {
                        _uiState.update { state ->
                            state.copy(
                                messages = if (state.messages.any { it.id == result.data.id }) state.messages else state.messages + result.data,
                                isRollingDice = false
                            )
                        }
                        _eventFlow.emit(ChatEvent.ScrollToBottom)
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isRollingDice = false) }
                        _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    }
                }
            }
        }
    }

    // 收藏到表情
    fun collectSticker(url: String) {
        viewModelScope.launch {
            chatRepository.collectSticker(url).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ChatEvent.ShowToast("✓ ${result.data}"))
                        loadStickers()
                    }
                    is Resource.Error -> _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    fun deleteSticker(stickerId: String) {
        viewModelScope.launch {
            chatRepository.deleteSticker(stickerId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ChatEvent.ShowToast("已移除该表情包"))
                        loadStickers()
                    }
                    is Resource.Error -> _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    // 禁言与解禁
    fun muteMember(targetUserId: String, durationMinutes: Int = 60) {
        viewModelScope.launch {
            chatRepository.muteMember(convId, targetUserId, durationMinutes).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ChatEvent.ShowToast(result.data))
                        loadGroupMembers()
                    }
                    is Resource.Error -> _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    fun unmuteMember(targetUserId: String) {
        viewModelScope.launch {
            chatRepository.unmuteMember(convId, targetUserId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ChatEvent.ShowToast(result.data))
                        loadGroupMembers()
                    }
                    is Resource.Error -> _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    fun loadGroupCheckinStatus() {
        if (!_uiState.value.isGroupChat) return
        viewModelScope.launch {
            chatRepository.getGroupCheckinStatus(convId).collect { result ->
                if (result is Resource.Success) {
                    _uiState.update { it.copy(groupCheckinStatus = result.data) }
                }
            }
        }
    }
    private var confirmedTail: String? = null

    internal suspend fun confirmVisibleTail(id: String) {
        val state = _uiState.value
        val last = state.messages.lastOrNull() ?: return
        if (last.id != id || confirmedTail == id || state.isLoading) return
        if (chatRepository.acknowledgeVisible(convId, state.isGroupChat, last)) confirmedTail = id
    }

    private fun loadHistory() {
        viewModelScope.launch {
            checkUnreadForConversation()
            chatRepository.getMessages(convId, page = 1, size = 50).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = true) }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                messages = result.data,
                                isGroupChat = false,
                                chatTitle = "私信会话",
                                isLoading = false,
                                currentPage = 1,
                                hasMoreHistory = result.data.size >= 50
                            )
                        }
                        _eventFlow.emit(ChatEvent.InitialScrollToBottom)
                    }
                    is Resource.Error -> {
                        loadGroupHistory()
                    }
                }
            }
        }
    }

    private fun loadGroupHistory() {
        viewModelScope.launch {
            checkUnreadForGroup()
            chatRepository.getGroupMessages(convId, page = 1, size = 50).collect { result ->
                when (result) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                messages = result.data,
                                isGroupChat = true,
                                chatTitle = it.chatTitle.takeUnless { title -> title.isBlank() || title == "私信会话" } ?: "社区群聊",
                                isLoading = false,
                                currentPage = 1,
                                hasMoreHistory = result.data.size >= 50
                            )
                        }
                        loadGroupCheckinStatus()
                        _eventFlow.emit(ChatEvent.InitialScrollToBottom)
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }
            }
        }
    }

    private fun checkUnreadForGroup() {
        viewModelScope.launch {
            chatRepository.getGroups().collect { res ->
                if (res is Resource.Success) {
                    val g = res.data.find { it.id == convId }
                    if (g != null) {
                        _uiState.update { current -> current.copy(chatTitle = g.name, groupAnnouncement = g.announcement.orEmpty(),
                            myRole = g.myRole, unreadAtEntry = current.unreadAtEntry.takeIf { it != 0 } ?: g.unreadCount) }
                    }
                }
            }
        }
    }

    private fun checkUnreadForConversation() {
        viewModelScope.launch {
            chatRepository.getConversations().collect { res ->
                if (res is Resource.Success) {
                    val c = res.data.find { it.id == convId }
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
        if (state.isLoadingOlder || !state.hasMoreHistory) return

        val nextPage = state.currentPage + 1
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingOlder = true) }
            try {
                kotlinx.coroutines.withTimeoutOrNull(15_000) {
                    val flow = if (state.isGroupChat) {
                        chatRepository.getGroupMessages(convId, page = nextPage, size = 50)
                    } else {
                        chatRepository.getMessages(convId, page = nextPage, size = 50)
                    }
                    flow.collect { result ->
                        when (result) {
                            is Resource.Success -> {
                                val older = result.data
                                val currentList = _uiState.value.messages
                                val ids = currentList.mapTo(HashSet()) { it.id }
                                val newOlder = older.filter { ids.add(it.id) }
                                if (newOlder.isNotEmpty()) {
                                    _uiState.update { current ->
                                        current.copy(
                                            messages = newOlder + current.messages,
                                            currentPage = nextPage,
                                            hasMoreHistory = older.size >= 50,
                                            isLoadingOlder = false
                                        )
                                    }
                                } else {
                                    _uiState.update {
                                        it.copy(
                                            hasMoreHistory = false,
                                            isLoadingOlder = false
                                        )
                                    }
                                }
                            }
                            is Resource.Error -> {
                                _uiState.update { it.copy(isLoadingOlder = false) }
                            }
                            else -> {}
                        }
                    }
                }
            } finally {
                _uiState.update { it.copy(isLoadingOlder = false) }
            }
        }
    }

    // 定位到未读消息位置 (对齐 Web 端 jumpToUnread)
    fun jumpToUnread() {
        val state = _uiState.value
        val unread = state.unreadAtEntry
        if (unread <= 0 || state.isJumpingToUnread) return

        viewModelScope.launch {
            _uiState.update { it.copy(isJumpingToUnread = true) }
            val pagesNeeded = Math.min(6, Math.max(1, (unread + 49) / 50))
            var curPage = state.currentPage
            while (curPage < pagesNeeded && _uiState.value.hasMoreHistory) {
                val nextPage = curPage + 1
                val res = if (state.isGroupChat) {
                    chatRepository.getGroupMessages(convId, page = nextPage)
                } else {
                    chatRepository.getMessages(convId, page = nextPage)
                }
                res.collect { r ->
                    if (r is Resource.Success && r.data.isNotEmpty()) {
                        val currentIds = _uiState.value.messages.map { it.id }.toSet()
                        val newOlder = r.data.filter { it.id !in currentIds }
                        _uiState.update { it.copy(messages = newOlder + it.messages, currentPage = nextPage) }
                    }
                }
                curPage = nextPage
            }

            val allMsgs = _uiState.value.messages
            val targetIndex = Math.max(0, allMsgs.size - unread)
            _uiState.update { it.copy(isJumpingToUnread = false, unreadAtEntry = 0) }
            _eventFlow.emit(ChatEvent.ScrollToIndex(targetIndex))
        }
    }

    fun dismissUnreadBanner() {
        _uiState.update { it.copy(unreadAtEntry = 0) }
    }
    private fun listenRealtime() {
        viewModelScope.launch {
            chatRepository.incomingRealtime.conflate().collect {
                handleRealtimeUpdate()
            }
        }
    }

    // 接收到实时消息时，只增量抓取最新消息，绝不重置或强制拉回用户浏览位置
    private suspend fun handleRealtimeUpdate() {
        val flow = if (_uiState.value.isGroupChat) {
            chatRepository.getGroupMessages(convId, page = 1, size = 20)
        } else {
            chatRepository.getMessages(convId, page = 1, size = 20)
        }
        flow.collect { result ->
            if (result is Resource.Success) {
                val currentList = _uiState.value.messages
                val known = currentList.mapTo(HashSet()) { it.id }
                val newIncoming = result.data.filter { known.add(it.id) }
                if (newIncoming.isNotEmpty()) {
                    _uiState.update { it.copy(messages = currentList + newIncoming) }
                    val hasOthers = newIncoming.any { it.senderId != _uiState.value.currentUserId }
                    if (hasOthers) {
                        _eventFlow.emit(ChatEvent.IncomingNewMessage)
                    } else {
                        _eventFlow.emit(ChatEvent.SelfSentScrollToBottom)
                    }
                }
            }
        }
    }

    fun sendSticker(sticker: StickerItemDto) {
        _uiState.update { it.copy(showStickerPanel = false) }
        doSend(sticker.finalUrl)
    }

    fun sendMessage() {
        val content = _uiState.value.inputText.trim()
        if (content.isBlank()) return
        _uiState.update { it.copy(inputText = "") }
        doSend(content)
    }

    fun sendPlainText(text: String) {
        val content = text.trim()
        if (content.isBlank()) return
        doSend(content)
    }

    private fun doSend(content: String) {
        val replyId = _uiState.value.replyingToMessage?.id
        _uiState.update { it.copy(replyingToMessage = null) }

        viewModelScope.launch {
            val flow = if (_uiState.value.isGroupChat) {
                chatRepository.sendGroupMessage(convId, content, replyToMessageId = replyId)
            } else {
                chatRepository.sendMessage(convId, content, replyToMessageId = replyId)
            }

            flow.collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isSending = true) }
                    is Resource.Success -> {
                        val sentMsg = result.data
                        _uiState.update { state ->
                            val updated = if (state.messages.none { it.id == sentMsg.id }) {
                                state.messages + sentMsg
                            } else state.messages
                            state.copy(
                                messages = updated,
                                isSending = false
                            )
                        }
                        _eventFlow.emit(ChatEvent.SelfSentScrollToBottom)
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSending = false) }
                        _eventFlow.emit(ChatEvent.ShowToast(result.message))
                    }
                }
            }
        }
    }
}
