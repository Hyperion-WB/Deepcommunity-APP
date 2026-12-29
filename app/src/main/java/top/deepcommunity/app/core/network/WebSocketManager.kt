package top.deepcommunity.app.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import top.deepcommunity.app.core.common.Constants
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import javax.inject.Inject
import javax.inject.Singleton

internal data class ChatSocketOpened(val session: Long, val ordinal: Long)

@Singleton
class WebSocketManager @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val tokenManager: TokenManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var socket: WebSocket? = null
    private var active = false
    private var heartbeat: Job? = null
    private var retry: Job? = null
    private var retryMs = 750L
    private var checkedHandshake = false

    // Protocol ping detects half-open connections even if no chat traffic
    // arrives. Keep the application's existing JSON heartbeat for presence.
    private val socketClient by lazy {
        okHttpClient.newBuilder().pingInterval(20, TimeUnit.SECONDS).build()
    }

    private var ordinal = 0L
    private val _openedConnections = MutableStateFlow<ChatSocketOpened?>(null)
    internal val openedConnections = _openedConnections.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<String>(
        extraBufferCapacity = 96, onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val incomingMessages: SharedFlow<String> = _incomingMessages.asSharedFlow()

    /** One authenticated connection shared by app notifications and chat screens.
     * Access/session secrets are never stored in an Android notification or URL. */
    @Synchronized
    fun connect() {
        active = true
        if (socket != null || retry != null || !tokenManager.isLoggedIn.value) return
        val stamp = tokenManager.requestSession() ?: return
        val token = stamp.token
        val generation = stamp.generation
        val request = Request.Builder()
            .url(Constants.WS_URL)
            .header("Sec-WebSocket-Protocol", "access_token, $token")
            .build()
        socket = socketClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) = opened(webSocket, generation)

            override fun onMessage(webSocket: WebSocket, text: String) = received(webSocket, generation, text)
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = lost(webSocket, stamp.takeIf { code == 4001 })
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) =
                lost(webSocket, stamp.takeIf { response?.code == 401 || response?.code == 403 })
        })
    }

    @Synchronized
    private fun opened(connection: WebSocket, generation: Long) {
        if (socket !== connection || !active || !tokenManager.isLoggedIn.value ||
            tokenManager.chatSessionGeneration.value != generation) return
        _openedConnections.value = ChatSocketOpened(generation, ++ordinal)
        checkedHandshake = false
        retryMs = 750L
        heartbeat?.cancel()
        // Only the existing socket heartbeat, not HTTP background polling.
        heartbeat = scope.launch {
            while (isActive) {
                delay(30_000)
                if (!connection.send("""{"type":"ping"}""")) break
            }
        }
    }

    @Synchronized
    private fun received(connection: WebSocket, generation: Long, text: String) {
        if (socket !== connection || !active || !tokenManager.isLoggedIn.value ||
            tokenManager.chatSessionGeneration.value != generation) return
        val value = text.trim()
        if (value == "pong" || value == """{"type":"pong"}""") return
        _incomingMessages.tryEmit(text)
    }

    @Synchronized
    private fun lost(connection: WebSocket, rejected: SessionStamp?) {
        if (socket !== connection) return
        socket = null
        _openedConnections.value = null
        heartbeat?.cancel()
        heartbeat = null
        if (!active || !tokenManager.isLoggedIn.value || retry != null) return
        val wait = retryMs + Random.nextLong(0L, 251L)
        retryMs = (retryMs * 2).coerceAtMost(45_000)
        // A rejected websocket handshake may surface as HTTP 403 before
        // upgrade. Only an authenticated HTTP 401 can initiate token refresh.
        val check = rejected != null && !checkedHandshake
        if (check) checkedHandshake = true
        retry = scope.launch {
            delay(wait)
            if (check && tokenManager.requestSession() == rejected) {
                val probe = Request.Builder().url(Constants.BASE_URL + "api/auth/me").build()
                try {
                    okHttpClient.newCall(probe).execute().use { /* shared authenticator owns refresh */ }
                } catch (_: java.io.IOException) { /* retain reconnect backoff */ }
            }
            synchronized(this@WebSocketManager) {
                if (retry === coroutineContext[Job]) {
                    retry = null
                    if (active && tokenManager.isLoggedIn.value) connect()
                }
            }
        }
    }

    @Synchronized
    fun disconnect() {
        active = false
        heartbeat?.cancel()
        heartbeat = null
        retry?.cancel()
        retry = null
        checkedHandshake = false
        retryMs = 750L
        val previous = socket
        socket = null
        _openedConnections.value = null
        previous?.cancel()
    }
}
