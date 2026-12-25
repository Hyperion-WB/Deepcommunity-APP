package top.deepcommunity.app.core.notification

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.Response
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.core.network.WebSocketManager
import top.deepcommunity.app.data.api.AuthApi
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.api.UserApi
import top.deepcommunity.app.data.repository.ChatRepository

/** Live delivery while Android retains this process/connection, not OS push.
 * The optional JobScheduler catch-up is separate from this live connection. */
@Singleton
class GroupChatAlerts @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: TokenManager,
    private val socket: WebSocketManager,
    private val repository: ChatRepository,
    private val auth: AuthApi,
    private val chat: ChatApi,
    private val user: UserApi
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sessionJob: Job? = null
    private var focus: Pair<Any, String>? = null
    private val siteZone = ZoneId.of("Asia/Shanghai")

    /** Called when the app UI starts, not when a launcher widget starts it. */
    internal fun start() {
        if (sessionJob != null) return
        sessionJob = scope.launch {
            session.isLoggedIn.combine(session.chatSessionGeneration) { signedIn, generation ->
                signedIn to generation
            }.collectLatest { (signedIn, generation) ->
                if (!signedIn || !session.isLoggedIn.value) {
                    socket.disconnect()
                    ArtistLiveNotifications.clear(context)
                    DeepNotificationHelper.clearGroupChats(context)
                    return@collectLatest
                }
                try {
                    watchSession(generation)
                } finally {
                    socket.disconnect()
                    ArtistLiveNotifications.clear(context)
                    DeepNotificationHelper.clearGroupChats(context)
                    focus = null
                }
            }
        }
    }

    internal fun setFocus(owner: Any, room: String?) {
        if (room != null) focus = owner to room
        else if (focus?.first === owner) focus = null
    }

    private suspend fun watchSession(generation: Long): Unit = coroutineScope {
        val signals = GroupAlertSignals()
        val wakes = Channel<Unit>(Channel.CONFLATED)
        var knownUser: String? = null
        fun activeSession() = session.isLoggedIn.value && session.chatSessionGeneration.value == generation
        launch(start = CoroutineStart.UNDISPATCHED) {
            socket.incomingMessages.onSubscription {
                if (activeSession()) socket.connect()
            }.mapNotNull { raw ->
                if (!raw.contains("\"room_id\"")) return@mapNotNull null
                val group = groupSignal(raw, NoticePreviewPreference.enabled(context))
                val live = if (LiveUpdateSettings.enabled(context)) artistLiveSignal(raw) else null
                if (group == null && live == null) null else group to live
            }.flowOn(Dispatchers.Default).collect { (group, live) ->
                if (!activeSession()) return@collect
                // Own task state comes through this existing socket even when
                // the room is focused or its incoming chat alerts are suppressed.
                live?.let { ArtistLiveNotifications.accept(context, session, generation, it) }
                val event = group ?: return@collect
                if (event is GroupSignal.Arrived &&
                    (event.arrival.room == focus?.second || event.arrival.sender == knownUser)) return@collect
                if (signals.queue(event)) {
                    if (event is GroupSignal.Arrived) wakes.trySend(Unit)
                    else syncActive(signals.count)
                }
            }
        }
        launch(start = CoroutineStart.UNDISPATCHED) {
            repository.confirmedReads.collect { if (activeSession() && signals.confirmed(it)) syncActive(signals.count) }
        }
        launch {
            for (ignored in wakes) {
                // Batch short bursts (including mention/recall pair frames) and
                // bound network use, even in a busy public group.
                kotlinx.coroutines.delay(950)
                val batch = signals.begin()
                if (batch.isNotEmpty() && activeSession() && DeepNotificationHelper.canNotify(context)) {
                    val eligible = runCatchingFetch {
                        coroutineScope {
                            val profile = async { auth.getCurrentUser().bodyIfOk() }
                            val muted = async { user.getMutedGroupRooms().bodyIfOk() }
                            val rooms = async { chat.getGroups().bodyIfOk() }
                            val account = profile.await() ?: return@coroutineScope null
                            knownUser = account.id
                            val mutedIds = muted.await()?.groups?.toSet() ?: return@coroutineScope null
                            val memberRooms = rooms.await()?.filter { it.isMember } ?: return@coroutineScope null
                            val groups = memberRooms.associate { it.id to it.unreadCount.coerceAtLeast(0) }
                            signals.reconcile(batch, groups, mutedIds, account.id,
                                account.dndEnabled == true || account.notificationPrefs.quietAt(LocalTime.now(siteZone)),
                                account.notificationPrefs, focus?.second, memberRooms.associate { it.id to it.name })
                        }
                    }
                    if (eligible != null && activeSession()) {
                        if (eligible.action == InboxAction.ANNOUNCE) {
                            knownUser?.let { BackgroundGroupChecks.recordLive(context, it, eligible.count) }
                        }
                        val preview = eligible.preview?.takeIf { card ->
                            card.anchor?.let(signals::stillVisible) == true
                        }
                        // A confirmed read/recall may have arrived during the
                        // reconciliation suspension. Never restore its preview.
                        val currentCount = signals.count
                        val action = if (currentCount == 0) InboxAction.CANCEL
                            else if (currentCount != eligible.count) InboxAction.SYNC_ACTIVE else eligible.action
                        DeepNotificationHelper.syncGroupChats(context, currentCount, action,
                            preview?.takeIf { action == InboxAction.ANNOUNCE }, noticeOwner(knownUser))
                    }
                    kotlinx.coroutines.delay(9_050)
                }
            }
        }
    }

    private fun syncActive(count: Int) {
        DeepNotificationHelper.syncGroupChats(context, count, InboxAction.SYNC_ACTIVE)
    }

    private fun <T> Response<T>.bodyIfOk(): T? = if (isSuccessful) body() else null

    private suspend fun <T> runCatchingFetch(block: suspend () -> T?): T? = try {
        withTimeoutOrNull(9_000) { block() }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null // fail closed if membership or notification preferences are unknown
    }
}
