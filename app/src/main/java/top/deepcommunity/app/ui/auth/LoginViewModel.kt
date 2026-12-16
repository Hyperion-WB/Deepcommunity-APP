package top.deepcommunity.app.ui.auth

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.UserDto
import top.deepcommunity.app.data.model.LoginResponse
import top.deepcommunity.app.data.repository.AuthRepository
import javax.inject.Inject

data class LoginUiState(
    val usernameOrEmail: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val providers: Set<LoginProvider> = emptySet(),
    val awaitingBrowser: LoginProvider? = null,
    val browserLaunch: String? = null,
    val appQrAvailable: Boolean = false
)

sealed interface LoginEvent {
    data class LoginSuccess(val user: UserDto) : LoginEvent
    data class ShowSnackbar(val message: String) : LoginEvent
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val nativeOAuth: NativeOAuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<LoginEvent>()
    val eventFlow: SharedFlow<LoginEvent> = _eventFlow.asSharedFlow()

    private var pending: PendingOAuth? = null
    private var expiration: Job? = null

    init {
        viewModelScope.launch {
            val available = nativeOAuth.available()
            _uiState.update { it.copy(providers = available) }
        }
        viewModelScope.launch {
            val qrAvailable = nativeOAuth.qrAvailable()
            _uiState.update { it.copy(appQrAvailable = qrAvailable) }
        }
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            OAuthReturns.events.collect { returned -> handleBrowserReturn(returned) }
        }
    }

    fun startOAuth(provider: LoginProvider, appId: String) {
        val state = _uiState.value
        if (state.isLoading || provider !in state.providers || authRepository.isLoggedIn.value) return
        cancelBrowserLogin()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val proof = createOAuthProof()
            val started = nativeOAuth.start(provider, proof, appId)
            val launchUrl = started?.let { buildOAuthLaunchUrl(provider, it.flow) }
            if (started == null || launchUrl == null || started.expirySeconds !in 1..600) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "无法开启授权，请稍后重试") }
                return@launch
            }
            val wait = started.expirySeconds * 1_000L
            val request = PendingOAuth(provider, started.flow, proof, SystemClock.elapsedRealtime() + wait)
            pending = request
            _uiState.update { it.copy(isLoading = false, awaitingBrowser = provider, browserLaunch = launchUrl) }
            expiration = viewModelScope.launch {
                delay(wait)
                if (pending === request) {
                    pending = null
                    _uiState.update { it.copy(awaitingBrowser = null, browserLaunch = null, errorMessage = "授权已过期，请重新发起") }
                }
            }
        }
    }

    fun cancelBrowserLogin() {
        expiration?.cancel()
        expiration = null
        pending = null
        _uiState.update { it.copy(awaitingBrowser = null, browserLaunch = null) }
    }

    fun consumeBrowserLaunch(url: String): Boolean {
        if (_uiState.value.browserLaunch != url) return false
        _uiState.update { it.copy(browserLaunch = null) }
        return true
    }

    fun onBrowserUnavailable() {
        cancelBrowserLogin()
        _uiState.update { it.copy(errorMessage = "未找到可用的系统浏览器") }
    }

    private fun handleBrowserReturn(returned: OAuthBrowserReturn) {
        val request = pending ?: return
        if (_uiState.value.isLoading || authRepository.isLoggedIn.value ||
            !request.accepts(returned, SystemClock.elapsedRealtime())) return
        // Consume locally before dispatch, so duplicate Intents cannot exchange twice.
        cancelBrowserLogin()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch { finishExternal(nativeOAuth.exchange(request, returned)) }
    }

    fun completeExternalLogin(response: LoginResponse) {
        if (_uiState.value.isLoading || authRepository.isLoggedIn.value) return
        cancelBrowserLogin()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch { finishExternal(nativeOAuth.completeLogin(response)) }
    }

    private suspend fun finishExternal(result: Resource<UserDto>) {
        when (result) {
            is Resource.Success -> {
                _uiState.update { it.copy(isLoading = false, password = "") }
                _eventFlow.emit(LoginEvent.LoginSuccess(result.data))
            }
            is Resource.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
            Resource.Loading -> Unit
        }
    }

    fun onUsernameOrEmailChange(value: String) {
        _uiState.update { it.copy(usernameOrEmail = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun login() {
        val state = _uiState.value
        if (state.isLoading || authRepository.isLoggedIn.value) return
        if (state.usernameOrEmail.isBlank()) {
            _uiState.update { it.copy(errorMessage = "请输入用户名或邮箱") }
            return
        }
        if (state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "请输入密码") }
            return
        }

        cancelBrowserLogin()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            authRepository.login(state.usernameOrEmail.trim(), state.password).collect { result ->
                when (result) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                    }
                    is Resource.Success -> {
                        _uiState.update { it.copy(isLoading = false, password = "") }
                        _eventFlow.emit(LoginEvent.LoginSuccess(result.data))
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                        _eventFlow.emit(LoginEvent.ShowSnackbar(result.message))
                    }
                }
            }
        }
    }
}
