package top.deepcommunity.app.core.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.net.Uri
import android.widget.Toast
import java.util.UUID
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import coil.imageLoader
import java.net.URI
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.MainActivity
import top.deepcommunity.app.R
import top.deepcommunity.app.launcher.DesktopIcons
import top.deepcommunity.app.launcher.notificationResource
import top.deepcommunity.app.launcher.previewResource

/**
 * 社区原生通知管理工具
 * 适配 Android 8.0+ 渠道管理与 Android 13+ 运行时通知权限
 */
object DeepNotificationHelper {

    const val CHANNEL_ID = "deep_community_notifications"
    const val CHANNEL_NAME = "社区动态与聊天提醒"
    const val EXTRA_TARGET_ID = "extra_target_id"
    const val ACTION_INBOX = "top.deepcommunity.app.ACTION_OPEN_INBOX"
    const val REQUEST_INBOX = "open_inbox_once"
    const val ACTION_GROUP_CHATS = "top.deepcommunity.app.ACTION_GROUP_CHATS"
    const val REQUEST_GROUP_CHATS = "open_group_chats_once"
    const val ACTION_CHAT_NOTICE = "top.deepcommunity.app.ACTION_CHAT_NOTICE"
    private const val SUMMARY_ID = 0x444349
    private const val GROUP_CHATS_ID = 0x444347
    private const val REPLY_FEEDBACK_ID = 0x444352

    private data class NotificationArtwork(val resource: Int, val bitmap: Bitmap)

    @Volatile private var lastArtwork: NotificationArtwork? = null

    private fun NotificationCompat.Builder.applyDesktopIcon(context: Context): NotificationCompat.Builder {
        // Use the enabled launcher alias, even when Android has not run the next
        // scheduled holiday rotation yet. Fall back to persisted preferences.
        val icon = runCatching {
            DesktopIcons.current.value ?: DesktopIcons.actual(context)
                ?: DesktopIcons.effective(DesktopIcons.choice(context))
        }.getOrNull()
        setSmallIcon(icon?.notificationResource() ?: R.drawable.ic_stat_inbox)
        val resource = icon?.previewResource() ?: return this
        val bitmap = lastArtwork?.takeIf { it.resource == resource }?.bitmap ?: runCatching {
            BitmapFactory.decodeResource(context.resources, resource, BitmapFactory.Options().apply {
                inSampleSize = 2
            })
        }.getOrNull()?.also { lastArtwork = NotificationArtwork(resource, it) }
        if (bitmap != null) setLargeIcon(bitmap)
        return this
    }

    /**
     * 在 App 启动时注册原生通知渠道
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = "接收点赞、回复、@我以及私聊群聊实时消息"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 150, 100, 150)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
        }
    }

    @Synchronized fun clearInbox(context: Context) {
        QuickReplyActions.revoke(SUMMARY_ID)
        NotificationManagerCompat.from(context).cancel(SUMMARY_ID)
        clearReplyFeedbackOnLogout(context)
    }

    @Synchronized fun clearGroupChats(context: Context) {
        QuickReplyActions.revoke(GROUP_CHATS_ID)
        NotificationManagerCompat.from(context).cancel(GROUP_CHATS_ID)
        clearReplyFeedbackOnLogout(context)
    }

    private fun clearReplyFeedbackOnLogout(context: Context) {
        if (runCatching { quickReplyDeps(context).session().isLoggedIn.value }.getOrNull() == false)
            NotificationManagerCompat.from(context).cancel(REPLY_FEEDBACK_ID)
    }

    internal fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val importance = context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(CHANNEL_ID)?.importance ?: return false
        return importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun routeIntent(context: Context, id: Int, action: String, preview: NoticePreview?, owner: String?): PendingIntent {
        val anchor = preview?.anchor?.takeIf { it.valid && owner != null }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            this.action = if (anchor != null) ACTION_CHAT_NOTICE else action
            if (anchor != null && owner != null) {
                noticeChat(anchor, owner)
                // Distinct immutable PendingIntent identity: later notifications
                // must not retarget an already displayed card's contentIntent.
                data = Uri.Builder().scheme("deepcommunity-notice").authority("chat")
                    .appendPath(UUID.randomUUID().toString()).build()
            }
        }
        return PendingIntent.getActivity(context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Never request another image from a notification. Reuse an already-decoded, first-party avatar only. */
    private fun cachedAvatar(context: Context, raw: String?): Bitmap? = runCatching {
        if (raw.isNullOrBlank() || raw.length > 512) return null
        val base = URI(Constants.BASE_URL.trimEnd('/') + "/")
        val url = base.resolve(URI(raw))
        if (url.scheme != base.scheme || !url.host.equals(base.host, true) || url.port != base.port ||
            url.userInfo != null || url.rawFragment != null || !url.path.orEmpty().startsWith("/uploads/")) return null
        val cache = context.imageLoader.memoryCache ?: return null
        val key = cache.keys.firstOrNull { it.key == url.toString() } ?: return null
        val bitmap = cache[key]?.bitmap ?: return null
        val scaled = Bitmap.createScaledBitmap(bitmap, 96, 96, true)
        if (scaled.config == Bitmap.Config.HARDWARE) scaled.copy(Bitmap.Config.ARGB_8888, false) else scaled
    }.getOrNull()

    /** Fall back to a local initials glyph. The status icon keeps the user's style. */
    private fun senderGlyph(label: String?): Bitmap? {
        if (label.isNullOrBlank()) return null
        return runCatching {
            val initials = label.substring(0, label.offsetByCodePoints(0, 1))
            val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val accent = floatArrayOf(Math.floorMod(label.hashCode(), 360).toFloat(), .45f, .60f)
            paint.color = Color.HSVToColor(accent)
            canvas.drawCircle(48f, 48f, 47f, paint)
            paint.color = Color.WHITE
            paint.textSize = 42f
            paint.textAlign = Paint.Align.CENTER
            paint.isFakeBoldText = true
            canvas.drawText(initials, 48f, 48f - (paint.ascent() + paint.descent()) / 2f, paint)
            bitmap
        }.getOrNull()
    }

    private fun card(
        context: Context, id: Int, action: String, count: Int, summary: String,
        preview: NoticePreview?, owner: String?, silent: Boolean
    ): android.app.Notification {
        val detail = preview?.takeIf { owner != null && NoticePreviewPreference.enabled(context) }
        val publicCard = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_inbox)
            .setContentTitle("深度社区")
            .setContentText(summary)
            .setNumber(count)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(routeIntent(context, id, action, null, null))
            .build()
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .applyDesktopIcon(context)
            .setContentTitle(detail?.title ?: "深度社区")
            .setContentText(detail?.text ?: summary)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicCard)
            .setOnlyAlertOnce(true)
            .setNumber(count)
            .setAutoCancel(true)
            .setContentIntent(routeIntent(context, id, action, detail, owner))
        if (detail != null) {
            builder.setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setStyle(NotificationCompat.BigTextStyle().bigText(detail.text).setSummaryText(summary))
            (cachedAvatar(context, detail.avatar) ?: senderGlyph(detail.sender))?.let { builder.setLargeIcon(it) }
        }
        // The redacted public version never receives RemoteInput. Replacing
        // a detail with a count-only card invalidates its earlier capability.
        runCatching { QuickReplyActions.attach(context, builder, id, detail?.anchor, owner) }
            .onFailure { QuickReplyActions.revoke(id) }
        if (silent) builder.setSilent(true)
        return builder.build()
    }

    @Synchronized internal fun syncGroupChats(context: Context, count: Int, action: InboxAction,
                                preview: NoticePreview? = null, owner: String? = null) {
        if (action == InboxAction.NONE) return
        if (count <= 0 || action == InboxAction.CANCEL) {
            clearGroupChats(context)
            return
        }
        if (!canNotify(context)) return
        val silent = action == InboxAction.SYNC_ACTIVE
        try {
            if (silent && context.getSystemService(NotificationManager::class.java)
                    ?.activeNotifications?.none { it.id == GROUP_CHATS_ID } != false) return
            val summary = "有 " + unreadLabel(count) + " 条未读群聊消息，点按查看"
            NotificationManagerCompat.from(context).notify(GROUP_CHATS_ID,
                card(context, GROUP_CHATS_ID, ACTION_GROUP_CHATS, count, summary, preview, owner, silent))
        } catch (_: SecurityException) {
            // The grant may change between canNotify() and notify().
        }
    }

    /** One summary per category. Count reductions never resurrect a dismissed card. */
    @Synchronized internal fun syncInbox(context: Context, count: Int, action: InboxAction,
                           preview: NoticePreview? = null, owner: String? = null) {
        if (action == InboxAction.NONE) return
        if (count <= 0 || action == InboxAction.CANCEL) {
            clearInbox(context)
            return
        }
        if (!canNotify(context)) return
        try {
            val silent = action == InboxAction.SYNC_ACTIVE
            if (silent && context.getSystemService(NotificationManager::class.java)
                    ?.activeNotifications?.none { it.id == SUMMARY_ID } != false) return
            val summary = "有 " + unreadLabel(count) + " 条未读提醒，点按查看"
            NotificationManagerCompat.from(context).notify(SUMMARY_ID,
                card(context, SUMMARY_ID, ACTION_INBOX, count, summary, preview, owner, silent))
        } catch (_: SecurityException) {
            // The grant may change between canNotify() and notify().
        }
    }

    /** Redact active cards immediately when the preview switch is disabled. */
    @Synchronized internal fun redactActivePreviews(context: Context) {
        QuickReplyActions.revoke(SUMMARY_ID)
        QuickReplyActions.revoke(GROUP_CHATS_ID)
        val active = runCatching { context.getSystemService(NotificationManager::class.java)
            ?.activeNotifications.orEmpty() }.getOrDefault(emptyArray())
        active.forEach { item ->
            val count = item.notification.number
            when (item.id) {
                SUMMARY_ID -> if (count > 0 && canNotify(context)) syncInbox(context, count, InboxAction.SYNC_ACTIVE) else clearInbox(context)
                GROUP_CHATS_ID -> if (count > 0 && canNotify(context)) syncGroupChats(context, count, InboxAction.SYNC_ACTIVE) else clearGroupChats(context)
                else -> Unit
            }
        }
    }

    /** Never include reply text or a mutable action in the result card.
     * If a newer message replaced the original notification, preserve it and
     * use one separate silent feedback card. A cold-start expiry can reuse the
     * active card's existing immutable tap, without trusting RemoteInput extras. */
    @Synchronized internal fun showQuickReplyResult(context: Context, nonce: String,
        ticket: QuickReplyTicket?, result: QuickReplyResult) {
        val session = runCatching { quickReplyDeps(context).session() }.getOrNull()
        if (session == null || !session.isLoggedIn.value ||
            (ticket != null && !QuickReplyActions.boundToAccount(ticket, session))) {
            Toast.makeText(context, "快捷回复已失效，请打开当前会话", Toast.LENGTH_SHORT).show()
            return
        }
        if (!canNotify(context)) {
            Toast.makeText(context, result.label, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val active = context.getSystemService(NotificationManager::class.java)
                ?.activeNotifications.orEmpty().firstOrNull { item ->
                    (item.id == SUMMARY_ID || item.id == GROUP_CHATS_ID) &&
                        item.notification.extras?.getString(QuickReplyActions.NONCE) == nonce &&
                        QuickReplyActions.mayReplace(item.id, nonce)
                }
            val id = active?.id ?: REPLY_FEEDBACK_ID
            val count = active?.notification?.number?.coerceAtLeast(0) ?: 0
            val action = if (ticket?.anchor?.group == true || id == GROUP_CHATS_ID) ACTION_GROUP_CHATS else ACTION_INBOX
            val pending = active?.notification?.contentIntent
                ?: routeIntent(context, id, action, ticket?.let { NoticePreview("", "", anchor = it.anchor) }, ticket?.owner)
            val publicCard = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_inbox)
                .setContentTitle("深度社区")
                .setContentText(if (count > 0) "有 " + unreadLabel(count) + " 条未读消息" else "有一条通知操作结果，解锁查看")
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(routeIntent(context, id, action, null, null))
                .setNumber(count).setSilent(true).setAutoCancel(true).build()
            val resultCard = NotificationCompat.Builder(context, CHANNEL_ID)
                .applyDesktopIcon(context)
                .setContentTitle("深度社区 · 快捷回复")
                .setContentText(result.label)
                .setStyle(NotificationCompat.BigTextStyle().bigText(result.label))
                .setContentIntent(pending)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicCard)
                .setNumber(count).setSilent(true).setOnlyAlertOnce(true).setAutoCancel(true)
                .build()
            if (active != null) QuickReplyActions.revoke(id)
            NotificationManagerCompat.from(context).notify(id, resultCard)
        } catch (_: SecurityException) {
            Toast.makeText(context, result.label, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(context, result.label, Toast.LENGTH_SHORT).show()
        }
    }
}
