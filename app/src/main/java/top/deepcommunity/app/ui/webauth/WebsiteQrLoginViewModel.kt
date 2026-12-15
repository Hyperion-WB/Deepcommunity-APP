package top.deepcommunity.app.ui.webauth

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.WebsiteQrApi
import top.deepcommunity.app.data.api.WebsiteQrScanRequest
import top.deepcommunity.app.data.api.WebsiteQrSessionRequest
import top.deepcommunity.app.data.repository.AuthRepository

internal sealed interface WebsiteQrUiState {
    data object Start : WebsiteQrUiState
    data object Scanning : WebsiteQrUiState
    data object Checking : WebsiteQrUiState
    data class Review(val username: String, val nickname: String) : WebsiteQrUiState
    data object Confirming : WebsiteQrUiState
    data object Confirmed : WebsiteQrUiState
    data class Failure(val reason: WebsiteQrFailure) : WebsiteQrUiState
}

@HiltViewModel
class WebsiteQrLoginViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    retrofit: Retrofit,
    client: OkHttpClient,
    private val auth: AuthRepository,
    private val tokens: TokenManager
) : ViewModel() {
    // Do not log scan tokens or the challenge ID (which the server puts in a
    // GET query); never carry cookies, redirect, auto-refresh as another account,
    // cache, or automatically retry an authorization POST.
    private val api = retrofit.newBuilder().baseUrl(WEBSITE_QR_ORIGIN).client(
        client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .cookieJar(CookieJar.NO_COOKIES)
            .authenticator(Authenticator.NONE)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .cache(null)
            .build()
    ).build().create(WebsiteQrApi::class.java)

    private class Account(val id: String, val username: String, val generation: Long)
    private class Credentials(val account: Account, val bearer: String)
    private class Approval(val account: Account, val sessionId: String)
    private var pending: Approval? = null
    private var work: Job? = null
    private var epoch = 0L
    private val openingGeneration = tokens.chatSessionGeneration.value
    private val _state = MutableStateFlow<WebsiteQrUiState>(WebsiteQrUiState.Start)
    internal val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(tokens.isLoggedIn, tokens.chatSessionGeneration) { loggedIn, generation ->
                loggedIn && generation == openingGeneration
            }.collect { active ->
                if (!active) fail(WebsiteQrFailure.SignedOut)
            }
        }
    }

    private fun credentials(expected: Account? = null): Credentials? {
        val generation = tokens.chatSessionGeneration.value
        if (!tokens.isLoggedIn.value || generation != openingGeneration) return null
        val user = auth.getSavedUser()?.takeIf { it.id.isNotBlank() && it.username.isNotBlank() } ?: return null
        if (expected != null &&
            (expected.generation != generation || expected.id != user.id || expected.username != user.username)
        ) return null
        val bearer = tokens.getAccessToken()?.takeIf(String::isNotBlank) ?: return null
        if (!tokens.isLoggedIn.value || tokens.chatSessionGeneration.value != generation) return null
        return Credentials(Account(user.id, user.username, generation), "Bearer $bearer")
    }

    internal fun startCamera() {
        if (credentials() == null) return fail(WebsiteQrFailure.SignedOut)
        reset(WebsiteQrUiState.Scanning)
    }

    internal fun photoUnavailable() = fail(WebsiteQrFailure.UnreadablePhoto)

    internal fun permissionDenied() = fail(WebsiteQrFailure.PermissionDenied)
    internal fun cameraUnavailable() {
        if (_state.value == WebsiteQrUiState.Scanning) fail(WebsiteQrFailure.CameraUnavailable)
    }

    internal fun acceptCamera(values: List<String>) {
        if (_state.value != WebsiteQrUiState.Scanning) return
        processCodes(values)
    }

    internal fun acceptPhoto(uri: Uri) {
        if (_state.value == WebsiteQrUiState.Checking || _state.value == WebsiteQrUiState.Confirming) return
        if (credentials() == null) return fail(WebsiteQrFailure.SignedOut)
        reset(WebsiteQrUiState.Checking)
        val currentEpoch = epoch
        work = viewModelScope.launch {
            try {
                val values = readWebsiteQrPhoto(context, uri)
                if (currentEpoch == epoch) processCodes(values)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (currentEpoch == epoch) fail(WebsiteQrFailure.UnreadablePhoto)
            }
        }
    }

    private fun processCodes(values: List<String>) {
        val candidates = values.distinct()
        when {
            candidates.isEmpty() -> fail(WebsiteQrFailure.NoCode)
            candidates.size > 1 -> fail(WebsiteQrFailure.Multiple)
            else -> parseWebsiteQr(candidates.single())?.let(::scan) ?: fail(WebsiteQrFailure.Invalid)
        }
    }

    private fun scan(code: WebsiteQrCode) {
        val initiated = credentials() ?: return fail(WebsiteQrFailure.SignedOut)
        reset(WebsiteQrUiState.Checking)
        val currentEpoch = epoch
        work = viewModelScope.launch {
            try {
                val scanned = api.scan(initiated.bearer, WebsiteQrScanRequest(code.scanToken)).also { it.errorBody()?.close() }
                if (!stillCurrent(currentEpoch, initiated.account)) return@launch
                val session = body(scanned)?.sessionId ?: return@launch
                if (!validWebsiteQrSession(session)) return@launch fail(WebsiteQrFailure.Unavailable)
                val reader = credentials(initiated.account) ?: return@launch fail(WebsiteQrFailure.SignedOut)
                val response = api.review(reader.bearer, session).also { it.errorBody()?.close() }
                if (!stillCurrent(currentEpoch, initiated.account)) return@launch
                val details = body(response) ?: return@launch
                if (!matchesWebsiteQrReview(session, initiated.account.username, details.sessionId, details.username))
                    return@launch fail(WebsiteQrFailure.Denied)
                pending = Approval(initiated.account, session)
                _state.value = WebsiteQrUiState.Review(
                    cleanQrDisplayName(details.username), cleanQrDisplayName(details.nickname)
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (currentEpoch == epoch) fail(WebsiteQrFailure.Unavailable)
            }
        }
    }

    /** Sole login authorizer, called only by the visible confirmation button. */
    internal fun confirm() {
        if (_state.value !is WebsiteQrUiState.Review) return
        val approval = pending ?: return fail(WebsiteQrFailure.Expired)
        val before = credentials(approval.account) ?: return fail(WebsiteQrFailure.SignedOut)
        _state.value = WebsiteQrUiState.Confirming
        val currentEpoch = epoch
        work = viewModelScope.launch {
            var attempted = false
            try {
                // Review again before send: the 120-second browser timer does
                // not start from scan and the device clock cannot extend it.
                val check = api.review(before.bearer, approval.sessionId).also { it.errorBody()?.close() }
                if (!stillCurrent(currentEpoch, approval.account)) return@launch
                val details = body(check) ?: return@launch
                if (!matchesWebsiteQrReview(approval.sessionId, approval.account.username, details.sessionId, details.username))
                    return@launch fail(WebsiteQrFailure.Denied)
                val signer = credentials(approval.account) ?: return@launch fail(WebsiteQrFailure.SignedOut)
                attempted = true
                val response = api.confirm(signer.bearer, WebsiteQrSessionRequest(approval.sessionId)).also { it.errorBody()?.close() }
                if (!stillCurrent(currentEpoch, approval.account)) return@launch
                if (response.isSuccessful && response.body()?.status == "confirmed") {
                    reset(WebsiteQrUiState.Confirmed)
                } else fail(if (!response.isSuccessful && response.code() in 400..499)
                    websiteQrHttpFailure(response.code()) else WebsiteQrFailure.UnknownConfirmation)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (currentEpoch == epoch) fail(
                    if (attempted) WebsiteQrFailure.UnknownConfirmation else WebsiteQrFailure.Unavailable
                )
            }
        }
    }

    private fun stillCurrent(expectedEpoch: Long, account: Account): Boolean {
        if (expectedEpoch != epoch) return false
        if (credentials(account) != null) return true
        fail(WebsiteQrFailure.SignedOut)
        return false
    }

    private fun <T> body(response: Response<T>): T? {
        val value = response.body().takeIf { response.isSuccessful }
        if (value == null) fail(if (response.isSuccessful) WebsiteQrFailure.Unavailable else websiteQrHttpFailure(response.code()))
        return value
    }

    internal fun cancel() = reset(WebsiteQrUiState.Start)

    private fun fail(reason: WebsiteQrFailure) = reset(WebsiteQrUiState.Failure(reason))

    private fun reset(next: WebsiteQrUiState) {
        epoch++
        work?.cancel()
        work = null
        pending = null
        _state.value = next
    }
}
