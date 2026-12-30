package top.deepcommunity.app.core.network

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import top.deepcommunity.app.core.common.Constants
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: DeviceSessionStore
) {
    private val _isLoggedIn = MutableStateFlow(!getAccessToken().isNullOrBlank())
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()
    private val _chatSessionGeneration = MutableStateFlow(0L)
    internal val chatSessionGeneration = _chatSessionGeneration.asStateFlow()

    @Synchronized fun getAccessToken(): String? = store.read(Constants.KEY_ACCESS_TOKEN)

    private var previousReadToken: String? = null

    // A random, encrypted session namespace survives process restart and ordinary
    // token refresh. Explicit replacement/logout invalidates all old artwork keys.
    @Synchronized internal fun artworkSession(): top.deepcommunity.app.core.media.ArtworkSession? {
        val stamp = requestSession() ?: return null
        val scope = store.read(DeviceSessionStore.ARTWORK_SCOPE) ?: java.util.UUID.randomUUID().toString().also {
            store.set(DeviceSessionStore.ARTWORK_SCOPE to it)
        }
        return top.deepcommunity.app.core.media.ArtworkSession(scope, stamp.generation)
    }

    @Synchronized internal fun stampRead(method: String, bearer: String?) =
        chatReadStamp(method, bearer, requestSession(), previousReadToken)

    @Synchronized fun saveAccessToken(token: String) {
        previousReadToken = null
        val previous = getAccessToken()
        if (previous != token) store.forgetPreviousWhenMemoryOnly()
        if (previous != null && previous != token) _chatSessionGeneration.update { it + 1 }
        if (previous != token) {
            store.set(Constants.KEY_ACCESS_TOKEN to token,
                DeviceSessionStore.ARTWORK_SCOPE to java.util.UUID.randomUUID().toString())
        } else store.set(Constants.KEY_ACCESS_TOKEN to token)
        _isLoggedIn.value = true
    }

    // Only invoked inside ifCurrent for a successful refresh of this same account.
    @Synchronized internal fun setRefreshedToken(token: String) {
        previousReadToken = getAccessToken()
        store.set(Constants.KEY_ACCESS_TOKEN to token)
    }

    @Synchronized fun saveCurrentUserJson(userJson: String) {
        store.set(Constants.KEY_CURRENT_USER_JSON to userJson)
    }

    @Synchronized fun getCurrentUserJson(): String? = store.read(Constants.KEY_CURRENT_USER_JSON)

    @Synchronized internal fun requestSession(): SessionStamp? =
        getAccessToken()?.takeIf { it.isNotBlank() }?.let { SessionStamp(_chatSessionGeneration.value, it) }

    // Serialize installing/expiring a refresh result with logout and local account changes,
    // but never hold this lock for network I/O.
    @Synchronized internal fun ifCurrent(stamp: SessionStamp, action: () -> Unit): Boolean {
        if (requestSession() != stamp) return false
        action()
        return true
    }

    @Synchronized fun clearAll() {
        previousReadToken = null
        store.forgetPreviousWhenMemoryOnly()
        store.set(Constants.KEY_ACCESS_TOKEN to null, Constants.KEY_CURRENT_USER_JSON to null, DeviceSessionStore.ARTWORK_SCOPE to null)
        _isLoggedIn.value = false
        // StateFlow may conflate a rapid false/true account switch. The
        // monotonic generation also invalidates any in-flight batch.
        _chatSessionGeneration.update { it + 1 }
        top.deepcommunity.app.core.notification.DeepNotificationHelper.clearInbox(context)
        top.deepcommunity.app.core.notification.DeepNotificationHelper.clearGroupChats(context)
    }
}
