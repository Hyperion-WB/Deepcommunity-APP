package top.deepcommunity.app.ui.profile

import android.content.Context
import android.os.SystemClock
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.last
import top.deepcommunity.app.core.network.TokenManager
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
import top.deepcommunity.app.core.common.retainedReadFresh
import top.deepcommunity.app.data.model.AchievementDto
import top.deepcommunity.app.data.model.BlockedUserDto
import top.deepcommunity.app.data.model.CheckinStatusDetailDto
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.model.UserDto
import top.deepcommunity.app.data.repository.AuthRepository
import top.deepcommunity.app.data.repository.UserRepository
import javax.inject.Inject

data class ProfileUiState(
    val user: UserDto? = null,
    val myPosts: List<PostItemDto> = emptyList(),
    val isCheckedIn: Boolean = false,
    val checkinReceipt: Long = 0,
    val checkinKnown: Boolean = false,
    val checkinError: Boolean = false,
    val postsAccount: String? = null,
    val postsPage: Int = 1,
    val postsPageCount: Int? = null,
    val postsHasNext: Boolean = false,
    val postsLoaded: Boolean = false,
    val postsPendingPage: Int? = null,
    val postsFailedPage: Int? = null,
    val isCheckingIn: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val isUpdatingProfile: Boolean = false,
    val showEditDialog: Boolean = false,
    val showBlocksSheet: Boolean = false,
    val blockedUsers: List<BlockedUserDto> = emptyList(),
    val isLoadingBlocks: Boolean = false,
    val checkinStatus: CheckinStatusDetailDto? = null,
    val achievements: List<AchievementDto> = emptyList()
)

sealed interface ProfileEvent {
    data object LogoutSuccess : ProfileEvent
    data class ShowToast(val message: String) : ProfileEvent
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val tokens: TokenManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val userRepo: UserRepository get() = userRepository

    private val prefs = context.getSharedPreferences("profile_daily_checkin_v2", Context.MODE_PRIVATE)
    private val sessionAtOpen = tokens.chatSessionGeneration.value
    private var clockDay = siteCheckinDay()
    private var serverDay: String? = null
    private var statusJob: Job? = null
    private var profileJob: Job? = null
    private var achievementsJob: Job? = null
    private var statusReadAt: Long? = null
    private var postsReadAt: Long? = null
    private var postsJob: Job? = null
    private var avatarJob: Job? = null
    private var profileEditJob: Job? = null
    private var blocksJob: Job? = null
    private var postsLoadRevision = 0L
    private var checkinWorkRevision = 0L
    private val initialUser = authRepository.getSavedUser()
    private val initialChecked = initialUser?.id?.let { prefs.getString(it, null) == clockDay } ?: false

    private val _uiState = MutableStateFlow(
        ProfileUiState(user = initialUser, isCheckedIn = initialChecked, checkinKnown = initialChecked)
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<ProfileEvent>()
    val eventFlow: SharedFlow<ProfileEvent> = _eventFlow.asSharedFlow()

    init {
        refreshProfile()
        loadCheckinStatus()
        loadAchievements()
        viewModelScope.launch {
            tokens.chatSessionGeneration.collect { generation ->
                if (generation != sessionAtOpen) {
                    postsJob?.cancel()
                    statusJob?.cancel()
                    profileJob?.cancel()
                    achievementsJob?.cancel()
                    avatarJob?.cancel()
                    profileEditJob?.cancel()
                    blocksJob?.cancel()
                    ++postsLoadRevision
                    ++checkinWorkRevision
                    statusReadAt = null
                    postsReadAt = null
                    _uiState.value = ProfileUiState()
                }
            }
        }
    }

    private fun sameCheckinAccount(id: String): Boolean =
        tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == sessionAtOpen &&
            authRepository.getSavedUser()?.id == id

    private fun renderConfirmedCheckin(id: String, day: String, checked: Boolean) {
        serverDay = day
        if (checked) prefs.edit().putString(id, day).apply()
        else if (prefs.getString(id, null) == day) prefs.edit().remove(id).apply()
        _uiState.update { it.copy(isCheckedIn = checked, checkinKnown = true, checkinError = false) }
    }

    fun setShowEditDialog(show: Boolean) {
        _uiState.update { it.copy(showEditDialog = show) }
    }

    fun invalidateRemovedPost(id: String) {
        val account = _uiState.value.user?.id ?: return
        if (!sameCheckinAccount(account)) return
        postsJob?.cancel()
        postsReadAt = null
        _uiState.update { old -> old.copy(
            myPosts = old.myPosts.filterNot { it.id == id },
            postsPendingPage = null,
            postsFailedPage = null,
        ) }
        refreshMyPosts()
    }

    fun ensureMyPosts() {
        val state = _uiState.value
        if (state.postsAccount == state.user?.id && state.postsLoaded && state.postsFailedPage == null &&
            retainedReadFresh(SystemClock.elapsedRealtime(), postsReadAt)) return
        refreshMyPosts()
    }

    fun refreshMyPosts() {
        val state = _uiState.value
        loadMyPostsPage(if (state.postsAccount == state.user?.id) state.postsPage else 1)
    }

    fun previousMyPostsPage() {
        val state = _uiState.value
        if (state.postsLoaded && state.postsPage > 1) loadMyPostsPage(state.postsPage - 1)
    }

    fun nextMyPostsPage() {
        val state = _uiState.value
        if (state.postsLoaded && state.postsHasNext) loadMyPostsPage(state.postsPage + 1)
    }

    fun retryMyPostsPage() {
        loadMyPostsPage(_uiState.value.postsFailedPage ?: return)
    }

    private fun loadMyPostsPage(page: Int) {
        val state = _uiState.value
        val account = state.user?.id ?: return
        if (page !in 1..10_000_000 || !sameCheckinAccount(account) ||
            (state.postsAccount == account && state.postsPendingPage != null)
        ) return
        postsJob?.cancel()
        _uiState.update { old ->
            if (old.postsAccount == account) old.copy(postsPendingPage = page, postsFailedPage = null)
            else old.copy(myPosts = emptyList(), postsAccount = account, postsPage = 1,
                postsPageCount = null, postsHasNext = false, postsLoaded = false,
                postsPendingPage = page, postsFailedPage = null)
        }
        val requestRevision = ++postsLoadRevision
        postsJob = viewModelScope.launch {
            val result = userRepository.getOwnPostsPage(page)
            if (requestRevision != postsLoadRevision || !sameCheckinAccount(account) || _uiState.value.user?.id != account) return@launch
            _uiState.update { old ->
                if (old.postsAccount != account || old.postsPendingPage != page) return@update old
                when (result) {
                    is Resource.Success -> {
                        val response = result.data
                        if (response.items.any { it.authorId != null && it.authorId != account }) {
                            return@update old.copy(postsPendingPage = null, postsFailedPage = page)
                        }
                        postsReadAt = SystemClock.elapsedRealtime()
                        val isNext = old.postsLoaded && page == old.postsPage + 1
                        val repeatedPage = response.pageCount == null && response.items.isNotEmpty() &&
                            response.items.map { it.id } == old.myPosts.map { it.id }
                        // Legacy servers with no total may return an empty or repeated
                        // last page. Keep the posts already on screen and mark the end.
                        if (isNext && ((!response.hasNext && response.items.isEmpty()) || repeatedPage)) {
                            old.copy(postsHasNext = false, postsPendingPage = null,
                                postsPageCount = response.pageCount ?: old.postsPageCount)
                        } else {
                            old.copy(myPosts = response.items, postsPage = page,
                                postsPageCount = response.pageCount, postsHasNext = response.hasNext,
                                postsLoaded = true, postsPendingPage = null)
                        }
                    }
                    is Resource.Error -> old.copy(postsPendingPage = null, postsFailedPage = page)
                    is Resource.Loading -> old.copy(postsPendingPage = null)
                }
            }
        }
    }

    fun updateAvatar(uri: Uri) {
        val account = _uiState.value.user?.id ?: return
        if (!sameCheckinAccount(account) || avatarJob?.isActive == true || _uiState.value.isUploadingAvatar) return
        _uiState.update { it.copy(isUploadingAvatar = true) }
        avatarJob = viewModelScope.launch {
            try {
                val part = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val type = resolver.getType(uri)?.lowercase()?.takeIf { it in setOf("image/jpeg", "image/png", "image/webp", "image/gif") } ?: throw IllegalArgumentException("请选择 JPEG、PNG、WebP 或 GIF 图片")
                    val extension = when (type) { "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; else -> "jpg" }
                    val bytes = readProfileAvatar(resolver.openInputStream(uri) ?: throw IllegalArgumentException("无法打开图片"))
                    MultipartBody.Part.createFormData("file", "avatar_${System.currentTimeMillis()}.$extension", bytes.toRequestBody(type.toMediaTypeOrNull()))
                }
                if (!sameCheckinAccount(account)) return@launch
                val result = userRepository.updateAvatar(part).last()
                if (!sameCheckinAccount(account)) return@launch
                when (result) {
                    is Resource.Success -> {
                        refreshProfile()
                        _eventFlow.emit(ProfileEvent.ShowToast("头像更换成功"))
                    }
                    is Resource.Error -> _eventFlow.emit(ProfileEvent.ShowToast(result.message))
                    Resource.Loading -> _eventFlow.emit(ProfileEvent.ShowToast("上传结果未确认，请刷新核对"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                if (sameCheckinAccount(account)) _eventFlow.emit(ProfileEvent.ShowToast(e.message ?: "无法读取图片"))
            } catch (_: Exception) {
                if (sameCheckinAccount(account)) _eventFlow.emit(ProfileEvent.ShowToast("选择头像失败，请重试"))
            } finally {
                if (sameCheckinAccount(account)) _uiState.update { it.copy(isUploadingAvatar = false) }
            }
        }
    }

    fun updateProfile(nickname: String, bio: String) {
        val account = _uiState.value.user?.id ?: return
        if (!sameCheckinAccount(account) || profileEditJob?.isActive == true || _uiState.value.isUpdatingProfile) return
        if (nickname.isBlank()) {
            viewModelScope.launch { _eventFlow.emit(ProfileEvent.ShowToast("昵称不能为空")) }
            return
        }
        _uiState.update { it.copy(isUpdatingProfile = true) }
        profileEditJob = viewModelScope.launch {
            try {
                val result = userRepository.updateProfile(nickname.trim(), bio.trim()).last()
                if (!sameCheckinAccount(account)) return@launch
                when (result) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(showEditDialog = false) }
                        refreshProfile()
                        _eventFlow.emit(ProfileEvent.ShowToast("个人资料更新成功"))
                    }
                    is Resource.Error -> _eventFlow.emit(ProfileEvent.ShowToast(result.message))
                    Resource.Loading -> _eventFlow.emit(ProfileEvent.ShowToast("保存结果未确认，请刷新核对"))
                }
            } finally {
                if (sameCheckinAccount(account)) _uiState.update { it.copy(isUpdatingProfile = false) }
            }
        }
    }

    fun checkIn() {
        val snapshot = _uiState.value
        val id = snapshot.user?.id ?: return
        if (!sameCheckinAccount(id) || snapshot.isCheckedIn || !snapshot.checkinKnown || snapshot.isCheckingIn) return
        if (clockDay != siteCheckinDay()) {
            loadCheckinStatus()
            return
        }

        val revision = ++checkinWorkRevision
        statusJob?.cancel()
        statusJob = null
        _uiState.update { it.copy(isCheckingIn = true) }
        viewModelScope.launch {
            val receipt = userRepository.checkIn().last()
            if (!sameCheckinAccount(id) || revision != checkinWorkRevision) return@launch
            val alreadyChecked = receipt is Resource.Error && duplicateDailyCheckin(receipt.code, receipt.message)
            if (receipt is Resource.Success || alreadyChecked) {
                // Use a server day when known. Don't guess when the request
                // straddled midnight; wait for the new status instead.
                if (clockDay == siteCheckinDay()) {
                    renderConfirmedCheckin(id, serverDay ?: clockDay, true)
                    if (receipt is Resource.Success) _uiState.update { it.copy(checkinReceipt = revision) }
                }
                refreshProfile()
            }
            _uiState.update { it.copy(isCheckingIn = false) }
            // Reconcile other devices and refresh actual streak/reward data
            // before leaving the current card in an invented state.
            loadCheckinStatus()
            val message = when {
                receipt is Resource.Success || alreadyChecked -> null
                receipt is Resource.Error -> receipt.message
                else -> "签到结果未确认，请重试"
            }
            if (message != null) _eventFlow.emit(ProfileEvent.ShowToast(message))
        }
    }

    fun refreshProfile() {
        if (!tokens.isLoggedIn.value || tokens.chatSessionGeneration.value != sessionAtOpen) return
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            authRepository.fetchCurrentUser().collect { result ->
                if (result is Resource.Success && tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == sessionAtOpen) {
                    val before = _uiState.value.user?.id
                    _uiState.update { it.copy(user = result.data) }
                    if (before == null) loadCheckinStatus()
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout().collect {
                _eventFlow.emit(ProfileEvent.LogoutSuccess)
            }
        }
    }

    fun toggleBlocksSheet(show: Boolean) {
        _uiState.update { it.copy(showBlocksSheet = show) }
        if (show) {
            loadBlockedUsers()
        }
    }

    fun loadBlockedUsers() {
        val account = _uiState.value.user?.id ?: return
        if (!sameCheckinAccount(account)) return
        blocksJob?.cancel()
        blocksJob = viewModelScope.launch {
            userRepository.getMyBlocks().collect { result ->
                if (!sameCheckinAccount(account)) return@collect
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingBlocks = true) }
                    is Resource.Success -> _uiState.update { it.copy(blockedUsers = result.data, isLoadingBlocks = false) }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoadingBlocks = false) }
                        _eventFlow.emit(ProfileEvent.ShowToast(result.message))
                    }
                }
            }
        }
    }

    fun unblockUser(username: String) {
        viewModelScope.launch {
            userRepository.unblockUser(username).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ProfileEvent.ShowToast("已解除对 @$username 的屏蔽"))
                        loadBlockedUsers()
                    }
                    is Resource.Error -> _eventFlow.emit(ProfileEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    fun ensureCheckinStatus() {
        if (siteCheckinDay() == clockDay && !_uiState.value.checkinError &&
            retainedReadFresh(SystemClock.elapsedRealtime(), statusReadAt)) return
        loadCheckinStatus()
    }

    fun loadCheckinStatus() {
        val id = _uiState.value.user?.id ?: return
        if (!sameCheckinAccount(id) || _uiState.value.isCheckingIn || statusJob?.isActive == true) return
        val requestedOn = siteCheckinDay()
        if (requestedOn != clockDay) {
            clockDay = requestedOn
            statusReadAt = null
            serverDay = null
            val cached = prefs.getString(id, null) == requestedOn
            _uiState.update { it.copy(checkinKnown = cached, isCheckedIn = cached, checkinError = false) }
        }
        val revision = ++checkinWorkRevision
        _uiState.update { it.copy(checkinError = false) }
        statusJob = viewModelScope.launch {
            val response = userRepository.getCheckinStatus().last()
            if (!sameCheckinAccount(id) || revision != checkinWorkRevision) return@launch
            if (requestedOn != siteCheckinDay()) {
                statusJob = null
                loadCheckinStatus()
                return@launch
            }
            when (response) {
                is Resource.Success -> {
                    val confirmedOn = verifiedCheckinDay(response.data.today, requestedOn)
                    statusReadAt = SystemClock.elapsedRealtime()
                    renderConfirmedCheckin(id, confirmedOn, response.data.checkedToday)
                    _uiState.update { it.copy(checkinStatus = response.data) }
                }
                is Resource.Error -> _uiState.update { it.copy(checkinError = true) }
                Resource.Loading -> Unit
            }
        }
    }

    fun makeupCheckin() {
        viewModelScope.launch {
            userRepository.makeupCheckin().collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _eventFlow.emit(ProfileEvent.ShowToast("✓ ${result.data}"))
                        loadCheckinStatus()
                    }
                    is Resource.Error -> _eventFlow.emit(ProfileEvent.ShowToast(result.message))
                    else -> {}
                }
            }
        }
    }

    fun loadAchievements() {
        if (!tokens.isLoggedIn.value || tokens.chatSessionGeneration.value != sessionAtOpen || achievementsJob?.isActive == true) return
        achievementsJob = viewModelScope.launch {
            userRepository.getMyAchievements().collect { result ->
                if (result is Resource.Success && tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == sessionAtOpen) {
                    _uiState.update { it.copy(achievements = result.data) }
                }
            }
        }
    }
}
