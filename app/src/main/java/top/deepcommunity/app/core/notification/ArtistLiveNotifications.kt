package top.deepcommunity.app.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import org.json.JSONObject
import top.deepcommunity.app.MainActivity
import top.deepcommunity.app.R
import top.deepcommunity.app.core.network.TokenManager

/** Only tracks the latest real, user-initiated artist task. All updates come
 * from the current authenticated chat socket. No polling, background service,
 * fake progress/ETA or persisted task payload. */
internal object ArtistLiveNotifications {
    const val CHANNEL = "deep_community_task_live"
    const val CARD_ID = 0x44434C
    const val DISMISS_ACTION = "top.deepcommunity.app.DISMISS_LIVE_TASK"
    private const val EXTRA_NONCE = "dc_live_nonce"
    // Publicly documented Notification.EXTRA_REQUEST_PROMOTED_ONGOING value.
    // The named platform field and setter were added in 36.1; compileSdk 36
    // can request the same documented extra without private APIs/reflection.
    private const val REQUEST_PROMOTED = "android.requestPromotedOngoing"

    private data class Binding(val owner: String, val generation: Long)
    private data class Account(val id: String, val owner: String, val quiet: Boolean)

    private var binding: Binding? = null
    private var tracker = ArtistLiveTracker()
    private var nonce: String? = null
    private var requestedPromotion = false
    private var promotionLost = false
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private var timeout: Runnable? = null
    private var promotionCheck: Runnable? = null

    /** Called once on process creation: do not restore an unverified old card
     * after Android kills the chat process. The OS timeout also bounds it. */
    fun initialize(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(CHANNEL, "任务实况", NotificationManager.IMPORTANCE_LOW).apply {
            description = "自己发起的绘图任务进度；无声音或震动"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
        clear(context)
    }

    private fun account(session: TokenManager): Account? = runCatching {
        val profile = JSONObject(session.getCurrentUserJson() ?: return null)
        val id = profile.optString("id").takeIf(String::isNotBlank) ?: return null
        val owner = noticeOwner(id) ?: return null
        val prefs = profile.optJSONObject("notification_prefs")
        val quiet = profile.optBoolean("dnd_enabled", false) || if (prefs != null && prefs.optBoolean("quiet", false)) {
            val from = runCatching { LocalTime.parse(prefs.optString("start", "22:00")) }.getOrNull() ?: return null
            val to = runCatching { LocalTime.parse(prefs.optString("end", "08:00")) }.getOrNull() ?: return null
            val now = LocalTime.now(ZoneId.of("Asia/Shanghai"))
            if (from < to) now >= from && now < to else now >= from || now < to
        } else false
        Account(id.lowercase(), owner, quiet)
    }.getOrNull()

    fun accept(context: Context, session: TokenManager, generation: Long, signal: ArtistLiveSignal) {
        if (!session.isLoggedIn.value || session.chatSessionGeneration.value != generation ||
            !LiveUpdateSettings.enabled(context) || !LiveUpdateSettings.notificationsAllowed(context)) {
            clear(context)
            return
        }
        val user = account(session) ?: run { clear(context); return }
        if (user.quiet) { clear(context); return }
        val next = Binding(user.owner, generation)
        if (binding != next) {
            clear(context)
            binding = next
        }
        val now = SystemClock.elapsedRealtime()
        if (tracker.expire(now)) cancelCard(context)
        when (val change = tracker.apply(signal, user.id, now, System.currentTimeMillis())) {
            ArtistLiveChange.None -> Unit
            ArtistLiveChange.Remove -> cancelCard(context)
            is ArtistLiveChange.Show -> {
                if (!session.isLoggedIn.value || session.chatSessionGeneration.value != generation ||
                    account(session)?.owner != user.owner) clear(context)
                else show(context, change.task, next, change.newTask)
            }
        }
    }

    private fun show(context: Context, task: ArtistLiveTask, owner: Binding, newTask: Boolean) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: run { clear(context); return }
        if (!LiveUpdateSettings.enabled(context) || !LiveUpdateSettings.notificationsAllowed(context) ||
            task.deadline <= SystemClock.elapsedRealtime()) {
            tracker.dismiss(); cancelCard(context); return
        }
        try {
            if (newTask) {
                nonce = UUID.randomUUID().toString()
                requestedPromotion = false
                promotionLost = false
            } else {
                val original = manager.activeNotifications.firstOrNull { it.id == CARD_ID }?.notification
                // An OS dismissal/timeout (including a lost delete callback)
                // must not resurrect the card when the next status arrives.
                if (original == null || original.extras?.getString(EXTRA_NONCE) != nonce) {
                    tracker.dismiss(); cancelCard(context); return
                }
                if (Build.VERSION.SDK_INT >= 36 && requestedPromotion &&
                    (original.flags and Notification.FLAG_PROMOTED_ONGOING) == 0) promotionLost = true
            }
            val key = nonce ?: return
            val wantsPromotion = LiveUpdateSettings.canPromote(context) && !promotionLost
            var card = buildCard(context, task, owner, key, wantsPromotion)
            // API 36 itself can inspect structure. Some devices can still
            // decline actual promotion; keep a regular dismissible notification.
            val promotable = wantsPromotion && Build.VERSION.SDK_INT >= 36 && card.hasPromotableCharacteristics()
            if (wantsPromotion && !promotable) {
                promotionLost = true
                card = buildCard(context, task, owner, key, false)
            }
            requestedPromotion = promotable
            manager.notify(CARD_ID, card)
            scheduleTimeout(context, task.deadline, key)
            if (newTask && promotable) checkPromotionOnce(context, key)
        } catch (_: Exception) {
            tracker.dismiss()
            cancelCard(context)
        }
    }

    private fun buildCard(context: Context, task: ArtistLiveTask, owner: Binding, key: String,
                          promote: Boolean): Notification {
        val anchor = NoticeChatAnchor(task.room, task.id, group = true)
        val tap = Intent(context, MainActivity::class.java).apply {
            action = DeepNotificationHelper.ACTION_CHAT_NOTICE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            noticeChat(anchor, owner.owner)
            data = Uri.Builder().scheme("deepcommunity-notice").authority("live-task").appendPath(key).build()
        }
        val exact = PendingIntent.getActivity(context, CARD_ID, tap,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val generic = PendingIntent.getActivity(context, CARD_ID + 1,
            Intent(context, MainActivity::class.java).apply {
                action = DeepNotificationHelper.ACTION_GROUP_CHATS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val dismiss = PendingIntent.getBroadcast(context, CARD_ID,
            Intent(context, LiveTaskDismissReceiver::class.java).apply {
                action = DISMISS_ACTION
                data = Uri.Builder().scheme("deepcommunity-notice").authority("dismiss-live").appendPath(key).build()
            }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val remaining = (task.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(1L)
        val publicCard = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_inbox)
            .setContentTitle("深度社区")
            .setContentText("有一项进行中的任务，解锁查看")
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(generic)
            .setShowWhen(false).setOnlyAlertOnce(true).setLocalOnly(true)
            .setTimeoutAfter(remaining).build()
        val card = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_inbox)
            .setContentTitle("AI 画作 · 任务进度")
            .setContentText(task.stage.label)
            .setStyle(Notification.BigTextStyle().bigText(task.stage.label))
            .setContentIntent(exact)
            .setDeleteIntent(dismiss)
            .addAction(Notification.Action.Builder(R.drawable.ic_stat_inbox, "停止跟踪", dismiss).build())
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicCard)
            .setOnlyAlertOnce(true).setLocalOnly(true)
            .setShowWhen(false).setAutoCancel(false).setOngoing(promote)
            .setTimeoutAfter(remaining)
            .addExtras(Bundle().apply { putString(EXTRA_NONCE, key) })
        if (promote && Build.VERSION.SDK_INT >= 36) {
            card.addExtras(Bundle().apply { putBoolean(REQUEST_PROMOTED, true) })
                .setShortCriticalText(task.stage.chip)
        }
        return card.build()
    }

    /** One local, delayed capability check after the initial post. No network,
     * polling, or repeated promotion attempts if SystemUI/OEM demotes it. */
    private fun checkPromotionOnce(context: Context, key: String) {
        promotionCheck?.let(handler::removeCallbacks)
        val app = context.applicationContext
        val run = Runnable {
            if (nonce == key && requestedPromotion && Build.VERSION.SDK_INT >= 36) {
                val existing = runCatching { app.getSystemService(NotificationManager::class.java)
                    ?.activeNotifications?.firstOrNull { it.id == CARD_ID }?.notification }.getOrNull()
                if (existing?.extras?.getString(EXTRA_NONCE) == key &&
                    (existing.flags and Notification.FLAG_PROMOTED_ONGOING) == 0) demote(app)
            }
        }
        promotionCheck = run
        handler.postDelayed(run, 650L)
    }

    private fun demote(context: Context) {
        val task = tracker.active ?: return
        val owner = binding ?: return
        val key = nonce ?: return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            val existing = manager.activeNotifications.firstOrNull { it.id == CARD_ID }?.notification
            if (existing?.extras?.getString(EXTRA_NONCE) != key) return
            if (task.deadline <= SystemClock.elapsedRealtime() || !LiveUpdateSettings.notificationsAllowed(context)) {
                tracker.dismiss()
                cancelCard(context)
                return
            }
            promotionLost = true
            requestedPromotion = false
            manager.notify(CARD_ID, buildCard(context, task, owner, key, false))
        }
    }

    fun availabilityChanged(context: Context) {
        if (!LiveUpdateSettings.enabled(context) || !LiveUpdateSettings.notificationsAllowed(context)) clear(context)
        else if (requestedPromotion && !LiveUpdateSettings.canPromote(context)) demote(context)
    }

    private fun scheduleTimeout(context: Context, deadline: Long, key: String) {
        timeout?.let(handler::removeCallbacks)
        val app = context.applicationContext
        val run = Runnable {
            if (nonce == key && tracker.expire(SystemClock.elapsedRealtime())) cancelCard(app)
        }
        timeout = run
        handler.postDelayed(run, (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(1L))
    }

    private fun cancelCard(context: Context) {
        timeout?.let(handler::removeCallbacks)
        timeout = null
        promotionCheck?.let(handler::removeCallbacks)
        promotionCheck = null
        nonce = null
        requestedPromotion = false
        promotionLost = false
        runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(CARD_ID) }
    }

    fun clear(context: Context) {
        tracker = ArtistLiveTracker()
        binding = null
        cancelCard(context)
    }

    fun dismiss(context: Context, key: String) {
        if (key == nonce) {
            tracker.dismiss()
            cancelCard(context)
        }
    }
}

/** Explicit immutable PendingIntent for system dismissal and the Stop action. */
class LiveTaskDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ArtistLiveNotifications.DISMISS_ACTION) return
        val uri = intent.data ?: return
        if (uri.scheme != "deepcommunity-notice" || uri.authority != "dismiss-live" ||
            uri.query != null || uri.fragment != null || uri.pathSegments.size != 1) return
        val key = uri.pathSegments.single()
        if (runCatching { UUID.fromString(key).toString() == key }.getOrDefault(false))
            ArtistLiveNotifications.dismiss(context, key)
    }
}
