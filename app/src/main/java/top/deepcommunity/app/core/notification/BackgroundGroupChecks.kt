package top.deepcommunity.app.core.notification

import android.app.ActivityManager
import android.content.Context
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import retrofit2.Response
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.AuthApi
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.api.UserApi
import java.security.MessageDigest
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

private const val JOB_ID = 0x4443474E
private const val OPT_IN = "enabled"
private const val OWNER = "owner"
private const val TOTAL = "last_unread_total"
private const val LIVE_AT = "last_live_at"

object BackgroundGroupChecks {
    // No account names, room IDs, message text or tokens are stored here.
    private fun prefs(context: Context) = context.getSharedPreferences("dc_background_group_notice", Context.MODE_PRIVATE)

    private fun key(owner: String): String = android.util.Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(owner.toByteArray(Charsets.UTF_8)),
        android.util.Base64.NO_WRAP
    )

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(OPT_IN, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(OPT_IN, enabled).remove(OWNER).remove(TOTAL).remove(LIVE_AT).apply()
        val auth = deps(context).session()
        sync(context, enabled && auth.isLoggedIn.value)
    }

    private fun sync(context: Context, eligible: Boolean) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (!eligible) {
            scheduler.cancel(JOB_ID)
            return
        }
        if (scheduler.getPendingJob(JOB_ID) != null) return
        scheduler.schedule(JobInfo.Builder(JOB_ID, ComponentName(context, BackgroundGroupJob::class.java))
            .setPeriodic(TimeUnit.MINUTES.toMillis(15))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setRequiresBatteryNotLow(true)
            .setPersisted(true)
            .build())
    }

    internal fun observeSession(context: Context, session: TokenManager) {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            session.isLoggedIn.combine(session.chatSessionGeneration) { signedIn, generation -> signedIn to generation }
                .collect { (signedIn, generation) ->
                    if (!signedIn || generation > 0L) prefs(context).edit().remove(OWNER).remove(TOTAL).remove(LIVE_AT).apply()
                    sync(context, signedIn && enabled(context))
                }
        }
    }

    internal fun recordLive(context: Context, owner: String, count: Int) {
        if (!enabled(context)) return
        val previous = previous(context, owner)
        if (previous == null || count > previous) remember(context, owner, count)
        prefs(context).edit().putLong(LIVE_AT, System.currentTimeMillis()).apply()
    }

    internal fun previous(context: Context, owner: String): Int? = prefs(context).run {
        if (key(owner) == getString(OWNER, null) && contains(TOTAL)) getInt(TOTAL, 0) else null
    }

    internal fun hadRecentLive(context: Context, owner: String): Boolean = prefs(context).run {
        val now = System.currentTimeMillis()
        getString(OWNER, null) == key(owner) &&
            getLong(LIVE_AT, 0L) in (now - TimeUnit.MINUTES.toMillis(20))..now
    }

    internal fun remember(context: Context, owner: String, count: Int) {
        prefs(context).edit().putString(OWNER, key(owner)).putInt(TOTAL, count).apply()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BackgroundGroupDependencies {
    fun session(): TokenManager
    fun auth(): AuthApi
    fun chat(): ChatApi
    fun user(): UserApi
}

private fun deps(context: Context): BackgroundGroupDependencies =
    EntryPointAccessors.fromApplication(context.applicationContext, BackgroundGroupDependencies::class.java)

class BackgroundGroupJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        activeJob?.cancel()
        // Dispatch once so onStartJob returns before jobFinished can be called.
        activeJob = scope.launch(Dispatchers.Main) {
            try {
                withTimeoutOrNull(12_000) { runSnapshot() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Wait for the next scheduled interval instead of retrying in a tight loop.
            }
            jobFinished(params, false)
            activeJob = null
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        activeJob?.cancel()
        activeJob = null
        return false
    }

    override fun onDestroy() {
        activeJob?.cancel()
        super.onDestroy()
    }

    private fun foreground(): Boolean {
        val state = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(state)
        return state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }

    private suspend fun runSnapshot() {
        val context = applicationContext
        if (!BackgroundGroupChecks.enabled(context) || !DeepNotificationHelper.canNotify(context) || foreground()) return
        val services = deps(context)
        val session = services.session()
        val token = session.getAccessToken() ?: return
        val generation = session.chatSessionGeneration.value
        val owner = session.getCurrentUserJson()?.let { JSONObject(it).optString("id") }?.takeIf(String::isNotBlank) ?: return
        fun active() = session.isLoggedIn.value && session.chatSessionGeneration.value == generation &&
            session.getAccessToken() == token && BackgroundGroupChecks.enabled(context)

        val account = services.auth().getCurrentUser().bodyIfOk()?.takeIf { it.id == owner } ?: return
        if (!active()) return
        val settings = account.notificationPrefs ?: return
        // Aggregates lack the metadata needed to filter mentions and farming events.
        // Fail closed rather than accidentally re-enable a notification the user muted.
        val quiet = account.dndEnabled == true || settings.quietAt(LocalTime.now(ZoneId.of("Asia/Shanghai")))
        val muted = services.user().getMutedGroupRooms().bodyIfOk()?.groups?.toSet() ?: return
        if (!active()) return
        val groups = services.chat().getGroups().bodyIfOk() ?: return
        val total = groups.asSequence().filter { it.isMember && it.id !in muted }
            .sumOf { it.unreadCount.coerceAtLeast(0).toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        withContext(Dispatchers.Main.immediate) {
            if (!active() || !DeepNotificationHelper.canNotify(context) || foreground()) return@withContext
            val previous = BackgroundGroupChecks.previous(context, owner)
            val recentLive = BackgroundGroupChecks.hadRecentLive(context, owner)
            val suppress = quiet || !settings.mentions || !settings.farm
            val action = backgroundGroupAction(previous, total, suppress, recentLive)
            val room = if (action == InboxAction.ANNOUNCE && NoticePreviewPreference.enabled(context))
                newestBackgroundRoom(groups, muted) else null
            // The aggregate has no authenticated exact message payload. On a
            // genuine new alert only, verify one latest row, with a short
            // deadline. Any mismatch or transport error preserves count-only.
            val detail = if (room != null && active()) try {
                withTimeoutOrNull(1_800) {
                    services.chat().getGroupMessages(room.id, page = 1, size = 1).bodyIfOk()
                        ?.singleOrNull()?.let { backgroundGroupPreview(room, it, owner) }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { null } else null
            if (!active() || !DeepNotificationHelper.canNotify(context) || foreground()) return@withContext
            BackgroundGroupChecks.remember(context, owner, total)
            DeepNotificationHelper.syncGroupChats(context, total, action, detail, noticeOwner(owner))
        }
    }

    private fun <T> Response<T>.bodyIfOk(): T? = if (isSuccessful) body() else null
}
