package top.deepcommunity.app.core.notification

import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import top.deepcommunity.app.R
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.ChatRepository

@EntryPoint
@InstallIn(SingletonComponent::class)
interface QuickReplyDependencies {
    fun session(): TokenManager
    fun repository(): ChatRepository
    fun retrofit(): Retrofit
    fun http(): OkHttpClient
}

internal fun quickReplyDeps(context: Context): QuickReplyDependencies =
    EntryPointAccessors.fromApplication(context.applicationContext, QuickReplyDependencies::class.java)

internal object QuickReplyActions {
    const val ACTION = "top.deepcommunity.app.ACTION_QUICK_REPLY"
    const val INPUT = "dc_notice_reply_text"
    const val NONCE = "dc_notice_reply_nonce"
    private const val SCHEME = "deepcommunity-notice"
    private const val HOST = "quick-reply"
    private val ledger = QuickReplyLedger()
    private val requestIds = AtomicInteger(0x524500)

    fun revoke(cardId: Int) = ledger.revoke(cardId)
    fun consume(nonce: String) = ledger.consume(nonce)
    fun mayReplace(cardId: Int, nonce: String) = ledger.mayReplace(cardId, nonce)

    fun attach(context: Context, builder: NotificationCompat.Builder, cardId: Int,
               anchor: NoticeChatAnchor?, owner: String?) {
        revoke(cardId)
        // Older systems cannot guarantee authenticating an inline action.
        // Those cards retain their ordinary immutable tap-to-chat action.
        if (Build.VERSION.SDK_INT < 31 || !replyableAnchor(anchor) || owner == null ||
            !NoticePreviewPreference.enabled(context)) return
        val session = runCatching { quickReplyDeps(context).session() }.getOrNull() ?: return
        val generation = session.chatSessionGeneration.value
        val token = session.getAccessToken()?.takeIf(String::isNotBlank) ?: return
        if (!session.isLoggedIn.value || noticeOwnerFromJson(session.getCurrentUserJson()) != owner ||
            session.chatSessionGeneration.value != generation || session.getAccessToken() != token) return
        val ticket = ledger.issue(cardId, anchor ?: return, owner, generation,
            SystemClock.elapsedRealtime()) ?: return
        // RemoteInput needs mutability, but all routing information stays in
        // the process-local ledger. Intent is explicit, nonexported, one-shot;
        // the random prepopulated data URI cannot be supplied as fill-in extras.
        val intent = Intent(context, QuickReplyReceiver::class.java)
            .setAction(ACTION)
            .setData(Uri.Builder().scheme(SCHEME).authority(HOST).appendPath(ticket.nonce).build())
        val pending = PendingIntent.getBroadcast(context, requestIds.incrementAndGet(), intent,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_ONE_SHOT)
        val remote = RemoteInput.Builder(INPUT).setLabel("回复消息").setAllowFreeFormInput(true).build()
        val action = NotificationCompat.Action.Builder(R.drawable.ic_stat_inbox, "回复", pending)
            .addRemoteInput(remote)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setAllowGeneratedReplies(false)
            .setShowsUserInterface(false)
            .setAuthenticationRequired(true)
            .build()
        builder.addAction(action).addExtras(Bundle().apply { putString(NONCE, ticket.nonce) })
    }

    fun readNonce(intent: Intent): String? {
        if (intent.action != ACTION) return null
        val uri = intent.data ?: return null
        if (uri.scheme != SCHEME || uri.authority != HOST || uri.query != null ||
            uri.fragment != null || uri.pathSegments.size != 1) return null
        val value = uri.pathSegments.single()
        return value.takeIf { runCatching { UUID.fromString(it).toString() == it }.getOrDefault(false) }
    }

    fun unlocked(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == false

    fun boundToAccount(ticket: QuickReplyTicket, session: TokenManager): Boolean =
        session.isLoggedIn.value && session.chatSessionGeneration.value == ticket.generation &&
            noticeOwnerFromJson(session.getCurrentUserJson()) == ticket.owner

    fun current(context: Context, ticket: QuickReplyTicket, session: TokenManager): Boolean =
        session.isLoggedIn.value && quickReplyCurrent(ticket, noticeOwnerFromJson(session.getCurrentUserJson()),
            session.chatSessionGeneration.value, SystemClock.elapsedRealtime(),
            NoticePreviewPreference.enabled(context), unlocked(context))
}
