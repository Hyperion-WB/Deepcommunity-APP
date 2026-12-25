package top.deepcommunity.app.core.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import okhttp3.Authenticator
import okhttp3.CookieJar
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.UserDto
import top.deepcommunity.app.data.model.UserNoticePreferences
import top.deepcommunity.app.ui.chat.ChatQueuedMessage
import java.time.LocalTime
import java.time.ZoneId

@Serializable
internal data class ReplyMuteLists(val groups: List<String>, val convs: List<String>)

/** Explicit header on a stripped client: never retry a read or write under
 * whichever account happens to be signed in when an async call executes. */
internal interface QuickReplyReadApi {
    @GET("api/auth/me")
    suspend fun profile(@Header("Authorization") bearer: String): Response<UserDto>
    @GET("api/users/me/muted")
    suspend fun mutes(@Header("Authorization") bearer: String): Response<ReplyMuteLists>
}

class QuickReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nonce = QuickReplyActions.readNonce(intent) ?: return
        val app = context.applicationContext
        val ticket = QuickReplyActions.consume(nonce)
        val text = runCatching {
            quickReplyText(RemoteInput.getResultsFromIntent(intent)?.getCharSequence(QuickReplyActions.INPUT))
        }.getOrNull()
        val completion = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            var submitted = false
            try {
                val result = if (ticket == null) QuickReplyResult.EXPIRED
                else if (text == null) QuickReplyResult.INVALID
                else try {
                    withTimeoutOrNull(8_000) {
                        guardedQuickReply(app, ticket, text) { submitted = true }
                    } ?: if (submitted) QuickReplyResult.UNCERTAIN else QuickReplyResult.OFFLINE
                } catch (_: CancellationException) {
                    if (submitted) QuickReplyResult.UNCERTAIN else QuickReplyResult.DENIED
                } catch (_: Exception) {
                    if (submitted) QuickReplyResult.UNCERTAIN else QuickReplyResult.OFFLINE
                }
                // Android prohibits opening Activities from notification
                // trampolines. Return a silent result card whose immutable
                // tap uses the verified destination, never the reply text.
                DeepNotificationHelper.showQuickReplyResult(app, nonce, ticket, result)
            } finally {
                completion.finish()
            }
        }
    }
}

/** Cancel pending work upon logout/account replacement, and still use the
 * captured signed bearer for the narrow race once a request has left the app. */
private suspend fun guardedQuickReply(context: Context, ticket: QuickReplyTicket,
    text: String, beforePost: () -> Unit): QuickReplyResult = coroutineScope {
    val session = quickReplyDeps(context).session()
    val work = async(start = CoroutineStart.LAZY) { deliverQuickReply(context, ticket, text, beforePost) }
    val watch = launch(start = CoroutineStart.UNDISPATCHED) {
        session.isLoggedIn.combine(session.chatSessionGeneration) { signed, generation ->
            signed && generation == ticket.generation
        }.first { !it }
        work.cancel()
    }
    try { work.await() } finally { watch.cancel() }
}

private suspend fun deliverQuickReply(
    context: Context, ticket: QuickReplyTicket, text: String, beforePost: () -> Unit
): QuickReplyResult {
    val deps = quickReplyDeps(context)
    val session = deps.session()
    if (!QuickReplyActions.current(context, ticket, session)) return QuickReplyResult.EXPIRED
    val token = session.getAccessToken()?.takeIf(String::isNotBlank) ?: return QuickReplyResult.DENIED
    val bearer = "Bearer " + token
    fun current() = QuickReplyActions.current(context, ticket, session) && session.getAccessToken() == token

    val api = deps.retrofit().newBuilder().client(deps.http().newBuilder()
        .apply { interceptors().clear(); networkInterceptors().clear() }
        .authenticator(Authenticator.NONE).cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .build()).build().create(QuickReplyReadApi::class.java)
    val repository = deps.repository()
    val anchor = ticket.anchor
    val proof = withTimeoutOrNull(3_000) {
        coroutineScope {
            val profile = async { api.profile(bearer).bodyIfOk() }
            val mutes = async { api.mutes(bearer).bodyIfOk() }
            val target = async {
                if (anchor.group) {
                    // The search endpoint checks membership and excludes
                    // recalled/hidden anchors. It does not mark messages read.
                    val message = anchor.message ?: return@async false
                    repository.searchMemberRoom(bearer, anchor.conversation, text = "",
                        around = message, limit = 1, current = ::current).any { it.id == message }
                } else when (val rows = repository.postShareConversations(bearer)) {
                    is Resource.Success -> rows.data.any { it.id == anchor.conversation }
                    else -> false
                }
            }
            val account = profile.await()
            val muted = mutes.await()
            val targetAllowed = target.await()
            if (account == null || muted == null) return@coroutineScope null
            val prefs = account.notificationPrefs ?: UserNoticePreferences()
            val allowed = noticeOwner(account.id) == ticket.owner && account.dndEnabled != true &&
                !prefs.quietAt(LocalTime.now(ZoneId.of("Asia/Shanghai"))) &&
                (if (anchor.group) anchor.conversation !in muted.groups else anchor.conversation !in muted.convs) &&
                targetAllowed
            account.id.takeIf { allowed }
        }
    } ?: return QuickReplyResult.DENIED
    if (!current()) return QuickReplyResult.DENIED

    // A quick reply sends ordinary text into the exact verified conversation.
    // Do not quote a snapshot which could be recalled between check and send.
    // The existing signed message transport disables automatic write retry.
    val item = ChatQueuedMessage(ticket.nonce, text, replyId = null, group = anchor.group)
    beforePost()
    val sent = withTimeoutOrNull(3_500) { repository.sendQueued(anchor.conversation, bearer, item) }
    if (!current()) return QuickReplyResult.UNCERTAIN
    if (sent is Resource.Success && quickReplyReceiptMatches(sent.data, ticket, proof))
        return QuickReplyResult.SENT
    // Lost response is not a failed transaction. One read-only reconciliation
    // by the same client_msg_id; no retry, no second identifier or body storage.
    val page = withTimeoutOrNull(1_200) {
        repository.chatHistoryPage(anchor.conversation, anchor.group, bearer, cursor = null, size = 25)
    }
    return if (current() && page?.ascending?.any { quickReplyReceiptMatches(it, ticket, proof) } == true)
        QuickReplyResult.SENT else QuickReplyResult.UNCERTAIN
}

private fun <T> Response<T>.bodyIfOk(): T? {
    if (!isSuccessful) { errorBody()?.close(); return null }
    return body()
}
